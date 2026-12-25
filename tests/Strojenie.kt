import io.github.jkusa87art.keyboard.core.*
import java.io.File
import java.util.Random
import kotlin.math.*

/** Mierzy trafność: Strojenie <folder dict> <zdania pl> <zdania en> <swipe.jsonl> */
val rnd = Random(7)
fun pack(d: String, l: String) = Lang.of(l).let { Pack(it, File(d, "$l.bin").inputStream().use(Lexicon::read), Personal(it)) }
fun words(s: String) = Regex("[\\p{L}'-]+").findAll(s).map { it.value }.toList()
fun typing(e: Engine, sents: List<String>, noise: Double, plain: Boolean, level: Engine.Fix, slip: Double): String {
    val g = Geo(e.lang); var n = 0; var raw = 0; var fixed = 0; var broke = 0; var top = 0; var t = 0L; var keys = 0; val bad = ArrayList<String>()
    for (s in sents) { var prev = ""; var start = true
        for (w in words(s)) {
            val key = w.filter { it.isLetter() }; if (key.length < 1 || key.any { !g.has(it) }) { prev = w; start = false; continue }
            val taps = ArrayList<Tap>()
            for ((i, c0) in key.withIndex()) {
                if (rnd.nextDouble() < slip && i > 0) { if (rnd.nextBoolean()) continue; val j = i - 1; if (taps.isNotEmpty() && i + 1 < key.length) { val r = rnd.nextInt(3); if (r == 0) taps.add(taps[taps.size - 1]) } }
                val c = c0.lowercaseChar(); val x = g.x(c) + rnd.nextGaussian() * noise; val y = g.y(c) + rnd.nextGaussian() * noise * .8; val k = g.nearest(x.toFloat(), y.toFloat())
                val f = if (!plain && k == e.lang.fold(c)) c else k; val fc = if (i == 0 && c0.isUpperCase()) f.uppercaseChar() else f
                taps.add(Tap(x.toFloat(), y.toFloat(), fc, !plain && f != k))
            }
            if (taps.isEmpty()) continue
            val typed = String(CharArray(taps.size) { taps[it].c }); val t0 = System.nanoTime(); val a = e.suggest(taps, prev, start, level); t += System.nanoTime() - t0; keys++
            val res = a.fix ?: typed; val was = typed == key || (plain && typed.equals(e.lang.key(key), true) && typed.equals(key, true)); n++
            if (!was) raw++; if (!was && res.equals(key, true)) fixed++; if (was && !res.equals(key, true)) { broke++; if (bad.size < 25) bad.add("$typed→$res") }
            if (res.equals(key, true) || a.words.take(3).any { it.equals(key, true) }) top++
            prev = w; start = false
        }
    }
    return "słów $n, błędnie wpisane ${100 * raw / n}%, z tego naprawione ${if (raw > 0) 100 * fixed / raw else 0}%, zepsute dobre ${"%.2f".format(100.0 * broke / n)}%, w pasku ${100 * top / n}%, ${t / keys / 1000} µs/słowo  $bad"
}
fun fakeSwipe(g: Geo, w: String): Pair<FloatArray, FloatArray> { // ślad z zaokrąglonymi rogami i drżeniem
    val ks = w.filter { it.isLetter() }.map { it.lowercaseChar() }.fold(ArrayList<Char>()) { a, c -> if (a.isEmpty() || g.x(a.last()) != g.x(c) || g.y(a.last()) != g.y(c)) a.add(c); a }
    val ox = rnd.nextGaussian() * .15; val oy = rnd.nextGaussian() * .15; val px = ks.map { g.x(it) + ox + rnd.nextGaussian() * .26 }; val py = ks.map { g.y(it) + oy + rnd.nextGaussian() * .24 }
    val x = ArrayList<Double>(); val y = ArrayList<Double>()
    for (i in 0 until ks.size - 1) { val d = hypot(px[i + 1] - px[i], py[i + 1] - py[i]); val m = max(2, (d / .15).toInt()); for (k in 0 until m) { x.add(px[i] + (px[i + 1] - px[i]) * k / m); y.add(py[i] + (py[i + 1] - py[i]) * k / m) } }
    x.add(px.last()); y.add(py.last())
    repeat(3) { val ax = x.toList(); val ay = y.toList(); for (i in 1 until x.size - 1) { x[i] = (ax[i - 1] + ax[i] * 2 + ax[i + 1]) / 4; y[i] = (ay[i - 1] + ay[i] * 2 + ay[i + 1]) / 4 } }
    return FloatArray(x.size) { x[it].toFloat() } to FloatArray(y.size) { y[it].toFloat() }
}
fun glidePl(e: Engine, sents: List<String>): String {
    val g = Geo(e.lang); var n = 0; var a1 = 0; var a3 = 0; var t = 0L; val bad = ArrayList<String>()
    for (s in sents) { var prev = ""; var start = true; for (w in words(s)) { if (w.length >= 2 && w.all { it.isLetter() && g.has(it) } && e.known(w)) { val (x, y) = fakeSwipe(g, w); if (x.size > 3) { val t0 = System.nanoTime(); val r = e.glide(x, y, x.size, prev, start, 0); t += System.nanoTime() - t0; n++; if (r.isNotEmpty() && r[0].equals(w, true)) a1++ else if (bad.size < 25) bad.add("$w→${r.take(3)}"); if (r.take(4).any { it.equals(w, true) }) a3++ } }; prev = w; start = false } }
    return "słów $n, pierwsze trafienie ${"%.1f".format(100.0 * a1 / n)}%, w pasku ${"%.1f".format(100.0 * a3 / n)}%, ${t / n / 1000} µs/słowo  $bad"
}
class Sw(val w: String, val x: FloatArray, val y: FloatArray, val prev: String)
fun real(f: String): List<Sw> = File(f).readLines().mapNotNull { l -> val w = Regex("\"word\":\"([^\"]*)\"").find(l)!!.groupValues[1]; val x = Regex("\"x\":([-\\d.eE]+)").findAll(l).map { it.groupValues[1].toFloat() * 10 }.toList(); val y = Regex("\"y\":([-\\d.eE]+)").findAll(l).map { it.groupValues[1].toFloat() * 3 }.toList()
    val sent = Regex("\"sentence\":\"((?:[^\"\\\\]|\\\\.)*)\"").find(l)?.groupValues?.get(1) ?: ""; val ix = Regex("\"word_?(?:idx|index)\":(\\d+)").find(l)?.groupValues?.get(1)?.toInt()
    if (w.length < 2 || x.size < 4 || !w.all { it.isLetter() }) null else Sw(w, x.toFloatArray(), y.toFloatArray(), "") }
