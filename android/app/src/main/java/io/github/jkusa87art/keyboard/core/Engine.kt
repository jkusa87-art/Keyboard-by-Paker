package io.github.jkusa87art.keyboard.core

/** Jeden język pisania ze słownikiem i pamięcią użytkownika. */
class Pack(val lang: Lang, val lex: Lexicon, val own: Personal)

/** Łączy słowniki, kontekst i pamięć użytkownika. Pierwszy pakiet to język układu liter, drugi (niekonieczny) dochodzi do podpowiedzi. */
class Engine(val main: Pack, private val second: Pack? = null) {
    enum class Fix { OFF, SOFT, NORMAL }
    /** [fix] = słowo, na które spacja zamieni wpisane; null = zostaje, jak jest. [known] = wpisane słowo jest w słowniku. */
    class Answer(val words: List<String>, val fix: String?, val known: Boolean)

    val lang get() = main.lang
    private val geo = Geo(main.lang); private val dec = Decoder(geo)
    private val packs get() = listOfNotNull(main, second)
    private fun ctx(p: Pack, prev: String): Lexicon.Next? = if (prev.isEmpty()) p.lex.next(p.lex.size) else p.lex.next(p.lex.find(prev, p.lang))
    fun known(w: String) = packs.any { it.own.knows(w) || it.own.knows(lang.lower(w)) || it.lex.find(w, it.lang) >= 0 }

    private fun merge(prev: String, get: (Lexicon, Lexicon.Next?, Float) -> List<Cand>): List<Cand> {
        val m = HashMap<String, Cand>()
        for (p in packs) { val b = if (p === main) 0f else -1.6f; for (l in listOf(get(p.lex, ctx(p, prev), b), get(p.own.lexicon, null, b))) for (c in l) {
            if (p.own.isHidden(c.text)) continue
            val n = p.own.pair(prev, c.text); val s = c.score + if (n > 0) minOf(2.6f, .7f + .35f * n) else 0f
            val o = m[c.text]; if (o == null || o.score < s) m[c.text] = Cand(c.text, s, c.cost, c.whole, "")
        } }
        return m.values.sortedByDescending { it.score }
    }

    /** Wielkość liter jak we wpisanym początku; [prefixUpper]: 0 małe, 1 pierwsza duża, 2 wszystkie duże. */
    fun style(typed: String): Int = when { typed.isEmpty() || !typed[0].isUpperCase() -> 0; typed.length > 1 && typed.all { !it.isLetter() || it.isUpperCase() } -> 2; else -> 1 }
    fun cased(w: String, style: Int) = when (style) { 1 -> lang.cap(w); 2 -> lang.upper(w); else -> w }

    fun suggest(taps: List<Tap>, prev: String, start: Boolean, level: Fix): Answer {
        val typed = String(CharArray(taps.size) { taps[it].c }); val st = style(typed); val low = lang.lower(typed); val known = known(typed)
        val list = merge(if (start) "" else prev) { l, c, b -> dec.type(l, taps, c, b) }.toMutableList()
        if (main.lang.code == "pl" && low.length >= 3) for (v in sound(low)) { // „ktury” → „który”, „żeka” → „rzeka”
            val i = main.lex.find(v, main.lang); if (i >= 0 && main.lex.text(i).equals(v, true)) list.add(Cand(main.lex.text(i), Decoder.LM * main.lex.score(i, ctx(main, if (start) "" else prev)) - 2.6f, 2.6f, true, "")) }
        if (!known && low.length >= 5) split(low, prev, start)?.let { list.add(it) } // „napewno” → „na pewno”
        list.sortByDescending { it.score }
        val best = list.firstOrNull { it.whole }; var fix: String? = null
        val skip = level == Fix.OFF || best == null || typed.any { !it.isLetter() && it != '\'' && it != '-' } || packs.any { it.own.isKept(typed) } || (st == 1 && !start && !known && best.cost > 1.5f && level == Fix.SOFT) || st == 2 || typed.length < 2 && low != "i" && low != "z"
        if (!skip && best != null && !best.text.equals(typed, true)) {
            val same = ' ' !in best.text && main.lang.key(best.text) == main.lang.key(typed) // różnią się tylko ą/a, ż/z…
            val lit = list.firstOrNull { it.whole && it.text.equals(typed, true) }
            val margin = best.score - (lit?.score ?: (Decoder.LM * UNKNOWN - .35f * typed.length.coerceAtMost(4)))
            fix = when {
                known -> if (same && (level == Fix.NORMAL && lit != null && margin > 3.4f || foreign(typed) && margin > 1f)) best.text else null
                level == Fix.SOFT -> if (same || (best.cost < 3.4f && typed.length >= 4 && margin > 2.5f)) best.text else null
                same -> best.text
                else -> if (margin > (if (typed.length <= 3) 2.2f else .3f) && best.cost < 1.8f + 1.35f * typed.length) best.text else null
            }
            // wyraźnie słabszy od kilku podobnych kandydatów? lepiej nie zgadywać
            if (fix != null && !same) { val sec = list.filter { it.whole && it !== best && !it.text.equals(typed, true) }.maxOfOrNull { it.score }; if (sec != null && best.score - sec < .1f) fix = null }
        }
        if (fix == null && level != Fix.OFF && best != null && best.text != typed && best.text.equals(typed, true) && st == 0) fix = best.text.takeIf { it != low } // polska → Polska, i → I
        val out = LinkedHashSet<String>(); fix?.let { out.add(cased(it, st)) }
        for (c in list) { if (out.size >= 6) break; out.add(cased(c.text, st)) }
        return Answer(out.filter { it != typed }.take(5), fix?.let { cased(it, st) }?.takeIf { it != typed }, known)
    }

