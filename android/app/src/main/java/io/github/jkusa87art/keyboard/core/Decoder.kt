package io.github.jkusa87art.keyboard.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Dotknięcie klawisza: miejsce w jednostkach klawisza i wpisany znak. [exact] = znak wybrany z listy po przytrzymaniu. */
class Tap(val x: Float, val y: Float, val c: Char, val exact: Boolean = false)
class Cand(val text: String, val score: Float, val cost: Float, val whole: Boolean, val key: String)

/** Zgaduje słowa z dotknięć i z przesunięcia palca po literach. */
class Decoder(val geo: Geo) {
    companion object {
        var BEAM = 160; var SIG = .46f; var OMIT = 4.6f; var EXTRA = 4.6f; var SWAP = 3.6f; var FAR = 6.5f; var LM = .75f
        var GBEAM = 500; var GP = 2.2f; var GD = 1.5f; var GL = 1f; var GCAP = 8f; var GN = -.7f; var GY = 1.6f; var GS = 6.2f // dobrane na prawdziwych przesunięciach (tests/Strojenie.kt)
        const val STEP = .22f
    }

    /* ---------------- stukanie ---------------- */
    private class Beam(cap: Int) { // najtańsze stany jednej warstwy: węzeł → koszt
        var node = IntArray(cap); var cost = FloatArray(cap); var ed = ByteArray(cap); var n = 0; val at = HashMap<Int, Int>()
        fun add(nd: Int, c: Float, e: Int) {
            val i = at[nd]; if (i != null) { if (c < cost[i]) { cost[i] = c; ed[i] = e.toByte() }; return }
            if (n == node.size) { node = node.copyOf(n * 2); cost = cost.copyOf(n * 2); ed = ed.copyOf(n * 2) }
            node[n] = nd; cost[n] = c; ed[n] = e.toByte(); at[nd] = n++
        }
        fun limit(lx: Lexicon, k: Int): Float { if (n <= k) return Float.MAX_VALUE; val s = FloatArray(n) { cost[it] - LM * Lexicon.lpOf(lx.max[node[it]]) * .5f }; s.sort(); return s[k] }
    }

