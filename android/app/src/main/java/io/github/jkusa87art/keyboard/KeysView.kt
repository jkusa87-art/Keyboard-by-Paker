package io.github.jkusa87art.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import io.github.jkusa87art.keyboard.core.*
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Rysuje klawisze i rozpoznaje dotyk: stukanie, przytrzymanie, przesuwanie po literach, przesuwanie po spacji i po cofaniu. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class KeysView(c: Context, private val on: Listener) : View(c) {
    interface Listener {
        fun char(ch: Char, tap: Tap?, exact: Boolean); fun text(s: String); fun code(code: Int); fun glide(x: FloatArray, y: FloatArray, n: Int)
        fun cursor(step: Int); fun deleteWord(); fun feedback(code: Int); fun holdSpace(); fun holdMic()
    }
    companion object {
        const val SHIFT = -1; const val DEL = -2; const val ENTER = -3; const val SPACE = -4; const val SYM = -5; const val SYM2 = -6; const val ABC = -7; const val EMOJI = -8; const val LANG = -9
        const val MIC = "mic"
        const val LETTERS = 0; const val SYMBOLS = 1; const val MORE = 2; const val NUMBER = 3
    }
    class Key(val label: String, val code: Int, val alts: String = "", val hint: String = "", val icon: String? = null, val fn: Boolean = false, val sub: String = "") {
        val r = RectF(); val letter get() = code > 0 && label.length == 1 && label[0].isLetter()
    }

    var look = Look(false); var lang = Lang.of("pl"); var mode = LETTERS; var shift = 0 // 0 małe, 1 jedna duża, 2 same duże
    var numbers = false; var hints = false; var split = false; var glideOn = true; var preview = true; var big = false; var globe = false; var spare = ','
    var enterIcon = "enter"; var enterAccent = false; var spaceLabel = ""; var mic = false
    var over: Overlay? = null
    private var keys = ArrayList<Key>(); private var geo = Geo(lang); private val dp = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val h = Handler(Looper.getMainLooper()); private val icons = HashMap<String, Drawable>()

    fun icon(n: String): Drawable = icons.getOrPut(n) { resources.getDrawable(resources.getIdentifier("k_$n", "drawable", context.packageName), null).mutate() }

    /* ---------------- układ ---------------- */
    private fun k(s: String, alts: String = "", hint: String = "") = Key(s, s[0].code, alts, hint)
    fun rebuild() {
        geo = Geo(lang); val rows = ArrayList<Pair<List<Key>, Float>>(); val cols: Float // wiersz i jego przesunięcie w klawiszach
        val widths = HashMap<Key, Float>(); val after = HashMap<Key, Float>() /* odstęp za klawiszem */; fun w(key: Key, f: Float) = key.also { widths[it] = f }
        when (mode) {
            LETTERS -> {
                cols = lang.cols.toFloat(); if (numbers) rows.add("1234567890".map { w(k("$it", "½²³¼".let { _ -> NUM[it] ?: "" }), cols / 10) } to 0f)
                lang.rows.forEachIndexed { r, s ->
                    val l = ArrayList<Key>(); val off = (cols - s.length) / 2; val sw = if (off > 1.25f) off - .2f else off // Shift i cofanie: odsunięte od liter
                    if (r == 2) l.add(w(Key("", SHIFT, icon = if (shift == 2) "caps" else if (shift == 1) "shift_on" else "shift", fn = true), sw).also { after[it] = off - sw })
                    s.forEachIndexed { i, c ->
                        val a = lang.alts[c] ?: ""; val own = a.filter { ch -> ch in ownAlts(c) }; val d = if (r == 0 && !numbers && i < 10) "1234567890"[i].toString() else if (r > 0) SYM_HINT[r].getOrNull(i)?.toString() ?: "" else ""
                        l.add(k("$c", own + d + a.filter { it !in own }, d))
                    }
                    if (r == 2) { after[l.last()] = off - sw; l.add(w(Key("", DEL, icon = "back", fn = true), sw)) }
                    rows.add(l to if (r == 2) 0f else off)
                }
            }
            SYMBOLS, MORE -> {
                cols = 10f; val t = if (mode == SYMBOLS) SYM_A else SYM_B
                t.forEachIndexed { r, s -> val l = ArrayList<Key>(); if (r == 2) l.add(w(Key(if (mode == SYMBOLS) "{&=" else "123", if (mode == SYMBOLS) SYM2 else SYM, fn = true), 1f)); s.forEach { l.add(k("$it", NUM[it] ?: SYM_ALT[it] ?: "")) }; if (r == 2) l.add(w(Key("", DEL, icon = "back", fn = true), 1f)); rows.add(l to if (r == 2) 0f else (cols - s.length) / 2) }
            }
            else -> {
                cols = 4f; listOf("123-", "456 ", "789", ",0.").forEachIndexed { r, s ->
                    val l = ArrayList<Key>(); if (r == 3) l.add(w(Key("ABC", ABC, fn = true), .0f).also { widths[it] = 0f })
                    s.forEach { l.add(if (it == ' ') Key("␣", ' '.code, fn = true) else Key("$it", it.code, NUMPAD_ALT[it] ?: "", fn = !it.isDigit())) }
                    if (r == 2) l.add(Key("", DEL, icon = "back", fn = true)); if (r == 3) l.add(Key("", ENTER, icon = enterIcon)); rows.add(l.filter { widths[it] != 0f } to 0f)
                }
            }
        }
        if (mode != NUMBER) {
            val l = ArrayList<Key>(); val u = cols / 10
            l.add(w(Key(if (mode == LETTERS) "123" else "abc", if (mode == LETTERS) SYM else ABC, fn = true), u)); l.add(w(Key("", EMOJI, icon = "emoji", fn = true), u))
            l.add(w(Key("$spare", spare.code, if (spare == ',') "!?;:'\"-" else ",", fn = true, sub = if (spare == ',' && mic) MIC else ""), u)); if (globe) l.add(w(Key("", LANG, icon = "globe", fn = true), u))
            l.add(w(Key(spaceLabel, SPACE), (if (globe) 3.5f else 4.5f) * u)); l.add(w(Key(".", '.'.code, "?!,:;…@/-", fn = true, sub = ",!?"), u)); l.add(w(Key("", ENTER, icon = enterIcon, fn = true), 1.5f * u)); rows.add(l to 0f)
        }
        keys = ArrayList(rows.flatMap { it.first }); if (width == 0) return
        val gapU = if (split && mode == LETTERS) min(cols * .45f, (width / dp - 480f).coerceAtLeast(0f) / (width / dp) * cols) else 0f
        val u = width / (cols + gapU); val rh = height.toFloat() / rows.size
        rows.forEachIndexed { r, (l, off) ->
            var x = off
            for (key in l) { val f = widths[key] ?: 1f; val mid = x + f / 2; val g = if (gapU == 0f) 0f else if (key.code == SPACE) 0f else if (mid >= cols / 2) gapU else 0f; key.r.set((x + g) * u, r * rh, (x + g + f + if (key.code == SPACE) gapU else 0f) * u, (r + 1) * rh); x += f + (after[key] ?: 0f) }
        }
        if (BuildConfig.DEBUG) post { val o = IntArray(2); getLocationOnScreen(o); android.util.Log.i("PakerKeys", keys.joinToString(" ", "@${lang.code} $mode $shift ") { "${it.code}:${(o[0] + it.r.centerX()).toInt()}:${(o[1] + it.r.centerY()).toInt()}" }) } // tylko wersja testowa
        invalidate()
    }
    private fun ownAlts(c: Char): String = if (lang.code == "en") "" else OWN.getOrPut(lang.code) { HashMap<Char, String>().also { m -> lang.rows.joinToString("").forEach { k -> m[k] = (lang.alts[k] ?: "").takeWhile { x -> x in (NATIONAL[lang.code] ?: "") } } } }[c] ?: ""
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = rebuild()

    /* ---------------- rysowanie ---------------- */
    private val rr = RectF()
    override fun onDraw(cv: Canvas) {
        val gx = 2.6f * dp; val gy = (if (height / dp < 190) 2.6f else 4f) * dp
        for (key in keys) {
            rr.set(key.r.left + gx, key.r.top + gy, key.r.right - gx, key.r.bottom - gy); val down = touches.values.any { it.key === key && !it.gliding }
            val acc = key.code == ENTER && enterAccent; val cx = rr.centerX(); val cy = rr.centerY(); val kh = rr.height()
            p.color = if (down) look.down else if (acc) look.acc else if (key.fn) look.fn else look.key; cv.drawRoundRect(rr, 7 * dp, 7 * dp, p)
            if (key.icon != null) { val d = icon(key.icon); val s = (min(kh * .56f, 30 * dp) * if (big) 1.15f else 1f).toInt() / 2; d.setBounds((cx - s).toInt(), (cy - s).toInt(), (cx + s).toInt(), (cy + s).toInt()); d.setTint(if (acc) look.onAcc else if (key.code == SHIFT && shift > 0) look.acc else look.ink); d.draw(cv); continue }
            if (key.sub.isNotEmpty() && kh > 32 * dp) { // mały znak nad przecinkiem i kropką
                if (key.sub == MIC) { val d = icon("mic"); val s = (kh * .15f).toInt(); val y = rr.top + kh * .23f; d.setBounds((cx - s).toInt(), (y - s).toInt(), (cx + s).toInt(), (y + s).toInt()); d.setTint(look.soft); d.draw(cv) }
                else { p.color = look.soft; p.typeface = Typeface.DEFAULT; p.textAlign = Paint.Align.CENTER; p.textSize = kh * .22f; cv.drawText(key.sub, cx, rr.top + kh * .3f, p) }
            }
            val t = if (key.letter && shift > 0) lang.upper(key.label) else key.label
            p.color = if (key.code == SPACE) look.soft else look.ink; p.textAlign = Paint.Align.CENTER; p.typeface = if (big) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            p.textSize = if (key.code == SPACE) 11 * dp else if (t.length > 1) min(16 * dp, kh * .4f) else min(kh * .6f, (if (big) 36 else 28) * dp); val tw = p.measureText(if (key.letter && lang.latin) (if (shift > 0) "W" else "m") else t); if (tw > rr.width() * .92f) p.textSize *= rr.width() * .92f / tw
            cv.drawText(t, cx, if (key.code == SPACE) rr.bottom - 7 * dp else cy - (p.ascent() + p.descent()) / 2 + if (key.sub.isNotEmpty() && kh > 32 * dp) kh * .12f else if (hints && key.hint.isNotEmpty() && kh > 36 * dp) dp * 1.5f else 0f, p)
            if (hints && key.hint.isNotEmpty() && kh > 34 * dp) { p.color = look.soft; p.typeface = Typeface.DEFAULT; p.textSize = min(11.5f * dp, kh * .26f); p.textAlign = Paint.Align.RIGHT; cv.drawText(key.hint, rr.right - 3.5f * dp, rr.top + p.textSize * .98f, p) }
        }
    }

    /* ---------------- dotyk ---------------- */
    private class Touch(var key: Key, val x0: Float, val y0: Float) { var gliding = false; var done = false; var popup: List<Char>? = null; var sel = 0; var steps = 0; var hold: Runnable? = null; var rep: Runnable? = null; val px = ArrayList<Float>(); val py = ArrayList<Float>() }
    private val touches = LinkedHashMap<Int, Touch>()

    private fun at(x: Float, y: Float): Key? = keys.minByOrNull { val dx = max(0f, max(it.r.left - x, x - it.r.right)); val dy = max(0f, max(it.r.top - y, y - it.r.bottom)); dx * dx + dy * dy * 1.3f }
    /** Punkt ekranu w jednostkach klawisza (dzielona klawiatura i każda szerokość dają te same współrzędne). */
    private fun unit(x: Float, y: Float): PointF { val l = keys.filter { it.letter }.minBy { hypot(it.r.centerX() - x, (it.r.centerY() - y) * it.r.width() / it.r.height()) }; val c = l.label[0]; return PointF(geo.x(c) + (x - l.r.centerX()) / l.r.width(), geo.y(c) + (y - l.r.centerY()) / l.r.height()) }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> { // szybkie pisanie dwoma kciukami: nowy palec zatwierdza poprzedni
                for (t in touches.values.toList()) if (!t.done && !t.gliding && t.key.code != SHIFT) finish(t)
                if (touches.values.none { it.gliding }) down(id, e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> for (k in 0 until e.pointerCount) { val t = touches[e.getPointerId(k)] ?: continue; if (!t.done) { for (q in 0 until e.historySize) move(t, e.getHistoricalX(k, q), e.getHistoricalY(k, q)); move(t, e.getX(k), e.getY(k)) } }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { touches[id]?.let { if (!it.done) finish(it) }; touches.remove(id) }
            MotionEvent.ACTION_CANCEL -> { touches.values.forEach { stop(it) }; touches.clear(); over?.clear() }
        }
        invalidate(); return true
    }
    private fun stop(t: Touch) { t.hold?.let(h::removeCallbacks); t.rep?.let(h::removeCallbacks); t.done = true }
    private fun down(id: Int, x: Float, y: Float) {
        val key = at(x, y) ?: return; val t = Touch(key, x, y); touches[id] = t; on.feedback(key.code)
        if (preview && key.letter) over?.bubble(this, key.r, if (shift > 0) lang.upper(key.label) else key.label, look)
        if (key.code == DEL) { on.code(DEL); val r = object : Runnable { var n = 0; override fun run() { if (t.done) return; if (n++ < 14) on.code(DEL) else on.deleteWord(); t.steps = 99; h.postDelayed(this, if (n < 14) 55 else 190) } }; t.rep = r; h.postDelayed(r, 420) }
        else if (key.code == SPACE) { val r = Runnable { if (t.steps == 0) { stop(t); on.holdSpace() } }; t.hold = r; h.postDelayed(r, 600) }
        else if (key.sub == MIC) { val r = Runnable { if (!t.done) { stop(t); on.holdMic() } }; t.hold = r; h.postDelayed(r, 450) }
        else if (key.alts.isNotEmpty()) { val r = Runnable { if (t.done || t.gliding) return@Runnable; t.popup = key.alts.take(10).map { it }.toList(); t.sel = 0; on.feedback(key.code); show(t) }; t.hold = r; h.postDelayed(r, 330) }
        if (key.letter) { t.px.add(x); t.py.add(y) }
    }
    private fun show(t: Touch) = over?.popup(this, t.key.r, t.popup!!.map { if (shift > 0 && it.isLetter()) lang.upper("$it") else "$it" }, t.sel, look)
    private fun move(t: Touch, x: Float, y: Float) {
        val u = t.key.r.width(); val dx = x - t.x0
        t.popup?.let { l -> val s = over?.pick(this, t.key.r, l.size, x, y) ?: 0; if (s != t.sel) { t.sel = s; show(t) }; return }
        when {
            t.key.code == SPACE -> { val st = (dx / (11 * dp)).toInt(); if (st != t.steps && (t.steps != 0 || abs(dx) > 18 * dp)) { on.cursor(st - t.steps); t.steps = st } }
            t.key.code == DEL -> { val st = (-dx / (34 * dp)).toInt(); if (st > t.steps && t.steps < 90) { t.rep?.let(h::removeCallbacks); on.deleteWord(); t.steps = st } }
            t.key.letter && mode == LETTERS && glideOn -> {
                val l = t.px.size - 1; if (hypot(x - t.px[l], y - t.py[l]) < 1.5f * dp) return; t.px.add(x); t.py.add(y)
                if (!t.gliding && hypot(dx, y - t.y0) > .85f * u) { t.gliding = true; t.hold?.let(h::removeCallbacks); over?.clear() }
                if (t.gliding) over?.trail(this, t.px, t.py, look)
            }
            else -> { val n = at(x, y); if (n != null && n !== t.key && hypot(dx, y - t.y0) > .6f * u && n.code > 0 && t.key.code > 0) { t.hold?.let(h::removeCallbacks); t.key = n } }
        }
    }
    private fun finish(t: Touch) {
        stop(t); over?.clear(); val key = t.key; val pop = t.popup
        when {
            t.gliding -> { val n = t.px.size; val x = FloatArray(n); val y = FloatArray(n); for (i in 0 until n) { val q = unit(t.px[i], t.py[i]); x[i] = q.x; y[i] = q.y }; on.glide(x, y, n) }
            pop != null -> { val ch = pop[t.sel]; if (ch.isLetter()) { val c = if (shift > 0) lang.upper("$ch") else "$ch"; if (c.length == 1) on.char(c[0], Tap(geo.x(ch), geo.y(ch), c[0], true), true) else on.text(c) } else on.char(ch, null, true) }
            key.letter -> { val c = if (shift > 0) lang.upper(key.label)[0] else key.label[0]; val q = unit(t.x0, t.y0); on.char(c, Tap(q.x, q.y, c), false) }
            key.code > 0 -> on.char(key.code.toChar(), null, false)
            key.code == SPACE -> if (t.steps == 0) on.code(SPACE)
            key.code == DEL -> {}
            else -> on.code(key.code)
        }
    }
    override fun onDetachedFromWindow() { touches.values.forEach { stop(it) }; touches.clear(); super.onDetachedFromWindow() }
}