fun glideReal(e: Engine, l: List<Sw>): Triple<Double, Double, String> { var n = 0; var a1 = 0; var a3 = 0; var t = 0L; val bad = ArrayList<String>()
    for (s in l) { if (!e.known(s.w)) continue; val t0 = System.nanoTime(); val r = e.glide(s.x, s.y, s.x.size, " ", false, 0); t += System.nanoTime() - t0; n++; if (r.isNotEmpty() && r[0].equals(s.w, true)) a1++ else if (bad.size < 30) bad.add("${s.w}→${r.take(3)}"); if (r.take(4).any { it.equals(s.w, true) }) a3++ }
    return Triple(100.0 * a1 / n, 100.0 * a3 / n, "n=$n ${t / n / 1000} µs $bad") }
fun main(a: Array<String>) {
    val t0 = System.currentTimeMillis(); val pl = Engine(pack(a[0], "pl")); println("wczytanie pl: ${System.currentTimeMillis() - t0} ms, słów ${pl.main.lex.size}")
    val sp = File(a[1]).readLines().take(1200); val hard = File(a[1]).readLines().drop(1200).take(1200)
    val mode = a.getOrElse(4) { "all" }
    if (mode == "all" || mode == "typ") {
        println("PL bez ogonków, dokładnie: " + typing(pl, sp, .0, true, Engine.Fix.NORMAL, .0))
        println("PL bez ogonków, niedbale:  " + typing(pl, sp, .3, true, Engine.Fix.NORMAL, .02))
        println("PL z ogonkami, dokładnie:  " + typing(pl, sp, .0, false, Engine.Fix.NORMAL, .0))
        println("PL łagodna, niedbale:      " + typing(pl, sp, .3, true, Engine.Fix.SOFT, .02))
        println("PL łagodna, dokładnie:     " + typing(pl, sp, .0, false, Engine.Fix.SOFT, .0))
    }
    val en = Engine(pack(a[0], "en")); val re = real(a[3])
    if (mode == "all" || mode == "typ") println("EN niedbale: " + typing(en, File(a[2]).readLines().take(800), .3, true, Engine.Fix.NORMAL, .02))
    if (mode == "sweep") { val q = Random(a[5].toLong()); val s = re.shuffled(Random(1)).take(900); val t = hard.take(110); var best = 0.0
        fun u(lo: Double, hi: Double) = (lo + (hi - lo) * q.nextDouble()).toFloat()
        var c = floatArrayOf(1.35f, 2f, .85f, 0f, 9f, 1f, 4f)
        for (i in 0 until 140) { val x = if (i < 60) floatArrayOf(u(.6, 4.0), u(.8, 7.0), u(.4, 1.5), u(-1.0, .6), u(4.0, 16.0), u(.8, 1.6), u(1.5, 9.0)) else FloatArray(7) { k -> c[k] * (1 + .18f * q.nextGaussian().toFloat()) + if (k == 3) .1f * q.nextGaussian().toFloat() else 0f }
            Decoder.GP = x[0]; Decoder.GD = x[1]; Decoder.GL = x[2]; Decoder.GN = x[3]; Decoder.GCAP = x[4]; Decoder.GY = x[5]; Decoder.GS = x[6]
            val r = glideReal(en, s); val v = r.first + .4 * r.second; if (v > best) { best = v; c = x; println("%d  %.1f %.1f  ".format(i, r.first, r.second) + x.joinToString(" ") { "%.2f".format(it) }) } }
        return }
    val r = glideReal(en, re); println("Prawdziwe przesunięcia EN bez kontekstu: %.1f%% / w pasku %.1f%% ".format(r.first, r.second) + r.third)
    println("PL przesuwanie: " + glidePl(pl, hard))
    for (w in listOf("ktury", "zolw", "chcialbym", "napewno", "rzuty", "dzieki", "przepraszma", "zadanie", "moze", "ze", "prosze", "niewiem", "wogole", "narazie", "zkad", "polska", "warszawa", "Kasia", "xiaomi", "byc", "blik", "paczkomat", "wogole")) { val g = Geo(pl.lang); val s = pl.suggest(w.map { Tap(g.x(it), g.y(it), it) }, "", true, Engine.Fix.NORMAL); println("$w → fix=${s.fix} ${s.words}") }
    println("po „nie”: ${pl.next("nie", false)}, początek: ${pl.next("", true)}, po „dzień”: ${pl.next("dzień", false)}")
}
