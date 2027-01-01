package io.github.jkusa87art.keyboard

import android.annotation.SuppressLint
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Historia schowka: tylko w telefonie, znika po godzinie, a przypięte zostają. */
class Clips(private val s: KeyboardService) {
    class Item(val text: String, var time: Long, var pin: Boolean)
    private val f = File(s.noBackupFilesDir, "schowek.json"); val list = ArrayList<Item>(); private var last: Item? = null
    init { try { val a = JSONArray(f.readText()); for (i in 0 until a.length()) { val o = a.getJSONObject(i); list.add(Item(o.getString("t"), o.getLong("c"), o.getBoolean("p"))) } } catch (_: Exception) {}; clean() }
    fun clean() { val n = System.currentTimeMillis(); if (list.removeAll { !it.pin && n - it.time > 3600_000 }) save() }
    fun fresh() = last?.takeIf { System.currentTimeMillis() - it.time < 120_000 }
    fun add(t: String, keep: Boolean) { val o = list.firstOrNull { it.text == t }; val i = o ?: Item(t, 0, false); i.time = System.currentTimeMillis(); last = i; if (!keep) return; list.remove(i); list.add(0, i); while (list.count { !it.pin } > 30) list.remove(list.last { !it.pin }); clean(); save() }
    fun remove(i: Item) { list.remove(i); if (last === i) last = null; save() }
    fun pin(i: Item) { i.pin = !i.pin; if (!i.pin) i.time = System.currentTimeMillis(); save() }
    private fun save() { val a = JSONArray(); list.forEach { a.put(JSONObject().put("t", it.text).put("c", it.time).put("p", it.pin)) }; try { f.writeText(a.toString()) } catch (_: Exception) {} }
}

@SuppressLint("ViewConstructor")
open class Panel(protected val s: KeyboardService, title: String?) : LinearLayout(s) {
    protected val look = s.look; protected val list = LinearLayout(s).apply { orientation = VERTICAL; setPadding(s.dp(6), 0, s.dp(6), s.dp(6)) }
    init { orientation = VERTICAL; setBackgroundColor(look.bg); isClickable = true
        if (title != null) addView(LinearLayout(s).apply { gravity = Gravity.CENTER_VERTICAL; addView(text(title, 15f, true).apply { setPadding(s.dp(12), 0, 0, 0) }, LayoutParams(0, -1, 1f)); addView(icon("keys", "Klawiatura") { s.closePanel(); s.refresh() }, LayoutParams(s.dp(52), -1)) }, LayoutParams(-1, s.dp(40)))
    }
    fun text(t: String, size: Float, bold: Boolean = false) = TextView(s).apply { this.text = t; setTextColor(look.ink); setTextSize(TypedValue.COMPLEX_UNIT_DIP, size); gravity = Gravity.CENTER_VERTICAL; if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD }
    fun icon(n: String, d: String, on: Boolean = false, f: () -> Unit) = ImageView(s).apply { setImageResource(s.resources.getIdentifier("k_$n", "drawable", s.packageName)); setColorFilter(if (on) look.accText else look.soft); scaleType = ImageView.ScaleType.CENTER; contentDescription = Tx.t(d); setOnClickListener { f() } }
    fun card() = LinearLayout(s).apply { gravity = Gravity.CENTER_VERTICAL; background = GradientDrawable().apply { cornerRadius = s.dp(10).toFloat(); setColor(look.key) }; setPadding(s.dp(12), s.dp(4), s.dp(2), s.dp(4)); minimumHeight = s.dp(46) }
    fun scroll() { addView(ScrollView(s).apply { addView(list) }, LayoutParams(-1, 0, 1f)) }
    fun empty(t: String) = list.addView(text(t, 14f).apply { setTextColor(look.soft); gravity = Gravity.CENTER; setPadding(s.dp(20), s.dp(24), s.dp(20), 0) })
}

@SuppressLint("ViewConstructor")
class ClipPanel(s: KeyboardService, private val clips: Clips) : Panel(s, Tx.t("Schowek")) {
    init { scroll(); clips.clean(); fill() }
    private fun fill() {
        list.removeAllViews(); if (clips.list.isEmpty()) empty(Tx.t("Tu pojawi się to, co skopiujesz. Po godzinie znika, chyba że to przypniesz."))
        for (i in clips.list.sortedByDescending { it.pin }) list.addView(card().apply {
            addView(text(i.text.take(300).trim(), 15f).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END }, LayoutParams(0, -2, 1f)); setOnClickListener { s.closePanel(); s.paste(i.text) }
            addView(icon("pin", "Przypnij", i.pin) { clips.pin(i); fill() }, LayoutParams(s.dp(42), s.dp(42))); addView(icon("trash", "Usuń") { clips.remove(i); fill() }, LayoutParams(s.dp(42), s.dp(42)))
        }, LayoutParams(-1, -2).apply { topMargin = s.dp(5) })
    }
}