    fun type(lx: Lexicon, taps: List<Tap>, ctx: Lexicon.Next?, bias: Float = 0f, limit: Int = 8): List<Cand> {
        val n = taps.size; if (n == 0 || n > 28 || lx.size == 0) return emptyList()
        val keys = CharArray(n) { geo.lang.fold(taps[it].c) }; val maxEd = if (n <= 2) 0 else if (n <= 4) 1 else 2
        val memo = Array(n) { HashMap<Char, Float>() }
        fun sub(i: Int, c: Char): Float = memo[i].getOrPut(c) {
            val dx = geo.x(c) - taps[i].x; val dy = geo.y(c) - taps[i].y; val s = (dx * dx + dy * dy) / (2 * SIG * SIG)
            if (taps[i].exact && c != keys[i]) FAR + 3 else min(s, FAR) + if (i == 0 && c != keys[i]) .7f else 0f
        }
        val b = Array(n + 1) { Beam(256) }; b[0].add(0, 0f, 0)
        for (i in 0..n) {
            val q = b[i]; val lim = q.limit(lx, BEAM); var k = 0
            while (k < q.n) { // pominięte litery dopisują stany do tej samej warstwy
                val nd = q.node[k]; val co = q.cost[k]; val e = q.ed[k].toInt()
                if (co - LM * Lexicon.lpOf(lx.max[nd]) * .5f <= lim) {
                    val a = lx.child[nd]; val z = lx.child[nd + 1]
                    if (i < n) for (c in a until z) { val s = sub(i, lx.ch[c]); if (s < FAR || e < maxEd) b[i + 1].add(c, co + s, if (s < FAR - .01f) e else e + 1) }
                    if (e < maxEd) {
                        if (i > 0) for (c in a until z) q.add(c, co + if (lx.ch[c] == lx.ch[nd]) OMIT * .55f else OMIT, e + 1)
                        if (i in 1 until n) b[i + 1].add(nd, co + if (keys[i] == keys[i - 1]) EXTRA * .5f else EXTRA, e + 1)
                        if (i + 1 < n) { val c1 = lx.step(nd, keys[i + 1]); if (c1 > 0) { val c2 = lx.step(c1, keys[i]); if (c2 > 0 && keys[i] != keys[i + 1]) b[i + 2].add(c2, co + SWAP, e + 1) } }
                    }
                }
                k++
            }
        }
        val out = HashMap<String, Cand>(); val end = b[n]
        val typed = String(CharArray(n) { taps[it].c }); val marks = taps.filter { it.exact || geo.lang.fold(it.c) != it.c.lowercaseChar() }.map { it.c.lowercaseChar() }
        fun put(w: Int, cost: Float, whole: Boolean, extra: Float) {
            val t = lx.text(w); var c = cost
            for (m in marks) if (t.indexOf(m, ignoreCase = true) < 0) c += 3.5f // użytkownik sam wybrał ą, ż…
            if (marks.isEmpty() && whole && t.equals(typed, true)) c -= .35f
            val s = LM * lx.score(w, ctx) - c - extra + bias; val o = out[t]
            if (o == null || o.score < s) out[t] = Cand(t, s, c, whole, "")
        }
        val idx = (0 until end.n).sortedBy { end.cost[it] - LM * Lexicon.lpOf(lx.max[end.node[it]]) * .7f }.take(60)
        for (i in idx) { val nd = end.node[i]; for (w in lx.word[nd] until lx.word[nd + 1]) put(w, end.cost[i], true, 0f) }
        // dokończenia: najczęstsze słowa z tym początkiem
        if (n >= 2 || limit > 3) for (i in idx.take(6)) {
            var tries = 0; val pq = java.util.PriorityQueue<Triple<Int, Int, Float>>(compareByDescending { it.third }); val nd0 = end.node[i]
            for (c in lx.child[nd0] until lx.child[nd0 + 1]) pq.add(Triple(c, 1, Lexicon.lpOf(lx.max[c])))
            var got = 0
            while (pq.isNotEmpty() && tries++ < 120 && got < 12) {
                val (nd, dep, _) = pq.poll()
                for (w in lx.word[nd] until lx.word[nd + 1]) { put(w, end.cost[i], false, 1.1f + .22f * dep + if (n < 3) 1f else 0f); got++ }
                if (dep < 14) for (c in lx.child[nd] until lx.child[nd + 1]) pq.add(Triple(c, dep + 1, Lexicon.lpOf(lx.max[c]) - .05f * dep))
            }
        }
        return out.values.sortedByDescending { it.score }.take(limit)
    }

    /* ---------------- przesuwanie ---------------- */
    /** Punkty co [STEP] klawisza wzdłuż śladu. */
    fun resample(px: FloatArray, py: FloatArray, n: Int): Pair<FloatArray, FloatArray> {
        val x = ArrayList<Float>(); val y = ArrayList<Float>(); if (n == 0) return FloatArray(0) to FloatArray(0)
        x.add(px[0]); y.add(py[0]); var cx = px[0]; var cy = py[0]
        for (i in 1 until n) { while (true) { val dx = px[i] - cx; val dy = py[i] - cy; val d = sqrt(dx * dx + dy * dy); if (d < STEP) break; cx += dx / d * STEP; cy += dy / d * STEP; x.add(cx); y.add(cy) } }
        x.add(px[n - 1]); y.add(py[n - 1]); if (x.size > 260) { val s = x.size / 260 + 1; return FloatArray(x.size / s) { x[min(it * s, x.size - 1)] } to FloatArray(x.size / s) { y[min(it * s, y.size - 1)] } }
        return x.toFloatArray() to y.toFloatArray()
    }

