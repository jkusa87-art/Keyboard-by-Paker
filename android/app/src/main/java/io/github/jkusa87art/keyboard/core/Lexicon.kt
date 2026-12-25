package io.github.jkusa87art.keyboard.core

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.exp
import kotlin.math.ln

/** Słownik: drzewo liter z klawiatury (bez znaków diakrytycznych), a w węzłach słowa z częstością i pary słów. */
class Lexicon private constructor(
    val ch: CharArray, val child: IntArray, val max: ByteArray, val word: IntArray,
    private val off: IntArray, private val blob: ByteArray, val freq: ByteArray,
    private val pOff: IntArray, private val pNext: IntArray, private val pW: ByteArray
) {
    val size get() = freq.size
    fun text(i: Int) = String(blob, off[i], off[i + 1] - off[i], Charsets.UTF_8)
    /** Logarytm prawdopodobieństwa słowa bez kontekstu. */
    fun lp(i: Int) = lpOf(freq[i])

    fun step(node: Int, c: Char): Int { for (k in child[node] until child[node + 1]) if (ch[k] == c) return k; return -1 }
    fun node(key: String): Int { var n = 0; for (c in key) { n = step(n, c); if (n < 0) return -1 }; return n }
    /** Numer słowa zapisanego dokładnie tak samo (albo tylko inną wielkością liter), -1 gdy go nie ma. */
    fun find(w: String, lang: Lang, exactCase: Boolean = false): Int {
        val n = node(lang.key(w)); if (n <= 0) return -1; var alt = -1
        for (i in word[n] until word[n + 1]) { val t = text(i); if (t == w) return i; if (!exactCase && alt < 0 && t.equals(w, true)) alt = i }
        return alt
    }

    /** Pary: słowa, które często stoją po słowie nr [prev] ([size] = początek zdania). */
    class Next(val ids: IntArray, val lps: FloatArray) {
        fun lp(i: Int): Float { val k = ids.binarySearch(i); return if (k < 0) Float.NaN else lps[k] }
    }
    fun next(prev: Int): Next? {
        if (prev < 0 || pOff.size < 2 || prev >= pOff.size - 1) return null
        val a = pOff[prev]; val b = pOff[prev + 1]; if (a == b) return null
        return Next(pNext.copyOfRange(a, b), FloatArray(b - a) { lpOf(pW[a + it]) })
    }
    /** Prawdopodobieństwo słowa po uwzględnieniu poprzedniego. */
    fun score(i: Int, ctx: Next?): Float {
        val u = lp(i); if (ctx == null) return u
        val b = ctx.lp(i); return if (b.isNaN()) u - 1.05f else ln(.35f * exp(u) + .65f * exp(b))
    }

    fun write(o: OutputStream) {
        val d = DataOutputStream(o); val n = ch.size
        d.writeInt(MAGIC); d.writeInt(n); d.writeInt(size); d.writeInt(blob.size); d.writeInt(pNext.size)
        for (c in ch) d.writeByte(c.code shr 8); for (c in ch) d.writeByte(c.code)
        for (i in 0 until n) d.writeByte(child[i + 1] - child[i]); for (i in 0 until n) d.writeByte(minOf(255, word[i + 1] - word[i]))
        d.write(max); for (i in 0 until size) d.writeByte(off[i + 1] - off[i]); d.write(freq); d.write(blob)
        for (i in 0..size) d.writeByte(if (pOff.size > 1) minOf(255, pOff[i + 1] - pOff[i]) else 0)
        for (s in intArrayOf(16, 8, 0)) for (v in pNext) d.writeByte(v shr s); d.write(pW); d.flush()
    }

    companion object {
        private const val MAGIC = 0x504B4C31
        fun lpOf(b: Byte) = ((b.toInt() and 255) - 255) / 12f
        fun byteOf(lp: Double) = (255 + lp * 12).toInt().coerceIn(0, 255).toByte()
        val EMPTY by lazy { build(emptyList(), Lang.of("en"), emptyMap()) }

        fun read(s: InputStream): Lexicon {
            val d = DataInputStream(s.buffered(1 shl 16)); check(d.readInt() == MAGIC); val n = d.readInt(); val w = d.readInt(); val bl = d.readInt(); val pn = d.readInt()
            fun b(k: Int) = ByteArray(k).also { d.readFully(it) }
            fun acc(c: ByteArray, from: Int) = IntArray(c.size + 1).also { a -> a[0] = from; for (i in c.indices) a[i + 1] = a[i] + (c[i].toInt() and 255) }
            val hi = b(n); val lo = b(n); val ch = CharArray(n) { (((hi[it].toInt() and 255) shl 8) or (lo[it].toInt() and 255)).toChar() }
            val child = acc(b(n), 1); val word = acc(b(n), 0); val max = b(n); val off = acc(b(w), 0); val freq = b(w); val blob = b(bl); val pOff = acc(b(w + 1), 0)
            val p2 = b(pn); val p1 = b(pn); val p0 = b(pn); val next = IntArray(pn) { ((p2[it].toInt() and 255) shl 16) or ((p1[it].toInt() and 255) shl 8) or (p0[it].toInt() and 255) }
            return Lexicon(ch, child, max, word, off, blob, freq, pOff, next, b(pn))
        }

        /** [pairs]: poprzednie słowo („^” = początek zdania) → następne słowa z logarytmem prawdopodobieństwa. */
        fun build(words: List<Pair<String, Double>>, lang: Lang, pairs: Map<String, List<Pair<String, Double>>>): Lexicon {
            class E(val k: String, val w: String, val f: Byte)
            val e = words.map { E(lang.key(it.first), it.first, byteOf(it.second)) }.filter { it.k.isNotEmpty() && it.w.toByteArray().size < 256 }
                .sortedWith(compareBy<E> { it.k }.thenByDescending { it.f.toInt() and 255 })
            val ch = StringBuilder("\u0000"); val child = ArrayList<Int>(); val word = ArrayList<Int>(); val order = ArrayList<E>(e.size)
            var lo = intArrayOf(0); var hi = intArrayOf(e.size); var depth = 0; child.add(1); word.add(0)
            while (lo.isNotEmpty()) {
                val nl = ArrayList<Int>(); val nh = ArrayList<Int>()
                for (q in lo.indices) {
                    var i = lo[q]; val end = hi[q]
                    while (i < end && e[i].k.length == depth) order.add(e[i++])
                    word.add(order.size)
                    while (i < end) { val c = e[i].k[depth]; var j = i; while (j < end && e[j].k[depth] == c) j++; ch.append(c); nl.add(i); nh.add(j); i = j }
                    child.add(ch.length)
                }
                lo = nl.toIntArray(); hi = nh.toIntArray(); depth++
            }
            val n = ch.length; val ca = child.toIntArray(); val wa = word.toIntArray(); val max = ByteArray(n)
            for (i in n - 1 downTo 0) { var m = 0; for (w in wa[i] until wa[i + 1]) m = maxOf(m, order[w].f.toInt() and 255); for (k in ca[i] until ca[i + 1]) m = maxOf(m, max[k].toInt() and 255); max[i] = m.toByte() }
            val off = IntArray(order.size + 1); val blob = java.io.ByteArrayOutputStream()
            order.forEachIndexed { i, x -> blob.write(x.w.toByteArray()); off[i + 1] = blob.size() }
            val id = HashMap<String, Int>(order.size * 2); order.forEachIndexed { i, x -> id.putIfAbsent(x.w, i) }
            val po = IntArray(order.size + 2); val pn = ArrayList<Int>(); val pw = java.io.ByteArrayOutputStream()
            for (i in 0..order.size) {
                val l = pairs[if (i == order.size) "^" else order[i].w]
                l?.mapNotNull { (w, p) -> id[w]?.let { it to p } }?.take(250)?.sortedBy { it.first }?.forEach { pn.add(it.first); pw.write(byteOf(it.second).toInt()) }
                po[i + 1] = pn.size
            }
            return Lexicon(CharArray(n) { ch[it] }, ca, max, wa, off, blob.toByteArray(), ByteArray(order.size) { order[it].f }, po, pn.toIntArray(), pw.toByteArray())
        }
    }
}