private val OWN = HashMap<String, HashMap<Char, String>>()
private val NATIONAL = mapOf("pl" to "ąćęłńóśźż", "de" to "ß", "fr" to "éèêëàâæùûüîïôœçÿ", "es" to "áéíóúü", "it" to "àèéìòù", "pt" to "ãáâàéêíõóôú", "nl" to "éëèïíöóü", "cs" to "áčďěéíňóřšťůúýž", "sk" to "áäčďéíľĺňôóŕšťúýž", "uk" to "ґ", "ru" to "ё", "tr" to "â")
private val SYM_HINT = listOf("", "@#&*-+()/", "\"':;!?_")
private val SYM_A = listOf("1234567890", "@#\$&_-()=%", "\"*':/!?+")
private val SYM_B = listOf("~`|^[]{}<>", "€£¥§°•√∞÷×", ";\\„”–…©™")
private val NUM = mapOf('1' to "¹½¼", '2' to "²⅔", '3' to "³¾", '4' to "⁴", '5' to "⁵", '0' to "°⁰")
private val SYM_ALT = mapOf('$' to "€£¥₴₺¢", '€' to "\$£¥₴₺", ';' to ":", '-' to "–—", '"' to "„”“«»", '\'' to "’‘", '?' to "¿", '!' to "¡", '*' to "★†", '(' to "<[{", ')' to ">]}", '/' to "\\", '%' to "‰", '+' to "±", '&' to "§", '[' to "<", ']' to ">", '=' to "≠≈")
private val NUMPAD_ALT = mapOf('0' to "+", ',' to "*/", '.' to ":#", '-' to "+()")