    /** Dopasowanie Viterbiego: kolejne litery to kolejne miejsca na śladzie, a między nimi ślad ma iść w przybliżeniu prosto. */
    fun glide(lx: Lexicon, gx: FloatArray, gy: FloatArray, len: Int, ctx: Lexicon.Next?, bias: Float = 0f, limit: Int = 6): List<Cand> {
        if (lx.size == 0) return emptyList(); val (x, y) = resample(gx, gy, len); val m = x.size; if (m < 3) return emptyList()
        val near = HashMap<Char, FloatArray>()
        fun pt(c: Char) = near.getOrPut(c) { val cx = geo.x(c); val cy = geo.y(c); FloatArray(m) { val dx = x[it] - cx; val dy = (y[it] - cy) * GY; min(GCAP, GP * (dx * dx + dy * dy)) } }
        val segs = HashMap<Int, FloatArray>()
        fun seg(a: Char, b: Char) = segs.getOrPut(a.code * 65536 + b.code) {
            val ax = geo.x(a); val ay = geo.y(a); val bx = geo.x(b) - ax; val by = geo.y(b) - ay; val l2 = max(1e-6f, bx * bx + by * by); var s = 0f
            FloatArray(m) { val u = (((x[it] - ax) * bx + (y[it] - ay) * by) / l2).coerceIn(0f, 1f); val dx = x[it] - ax - u * bx; val dy = (y[it] - ay - u * by) * GY; s += min(GS, dx * dx + dy * dy) * STEP * GD; s }
        }
        var nodes = ArrayList<Int>(); var cols = ArrayList<FloatArray>(); val INF = 1e6f; val out = HashMap<String, Cand>()
        for (c in lx.child[0] until lx.child[1]) { val p = pt(lx.ch[c])[0]; if (p < GCAP) { nodes.add(c); cols.add(FloatArray(m) { if (it == 0) p else INF }) } }
        fun finish(nd: Int, col: FloatArray, dep: Int) {
            if (lx.word[nd] == lx.word[nd + 1]) return; val co = col[m - 1]; if (co > 60f) return
            for (w in lx.word[nd] until lx.word[nd + 1]) { val s = GL * lx.score(w, ctx) - co - GN * dep + bias; val t = lx.text(w); val o = out[t]; if (o == null || o.score < s) out[t] = Cand(t, s, co, true, "") }
        }
        var dep = 1
        while (nodes.isNotEmpty() && dep < 24) {
            val nn = ArrayList<Int>(); val nc = ArrayList<FloatArray>(); val ns = ArrayList<Float>()
            for (q in nodes.indices) {
                val nd = nodes[q]; val col = cols[q]; finish(nd, col, dep); val a = lx.ch[nd]
                for (c in lx.child[nd] until lx.child[nd + 1]) {
                    val b = lx.ch[c]
                    if (b == a) { nn.add(c); nc.add(col); ns.add(col.min() - GL * Lexicon.lpOf(lx.max[c])); continue }
                    val p = pt(b); val s = seg(a, b); val r = FloatArray(m); var run = INF; var best = INF
                    for (j in 0 until m) { val v = col[j] - s[j]; r[j] = if (run < INF / 2) min(INF, run + s[j] + p[j]) else INF; if (v < run) run = v; if (r[j] < best && p[j] < GCAP) best = r[j] }
                    if (best < 40f) { nn.add(c); nc.add(r); ns.add(best - GL * Lexicon.lpOf(lx.max[c])) }
                }
            }
            if (nn.size > GBEAM) { val o = nn.indices.sortedBy { ns[it] }.take(GBEAM); nodes = ArrayList(o.map { nn[it] }); cols = ArrayList(o.map { nc[it] }) } else { nodes = nn; cols = nc }
            dep++
        }
        return out.values.sortedByDescending { it.score }.take(limit)
    }
}