@SuppressLint("ViewConstructor")
class ShortPanel(s: KeyboardService) : Panel(s, Tx.t("Skróty")) {
    init {
        scroll(); val l = s.prefs.shortcuts; if (l.isEmpty()) empty(Tx.t("Skrót to np. „adr”, który zamienia się w cały adres. Dodasz go w ustawieniach."))
        for ((k, t) in l) list.addView(card().apply { addView(text(k, 15f, true).apply { setTextColor(look.accText); setPadding(0, 0, s.dp(12), 0) }); addView(text(t.replace('\n', ' '), 15f).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, LayoutParams(0, -2, 1f)); setOnClickListener { s.closePanel(); s.insert(t); s.refresh() } }, LayoutParams(-1, -2).apply { topMargin = s.dp(5) })
        list.addView(s.run { TextView(this).apply { text = Tx.t("Dodaj skrót"); gravity = Gravity.CENTER; setTextColor(look.accText); setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f); typeface = android.graphics.Typeface.DEFAULT_BOLD; setOnClickListener { settings("skroty") } } }, LayoutParams(-1, s.dp(44)))
    }
}

@SuppressLint("ViewConstructor")
class EmojiPanel(s: KeyboardService) : Panel(s, null) {
    companion object { private var all: List<List<String>>? = null; private val TABS = listOf("😀", "👋", "🐻", "🍔", "🚗", "⚽", "💡", "❤️", "🏁") }
    private val cols = maxOf(7, (s.resources.displayMetrics.widthPixels / s.dp(46)).coerceAtMost(18)); private val grid = GridView(s); private val tabs = LinearLayout(s); private var items: List<String> = emptyList(); private var tab = 0
    init {
        if (all == null) { val p = Paint(); all = s.assets.open("emoji.txt").bufferedReader().readLines().filter { it.isNotBlank() }.map { l -> l.split(' ').filter { p.hasGlyph(it) } } }
        grid.numColumns = cols; grid.isVerticalScrollBarEnabled = false; grid.adapter = object : BaseAdapter() {
            override fun getCount() = items.size; override fun getItem(i: Int) = items[i]; override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, v: View?, g: ViewGroup): View { val t = v as? TextView ?: TextView(s).apply { gravity = Gravity.CENTER; setTextSize(TypedValue.COMPLEX_UNIT_DIP, 27f); layoutParams = AbsListView.LayoutParams(-1, s.dp(46)); setTextColor(look.ink) }; t.text = items[i]; return t }
        }
        grid.setOnItemClickListener { _, _, i, _ -> val e = items[i]; s.feedback(0); s.insert(e); val r = (listOf(e) + recent().filter { it != e }).take(27); s.prefs.p.edit().putString("emoji", r.joinToString(" ")).apply() }
        addView(tabs, LayoutParams(-1, s.dp(40))); addView(grid, LayoutParams(-1, 0, 1f)); val b = LinearLayout(s); addView(b, LayoutParams(-1, s.dp(44)))
        b.addView(TextView(s).apply { text = "ABC"; gravity = Gravity.CENTER; setTextColor(look.ink); setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f); setOnClickListener { s.closePanel(); s.refresh() } }, LayoutParams(0, -1, 1f)); b.addView(View(s).apply { background = GradientDrawable().apply { cornerRadius = s.dp(8).toFloat(); setColor(look.key) }; contentDescription = Tx.t("Spacja"); setOnClickListener { s.insert(" ") } }, LayoutParams(0, -1, 3f).apply { setMargins(0, s.dp(5), 0, s.dp(5)) }); b.addView(icon("back", "Usuń") { s.feedback(KeysView.DEL); s.back1() }, LayoutParams(0, -1, 1f))
        go(if (recent().isEmpty()) 1 else 0)
    }
    private fun recent() = s.prefs.p.getString("emoji", "")!!.split(' ').filter { it.isNotEmpty() }
    private fun go(n: Int) { tab = n; items = if (n == 0) recent() else all!!.getOrElse(n - 1) { emptyList() }; (grid.adapter as BaseAdapter).notifyDataSetChanged(); grid.setSelection(0); tabs.removeAllViews()
        (listOf("🕘") + TABS.take(all!!.size)).forEachIndexed { i, t -> tabs.addView(TextView(s).apply { text = t; gravity = Gravity.CENTER; setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20f); alpha = if (i == tab) 1f else .5f; setOnClickListener { go(i) } }, LayoutParams(0, -1, 1f)) } }
}

