import io.github.jkusa87art.keyboard.core.*
import java.io.File
import java.util.zip.*
import kotlin.math.ln

/** Składa android/app/src/main/assets/dict/<język>.bin z plików tools/ngramy.py: BuildDict <folder z tsv> <folder wyjściowy> */
fun main(a: Array<String>) {
    for (l in Lang.ALL) {
        val w = File(a[0], "${l.code}.words.tsv"); if (!w.exists()) { println("brak ${l.code}"); continue }
        val base = w.readLines().map { val (s, c) = it.split('\t'); s to c.toDouble() }; val tot = base.sumOf { it.second }
        // nowsze słowa, których nie ma w korpusie: tools/dodatki.txt (język, 1 = częste … 3 = rzadkie, słowa)
        val more = File("tools/dodatki.txt").readLines().filter { it.startsWith(l.code + " ") }.flatMap { r -> val (_, k, x) = r.split(' ', limit = 3); x.split(' ').map { it to tot * listOf(3e-5, 6e-6, 1.2e-6)[k.toInt() - 1] } }.toMap()
        val words = base.filter { it.first !in more } + more.toList()
        val cnt = HashMap<String, Double>(); for ((s, c) in words) cnt[s] = c
        val raw = File(a[0], "${l.code}.pairs.tsv").readLines().map { it.split('\t') }.groupBy { it[0] }
        val sent = raw["^"]?.sumOf { it[2].toDouble() }?.times(1.4) ?: 1.0
        val pairs = raw.mapValues { (p, r) -> val d = if (p == "^") sent else cnt[p]!!; r.map { it[1] to ln(maxOf(1.0, it[2].toDouble() - 2) / d).coerceAtMost(0.0) } }
        val lx = Lexicon.build(words.map { it.first to ln(it.second / tot) }, l, pairs)
        File(a[1]).mkdirs(); val f = File(a[1], "${l.code}.bin"); f.outputStream().buffered().use { lx.write(it) }
        println("${l.code}: słów ${lx.size}, węzłów ${lx.ch.size}, plik ${f.length() / 1000} kB")
    }
}
