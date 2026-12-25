package io.github.jkusa87art.keyboard.core

import kotlin.math.ln

/** To, czego klawiatura nauczyła się od użytkownika. Zostaje w pamięci telefonu, w prywatnym folderze programu. */
class Personal(private val lang: Lang) {
    private val words = LinkedHashMap<String, Int>()          // nieznane słowa: ile razy wpisane (od 2 są podpowiadane)
    private val pairs = LinkedHashMap<String, Int>()          // „poprzednie\tnastępne”
    private val hidden = LinkedHashSet<String>()              // „zapomnij to słowo”
    private val keep = LinkedHashSet<String>()                // cofnięte poprawki: tego nie poprawiać
    @Volatile var lexicon: Lexicon = Lexicon.EMPTY; private set
    var changed = false; private set

    @Synchronized fun isHidden(w: String) = w.lowercase() in hidden
    @Synchronized fun isKept(w: String) = w.lowercase() in keep
    @Synchronized fun knows(w: String) = (words[w] ?: 0) >= 2
    @Synchronized fun pair(prev: String, w: String) = pairs[prev.lowercase() + "\t" + w] ?: 0
    @Synchronized fun after(prev: String): List<String> { val p = prev.lowercase() + "\t"; return pairs.entries.filter { it.key.startsWith(p) && it.value >= 2 }.sortedByDescending { it.value }.take(4).map { it.key.substring(p.length) } }
    @Synchronized fun list(): List<String> = words.filter { it.value >= 2 }.keys.toList().asReversed()

    /** Zwraca true, gdy słowo właśnie trafiło do podpowiedzi. */
    @Synchronized fun learn(prev: String, w: String, known: Boolean): Boolean {
        if (w.length < 2 || w.length > 28 || w.lowercase() in hidden) return false
        changed = true; var fresh = false
        if (!known) { val n = (words.remove(w) ?: 0) + 1; words[w] = n; fresh = n == 2; trim(words, 6000) }
        if (prev.isNotEmpty()) { val k = prev.lowercase() + "\t" + w; pairs[k] = (pairs.remove(k) ?: 0) + 1; trim(pairs, 12000) }
        if (fresh) rebuild(); return fresh
    }
    @Synchronized fun add(w: String) { words[w] = maxOf(2, words[w] ?: 0); hidden.remove(w.lowercase()); changed = true; rebuild() }
    @Synchronized fun keepAsIs(w: String) { keep.add(w.lowercase()); changed = true; if (keep.size > 3000) keep.remove(keep.first()) }
    @Synchronized fun forget(w: String) { words.keys.filter { it.equals(w, true) }.forEach { words.remove(it) }; val l = w.lowercase(); pairs.keys.filter { val (a, b) = it.split('\t'); a == l || b.lowercase() == l }.forEach { pairs.remove(it) }; hidden.add(l); keep.remove(l); changed = true; rebuild() }
    @Synchronized fun clear() { words.clear(); pairs.clear(); hidden.clear(); keep.clear(); changed = true; rebuild() }
    private fun trim(m: LinkedHashMap<String, Int>, max: Int) { if (m.size > max) { val i = m.entries.iterator(); var n = m.size - max * 9 / 10; while (n-- > 0 && i.hasNext()) { i.next(); i.remove() } } }
    private fun rebuild() { lexicon = Lexicon.build(words.filter { it.value >= 2 }.map { it.key to -11.0 + ln(it.value.coerceAtMost(200).toDouble()) * .8 }, lang, emptyMap()) }

    @Synchronized fun save(): String { changed = false; val b = StringBuilder(); for ((w, n) in words) b.append("w\t$w\t$n\n"); for ((p, n) in pairs) b.append("p\t$p\t$n\n"); for (h in hidden) b.append("h\t$h\n"); for (k in keep) b.append("k\t$k\n"); return b.toString() }
    @Synchronized fun load(s: String) {
        words.clear(); pairs.clear(); hidden.clear(); keep.clear()
        for (l in s.lineSequence()) { val f = l.split('\t'); when { f[0] == "w" && f.size == 3 -> words[f[1]] = f[2].toIntOrNull() ?: 1; f[0] == "p" && f.size == 4 -> pairs[f[1] + "\t" + f[2]] = f[3].toIntOrNull() ?: 1; f[0] == "h" && f.size == 2 -> hidden.add(f[1]); f[0] == "k" && f.size == 2 -> keep.add(f[1]) } }
        changed = false; rebuild()
    }
}