/** Panel dyktowania: duży przycisk, poziom dźwięku i to, co właśnie usłyszano. */
@SuppressLint("ViewConstructor")
class VoicePanel(s: KeyboardService) : Panel(s, null) {
    private val state = text("", 17f, true).apply { gravity = Gravity.CENTER }; private val heard = text("", 15f).apply { gravity = Gravity.CENTER; setTextColor(look.soft); maxLines = 3; ellipsize = TextUtils.TruncateAt.START; setPadding(s.dp(16), 0, s.dp(16), 0) }
    private var level = 0f; private val ring = object : View(s) { val p = Paint(Paint.ANTI_ALIAS_FLAG); override fun onDraw(c: android.graphics.Canvas) { val r = minOf(width, height) / 2f; p.color = look.acc; p.alpha = 60; c.drawCircle(width / 2f, height / 2f, r * (.68f + .32f * level), p); p.alpha = 255; c.drawCircle(width / 2f, height / 2f, r * .64f, p); val d = resources.getDrawable(R.drawable.k_stop, null); val q = (r * .3f).toInt(); d.setTint(look.onAcc); d.setBounds(width / 2 - q, height / 2 - q, width / 2 + q, height / 2 + q); d.draw(c) } }
    init {
        gravity = Gravity.CENTER; addView(state, LayoutParams(-1, -2)); addView(heard, LayoutParams(-1, 0, 1f)); addView(ring, LayoutParams(s.dp(84), s.dp(84))); ring.contentDescription = Tx.t("Zakończ dyktowanie"); ring.setOnClickListener { s.closePanel(); s.refresh() }
        val b = LinearLayout(s).apply { gravity = Gravity.CENTER }; for (t in listOf(",", ".", "?", "↵")) b.addView(text(t, 22f).apply { gravity = Gravity.CENTER; background = GradientDrawable().apply { cornerRadius = s.dp(8).toFloat(); setColor(look.key) }; setOnClickListener { s.char(if (t == "↵") '\n' else t[0], null, false) } }, LayoutParams(0, s.dp(38), 1f).apply { setMargins(s.dp(4), s.dp(5), s.dp(4), s.dp(5)) }); b.addView(icon("back", "Usuń") { s.deleteWord() }, LayoutParams(0, s.dp(44), 1f)); addView(b, LayoutParams(-1, s.dp(48)))
        setPadding(s.dp(4), s.dp(8), s.dp(4), 0)
    }
    fun status(t: String) { state.text = t }
    fun partial(t: String) { heard.text = t }
    fun level(v: Float) { level = level * .6f + v.coerceIn(0f, 1f) * .4f; ring.invalidate() }
}

/** Podejrzana wiadomość w schowku: całe wyjaśnienie dużymi literami, a dopiero pod nim wklejenie. */
@SuppressLint("ViewConstructor")
class WarnPanel(s: KeyboardService, why: String, clip: String, done: (Boolean) -> Unit) : Panel(s, null) {
    init {
        setPadding(s.dp(14), s.dp(10), s.dp(14), s.dp(10)); val senior = s.prefs.int("size") == 3
        addView(LinearLayout(s).apply { gravity = Gravity.CENTER_VERTICAL; addView(ImageView(s).apply { setImageResource(R.drawable.k_warn); setColorFilter(look.warn) }, LayoutParams(s.dp(30), s.dp(30)).apply { marginEnd = s.dp(10) }); addView(text(Tx.t("ochrona:notice"), if (senior) 23f else 19f, true).apply { setTextColor(look.warn) }) })
        addView(ScrollView(s).apply { addView(LinearLayout(s).apply { orientation = VERTICAL; addView(text(why, if (senior) 20f else 16.5f).apply { setLineSpacing(0f, 1.12f) }); addView(text("„" + clip.take(160).trim().replace('\n', ' ') + "”", 13.5f).apply { setTextColor(look.soft); maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, s.dp(8), 0, 0) }) }) }, LayoutParams(-1, 0, 1f).apply { topMargin = s.dp(8); bottomMargin = s.dp(8) })
        val b = LinearLayout(s); for ((t, ok) in listOf(Tx.t("Wklej mimo to") to true, Tx.t("Nie wklejaj") to false)) b.addView(text(t, 16f, true).apply { gravity = Gravity.CENTER; background = GradientDrawable().apply { cornerRadius = s.dp(10).toFloat(); setColor(if (ok) look.key else look.acc) }; setTextColor(if (ok) look.ink else look.onAcc); setPadding(s.dp(6), 0, s.dp(6), 0); setOnClickListener { done(ok) } }, LayoutParams(0, s.dp(48), 1f).apply { if (!ok) marginStart = s.dp(8) }); addView(b, LayoutParams(-1, -2))
    }
}
