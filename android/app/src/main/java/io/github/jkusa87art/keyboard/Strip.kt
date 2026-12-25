package io.github.jkusa87art.keyboard

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Pasek nad klawiszami: podpowiedzi, narzędzia, wklejanie i ostrzeżenia. */
@SuppressLint("ClickableViewAccessibility")
class Strip(private val s: KeyboardService) {
    val view = LinearLayout(s).apply { gravity = Gravity.CENTER_VERTICAL }
    private val left = img("more", "Narzędzia"); private val mid = FrameLayout(s); private val mic = img("mic", "Dyktuj")
    private var look = Look(false); private var words: List<String> = emptyList(); private var hot = -1; private var toolsOpen = false
    init {
        view.addView(left, LinearLayout.LayoutParams(s.dp(40), -1)); view.addView(mid, LinearLayout.LayoutParams(0, -1, 1f)); view.addView(mic, LinearLayout.LayoutParams(s.dp(46), -1))
        left.setOnClickListener { if (toolsOpen && words.isNotEmpty()) words(words, hot) else tools(true) }; mic.setOnClickListener { s.voice() }
    }
    private fun ripple(v: View, r: Int = 8) { v.background = RippleDrawable(ColorStateList.valueOf(look.down), null, GradientDrawable().apply { cornerRadius = s.dp(r).toFloat(); setColor(-1) }) }
    private fun img(n: String, d: String) = ImageView(s).apply { setImageResource(s.resources.getIdentifier("k_$n", "drawable", s.packageName)); scaleType = ImageView.ScaleType.CENTER; contentDescription = Tx.t(d); isClickable = true }
    fun button(n: String, d: String, f: () -> Unit) = img(n, d).apply { setColorFilter(look.ink); ripple(this); setOnClickListener { f() } }
    fun label(t: String, size: Float = 16f, bold: Boolean = false) = TextView(s).apply { text = t; setTextColor(look.ink); setTextSize(TypedValue.COMPLEX_UNIT_DIP, size); gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; if (bold) typeface = Typeface.DEFAULT_BOLD }
    fun style(l: Look) { look = l; left.setColorFilter(l.soft); mic.setColorFilter(l.ink); ripple(left); ripple(mic) }
    private fun put(v: View) { mid.removeAllViews(); mid.addView(v, FrameLayout.LayoutParams(-1, -1)) }

    fun words(l: List<String>, best: Int) {
        words = l; hot = best; toolsOpen = false; left.setImageResource(R.drawable.k_more); mic.visibility = View.VISIBLE; val n = l.take(3); val r = LinearLayout(s); if (n.isEmpty()) { tools(); return }
        // najlepsze słowo zawsze na środku
        val o = when { n.size < 2 -> n.indices.toList(); best == 1 || best == -1 && s.typing() -> listOf(0, 1, 2).filter { it < n.size }; n.size == 3 -> listOf(1, 0, 2); else -> listOf(0, 1) }
        o.forEachIndexed { q, i -> if (q > 0) r.addView(View(s).apply { setBackgroundColor(look.line) }, LinearLayout.LayoutParams(s.dp(1), s.dp(20)).apply { gravity = Gravity.CENTER_VERTICAL })
            r.addView(label(n[i].replace('\n', ' '), if (s.prefs.int("size") == 3) 21f else 17f, i == best).apply { if (n[i].length > 14) ellipsize = TextUtils.TruncateAt.MIDDLE; setPadding(s.dp(4), 0, s.dp(4), 0); ripple(this); setOnClickListener { s.pick(n[i]) }; setOnLongClickListener { askForget(n[i]); true } }, LinearLayout.LayoutParams(0, -1, 1f)) }
        put(r)
    }
    private fun askForget(w: String) { put(LinearLayout(s).apply { gravity = Gravity.CENTER_VERTICAL; addView(label(Tx.t("Nie podpowiadać więcej: „{n}”?").replace("{n}", w), 14f).apply { maxLines = 2; gravity = Gravity.START or Gravity.CENTER_VERTICAL }, LinearLayout.LayoutParams(0, -1, 1f)); addView(chip(Tx.t("Zapomnij"), true) { s.forget(w) }); addView(button("close", "Zamknij") { words(words, hot) }, LinearLayout.LayoutParams(s.dp(40), -1)) }) }
    fun chip(t: String, strong: Boolean, f: () -> Unit) = label(t, 14f, true).apply { val c = if (strong) look.acc else look.key; background = RippleDrawable(ColorStateList.valueOf(look.down), GradientDrawable().apply { cornerRadius = s.dp(16).toFloat(); setColor(c) }, null); setTextColor(if (strong) look.onAcc else look.ink); setPadding(s.dp(12), 0, s.dp(12), 0); layoutParams = LinearLayout.LayoutParams(-2, s.dp(32)).apply { marginStart = s.dp(6); marginEnd = s.dp(4) }; setOnClickListener { f() } }

