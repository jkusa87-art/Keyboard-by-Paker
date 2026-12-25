package io.github.jkusa87art.keyboard.core

import java.text.Normalizer
import java.util.Locale

/** Język pisania: układ liter i znaki pod przytrzymaniem. */
class Lang(val code: String, val name: String, vararg val rows: String, own: String = "") {
    val locale: Locale = Locale(code)
    val latin = rows[0][0] < 'ɏ'
    /** litera na klawiszu → znaki po przytrzymaniu, najpierw te z tego języka */
    val alts: Map<Char, String>
    private val folds = HashMap<Char, Char>()
    val cols = maxOf(10, rows.maxOf { it.length })

    init {
        val m = LinkedHashMap<Char, String>()
        for (p in own.split(' ')) if (p.length > 1) m[p[0]] = p.substring(1)
        if (latin) for (p in COMMON.split(' ')) { val k = p[0]; val has = m[k] ?: ""; m[k] = has + p.drop(1).filter { it !in has && rows.none { r -> it in r } } }
        alts = m
        for ((k, v) in m) if (rows.any { k in it }) for (c in v) folds.putIfAbsent(c, k)
        for (r in rows) for (c in r) folds[c] = c
    }

    /** Klawisz, na którym leży znak; '\u0000', gdy znak nie ma klawisza (np. apostrof). */
    fun fold(ch: Char): Char {
        val c = low(ch); folds[c]?.let { return it }
        if (!c.isLetter()) return '\u0000'
        val b = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)[0]
        val r = folds[b] ?: '\u0000'; synchronized(folds) { folds[c] = r }; return r
    }
    private fun low(c: Char) = if (code == "tr") when (c) { 'I' -> 'ı'; 'İ' -> 'i'; else -> c.lowercaseChar() } else c.lowercaseChar()
    fun lower(s: String) = s.lowercase(locale)
    fun upper(s: String) = s.uppercase(locale)
    fun cap(s: String) = if (s.isEmpty()) s else upper(s.substring(0, 1)) + s.substring(1)
    fun key(w: String): String { val b = StringBuilder(); for (c in w) { val k = fold(c); if (k != '\u0000') b.append(k) }; return b.toString() }

    companion object {
        private const val COMMON = "aàáâäæãåāą cçćč eèéêëēęě iîïíīįì lł nñńň oôöòóœøōõő sßśšş uûüùúūůű yÿý zžźż dď tť rř gğ"
        val ALL = listOf(
            Lang("pl", "Polski", "qwertyuiop", "asdfghjkl", "zxcvbnm", own = "aą cć eę lł nń oó sś zżź"),
            Lang("en", "English", "qwertyuiop", "asdfghjkl", "zxcvbnm"),
            Lang("de", "Deutsch", "qwertzuiopü", "asdfghjklöä", "yxcvbnm", own = "sß"),
            Lang("fr", "Français", "azertyuiop", "qsdfghjklm", "wxcvbn", own = "eéèêë aàâæ uùûü iîï oôœ cç yÿ"),
            Lang("es", "Español", "qwertyuiop", "asdfghjklñ", "zxcvbnm", own = "aá eé ií oó uúü"),
            Lang("it", "Italiano", "qwertyuiop", "asdfghjkl", "zxcvbnm", own = "aà eèé iì oò uù"),
            Lang("pt", "Português", "qwertyuiop", "asdfghjklç", "zxcvbnm", own = "aãáâà eéê ií oõóô uú"),
            Lang("nl", "Nederlands", "qwertyuiop", "asdfghjkl", "zxcvbnm", own = "eéëè iïí oöó uü"),
            Lang("cs", "Čeština", "qwertzuiop", "asdfghjkl", "yxcvbnm", own = "aá cč dď eěé ií nň oó rř sš tť uůú yý zž"),
            Lang("sk", "Slovenčina", "qwertzuiop", "asdfghjkl", "yxcvbnm", own = "aáä cč dď eé ií lľĺ nň oôó rŕ sš tť uú yý zž"),
            Lang("uk", "Українська", "йцукенгшщзхї", "фівапролджє", "ячсмитьбю", own = "гґ"),
            Lang("ru", "Русский", "йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю", own = "её"),
            Lang("tr", "Türkçe", "qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç", own = "aâ"),
        )
        fun of(code: String) = ALL.firstOrNull { it.code == code } ?: ALL[1]
    }
}

/** Położenie liter w jednostkach klawisza: środek pierwszego klawisza to (0,5; 0,5). */
class Geo(val lang: Lang) {
    private val x = HashMap<Char, Float>(); private val y = HashMap<Char, Float>()
    init { lang.rows.forEachIndexed { r, s -> val off = (lang.cols - s.length) / 2f; s.forEachIndexed { i, c -> x[c] = off + i + .5f; y[c] = r + .5f } } }
    private fun k(c: Char) = if (c in x) c else lang.fold(c)
    fun has(c: Char) = k(c) in x
    fun x(c: Char) = x[k(c)] ?: -9f
    fun y(c: Char) = y[k(c)] ?: -9f
    fun nearest(px: Float, py: Float): Char { var b = ' '; var d = 1e9f; for ((c, cx) in x) { val e = (cx - px) * (cx - px) + (y[c]!! - py) * (y[c]!! - py); if (e < d) { d = e; b = c } }; return b }
}
