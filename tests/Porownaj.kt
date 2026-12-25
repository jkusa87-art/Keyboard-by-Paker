import io.github.jkusa87art.keyboard.core.*
import java.io.File
/** Odpowiedzi silnika z Androida na te same dotknięcia i przesunięcia; desktop/tests/Porownaj.cs liczy to samo w wersji na Windows. */
fun main(a: Array<String>) { fun pk(l: String) = Lang.of(l).let { Pack(it, File(a[0], "$l.bin").inputStream().use(Lexicon::read), Personal(it)) }
    val e = Engine(pk("pl"), pk("en")); val g = Geo(e.lang); val o = File(a[2]).printWriter()
    for ((n, s) in File(a[1]).readLines().take(500).withIndex()) { var prev = ""; var start = true; for (w in Regex("[\\p{L}]+").findAll(s).map { it.value }) { if (w.any { !g.has(it) }) continue
        val t = w.mapIndexed { i, c -> val k = e.lang.fold(c); val dx = ((i * 37 + n * 11) % 100 - 50) / 90f; Tap(g.x(k) + dx, g.y(k) - dx / 2, if (i == 0 && c.isUpperCase()) k.uppercaseChar() else k) }
        val r = e.suggest(t, prev, start, Engine.Fix.NORMAL); o.println("$w|${r.fix}|${r.words.joinToString(",")}")
        val x = ArrayList<Float>(); val y = ArrayList<Float>(); for (i in 0 until t.size - 1) for (q in 0..9) { x.add(t[i].x + (t[i + 1].x - t[i].x) * q / 10f); y.add(t[i].y + (t[i + 1].y - t[i].y) * q / 10f) }; if (x.size > 5) o.println("  " + e.glide(x.toFloatArray(), y.toFloatArray(), x.size, prev, start, 0).joinToString(","))
        o.println("  " + e.next(w, false).joinToString(",")); e.learn(prev, start, w); prev = w; start = false } }; o.close() }