    fun tools(byUser: Boolean = false) {
        if (!byUser) words = emptyList(); toolsOpen = true; left.setImageResource(if (words.isEmpty()) R.drawable.k_keys else R.drawable.k_less); mic.visibility = View.VISIBLE
        val r = LinearLayout(s); for ((n, d, f) in listOf<Triple<String, String, () -> Unit>>(Triple("clip", "Schowek", s::clipboard), Triple("short", "Skróty", s::shortcutsPanel), Triple("emoji", "Emoji", s::emojiPanel), Triple("hand", "Jedna ręka", s::hand), Triple("gear", "Ustawienia") { s.settings() })) r.addView(button(n, d, f), LinearLayout.LayoutParams(0, -1, 1f)); put(r)
    }
    fun note(t: String) { words = emptyList(); mic.visibility = View.GONE; put(label(t, 13f).apply { setTextColor(look.soft); maxLines = 2 }) }
    fun paste(t: String, bad: String?) {
        words = emptyList(); val r = LinearLayout(s).apply { gravity = Gravity.CENTER_VERTICAL }
        r.addView(LinearLayout(s).apply { gravity = Gravity.CENTER_VERTICAL; background = RippleDrawable(ColorStateList.valueOf(look.down), GradientDrawable().apply { cornerRadius = s.dp(16).toFloat(); setColor(if (bad != null) look.warnBg else look.key) }, null); setPadding(s.dp(10), 0, s.dp(12), 0)
            addView(ImageView(s).apply { setImageResource(if (bad != null) R.drawable.k_warn else R.drawable.k_clip); setColorFilter(if (bad != null) look.warn else look.ink) }, LinearLayout.LayoutParams(s.dp(20), s.dp(20)).apply { marginEnd = s.dp(8) })
            addView(label((if (bad != null) Tx.t("ochrona:notice") + ": " else Tx.t("Wklej") + ": ") + t.take(80).replace('\n', ' '), 15f).apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL }); setOnClickListener { s.paste(t) } }, LinearLayout.LayoutParams(0, s.dp(34), 1f))
        r.addView(button("close", "Zamknij") { s.seenClip(); s.refresh() }, LinearLayout.LayoutParams(s.dp(38), -1)); put(r)
    }
    fun warn(t: String, more: String?, done: (Boolean) -> Unit) {
        words = emptyList(); mic.visibility = View.GONE; val r = LinearLayout(s).apply { gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(look.warnBg) }
        r.addView(ImageView(s).apply { setImageResource(R.drawable.k_warn); setColorFilter(look.warn) }, LinearLayout.LayoutParams(s.dp(24), s.dp(24)).apply { marginStart = s.dp(6); marginEnd = s.dp(6) })
        r.addView(label(t, 12.5f, true).apply { maxLines = 3; gravity = Gravity.START or Gravity.CENTER_VERTICAL; setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1, TypedValue.COMPLEX_UNIT_DIP) }, LinearLayout.LayoutParams(0, -1, 1f))
        if (more != null) r.addView(chip(more, false) { done(true) }.apply { textSize = 12f; maxLines = 2; maxWidth = s.dp(96) }); r.addView(button("close", "Zamknij") { done(false) }, LinearLayout.LayoutParams(s.dp(38), -1)); put(r)
        view.layoutParams = view.layoutParams
    }
    /** Pusty bok przy pisaniu jedną ręką: zmiana strony i powrót do pełnej szerokości. */
    fun side(right: Boolean): View = LinearLayout(s).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; addView(button(if (right) "more" else "less", "Jedna ręka") { s.handSwap(if (right) 2 else 1) }, LinearLayout.LayoutParams(-1, s.dp(56))); addView(button("keys", "Pełna szerokość") { s.handSwap(0) }, LinearLayout.LayoutParams(-1, s.dp(56))) }
}