    /** Słowo jest tylko w drugim języku („byc” z angielskich napisów nie ma blokować „być”). */
    private fun foreign(w: String) = main.lex.find(w, lang) < 0 && !main.own.knows(w) && !main.own.knows(lang.lower(w))
    /** Słowo zapisane tak samo albo najczęstsze, które różni się tylko znakami diakrytycznymi. */
    private fun word(w: String): Int { val lx = main.lex; val e = lx.find(w, lang); if (e >= 0) return e; val n = lx.node(lang.key(w)); return if (n <= 0 || lx.word[n] == lx.word[n + 1]) -1 else lx.word[n] }
    private fun split(w: String, prev: String, start: Boolean): Cand? {
        var best: Cand? = null; val lx = main.lex; val c = ctx(main, if (start) "" else prev)
        for (i in 1 until w.length - 1) { if (i == 1 && w[0] !in "aiouwz") continue; val a = word(w.substring(0, i)); if (a < 0 || lx.lp(a) < -9f) continue; val b = word(w.substring(i)); if (b < 0 || lx.lp(b) < -12.5f) continue
            val p = lx.next(a)?.lp(b) ?: Float.NaN; if (p.isNaN()) continue // tylko słowa, które naprawdę stoją obok siebie
            val s = Decoder.LM * (lx.score(a, c) + p) - 2f; if (best == null || s > best!!.score) best = Cand(lx.text(a) + " " + lx.text(b), s, 2f, true, "") }
        return best
    }

    /** Przesunięcie palca: x, y w jednostkach klawisza. */
    fun glide(x: FloatArray, y: FloatArray, n: Int, prev: String, start: Boolean, style: Int): List<String> =
        merge(if (start) "" else prev) { l, c, b -> dec.glide(l, x, y, n, c, b) }.map { cased(it.text, style) }.distinct().take(5)

    fun next(prev: String, start: Boolean): List<String> {
        val p = if (start) "" else prev; val out = LinkedHashSet<String>(); if (!start) main.own.after(p).forEach { out.add(it) }
        if (!start && p.isEmpty()) return emptyList()
        val c = ctx(main, p); if (c != null) c.ids.indices.sortedByDescending { c.lps[it] }.take(8).forEach { out.add(main.lex.text(c.ids[it])) }
        return out.filter { !main.own.isHidden(it) && it.length > 0 }.map { if (start) lang.cap(it) else it }.take(4)
    }

    fun learn(prev: String, start: Boolean, w: String) { val low = lang.lower(w); val t = if (start && w.length > 1 && w.drop(1) == low.drop(1)) low else w; main.own.learn(if (start) "" else prev, if (main.lex.find(t, lang) >= 0) main.lex.text(main.lex.find(t, lang)) else t, known(t)) }
    fun forget(w: String) { packs.forEach { it.own.forget(w) } }
    fun keep(w: String) = main.own.keepAsIs(w)

    companion object {
        const val UNKNOWN = -17.5f
        private val SOUND = listOf("rz" to "ż", "ż" to "rz", "z" to "rz", "ch" to "h", "h" to "ch", "u" to "ó", "ó" to "u", "om" to "ą", "on" to "ą", "en" to "ę", "em" to "ę", "ą" to "om", "ę" to "em", "sz" to "rz", "sz" to "ż")
        fun sound(w: String): Set<String> { val o = LinkedHashSet<String>(); for ((a, b) in SOUND) { var i = w.indexOf(a); while (i >= 0) { o.add(w.substring(0, i) + b + w.substring(i + a.length)); i = w.indexOf(a, i + 1) } }; o.remove(w); return o }
    }
}