/** Warstwa nad klawiaturą: powiększona litera, znaki po przytrzymaniu i ślad palca. */
class Overlay(c: Context) : View(c) {
    private val dp = resources.displayMetrics.density; private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val at = IntArray(2); private val me = IntArray(2)
    private var cells = ArrayList<Triple<RectF, String, Boolean>>(); private var look: Look? = null; private var path: Path? = null
    private fun shift(v: View): PointF { v.getLocationInWindow(at); getLocationInWindow(me); return PointF((at[0] - me[0]).toFloat(), (at[1] - me[1]).toFloat()) }
    /** Nie rozpycha klawiatury: przyjmuje jej wysokość, a sama o nic nie prosi. */
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(if (MeasureSpec.getMode(w) == MeasureSpec.EXACTLY) MeasureSpec.getSize(w) else 0, if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) MeasureSpec.getSize(h) else 0)
    fun clear() { cells = ArrayList(); path = null; invalidate() }
    fun bubble(v: View, r: RectF, t: String, l: Look) { val o = shift(v); val w = max(r.width() * 1.25f, 44 * dp); val hh = max(r.height() * 1.05f, 46 * dp); val cx = (o.x + r.centerX()).coerceIn(w / 2, max(w / 2, width - w / 2)); val top = max(0f, o.y + r.top - hh); cells = arrayListOf(Triple(RectF(cx - w / 2, top, cx + w / 2, top + hh), t, false)); look = l; path = null; invalidate() }
    private fun box(v: View, r: RectF, n: Int, i: Int): RectF { // pierwszy znak nad palcem, reszta w stronę środka ekranu, po 5 w rzędzie
        val o = shift(v); val w = max(r.width(), 40 * dp).coerceAtMost(58 * dp); val hh = max(min(r.height(), 56 * dp), 44 * dp); val dir = if (r.centerX() + o.x > width / 2f) -1 else 1; val per = 5; val cx = (o.x + r.centerX()).coerceIn(w / 2 + 2 * dp, width - w / 2 - 2 * dp) + dir * (i % per) * w; val rowsN = (n - 1) / per + 1
        val base = max(o.y + r.top - 4 * dp, hh * rowsN); val top = base - hh * (i / per + 1); return RectF(cx - w / 2, top, cx + w / 2, top + hh)
    }
    fun popup(v: View, r: RectF, l: List<String>, sel: Int, k: Look) { cells = ArrayList(l.mapIndexed { i, s -> Triple(box(v, r, l.size, i), s, i == sel) }); look = k; path = null; invalidate() }
    fun pick(v: View, r: RectF, n: Int, x: Float, y: Float): Int { val o = shift(v); val px = x + o.x; val py = min(y + o.y, box(v, r, n, 0).centerY() + if (y >= r.top) 0f else 1e9f); return (0 until n).minBy { val b = box(v, r, n, it); val dx = b.centerX() - px; val dy = b.centerY() - py; dx * dx + dy * dy } }
    fun trail(v: View, x: List<Float>, y: List<Float>, l: Look) { val o = shift(v); val q = Path(); val a = max(0, x.size - 70); for (i in a until x.size) if (i == a) q.moveTo(o.x + x[i], o.y + y[i]) else q.lineTo(o.x + x[i], o.y + y[i]); path = q; look = l; cells = ArrayList(); invalidate() }
    override fun onDraw(c: Canvas) {
        val l = look ?: return; path?.let { p.style = Paint.Style.STROKE; p.strokeWidth = 7 * dp; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = l.acc; p.alpha = 170; c.drawPath(it, p); p.alpha = 255; p.style = Paint.Style.FILL }
        if (cells.isEmpty()) return; val b = RectF(cells[0].first); for (x in cells) b.union(x.first); b.inset(-2 * dp, -2 * dp); p.color = l.line; c.drawRoundRect(b, 10 * dp, 10 * dp, p); b.inset(1.2f * dp, 1.2f * dp); p.color = l.panel; c.drawRoundRect(b, 9 * dp, 9 * dp, p)
        for ((r, t, s) in cells) { if (s) { p.color = l.acc; c.drawRoundRect(r, 8 * dp, 8 * dp, p) }; p.color = if (s) l.onAcc else l.ink; p.textAlign = Paint.Align.CENTER; p.textSize = min(27 * dp, r.height() * .58f); c.drawText(t, r.centerX(), r.centerY() - (p.ascent() + p.descent()) / 2, p) }
    }
}
