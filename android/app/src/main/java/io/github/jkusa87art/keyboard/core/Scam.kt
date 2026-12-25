package io.github.jkusa87art.keyboard.core

import java.text.Normalizer

/** Ta sama ocena co wspolne/ochrona/oszustwa.js i adresy.js; wyrażenia i firmy pochodzą z tych plików (tools/gen-ochrona.mjs → ochrona.tsv). */
class Scam(tsv: String) {
    class Brand(val w: String, val name: String, val ok: List<String>, val common: Boolean)
    private val rx = HashMap<String, Regex>(); private val brands = ArrayList<Brand>(); private val src = HashMap<String, String>()
    init { for (l in tsv.lineSequence()) { val f = l.split('\t'); if (f[0] == "r") src[f[1]] = f[2] else if (f[0] == "b") brands.add(Brand(f[1], f[2], f[3].split(' '), f[4] == "1")) } }
    private fun r(n: String) = rx.getOrPut(n) { Regex(src[n]!!) }
    private val marks = Regex("[\\u0300-\\u036f\\u00ad\\u200b-\\u200f\\u2060\\ufeff]")
    fun fold(s: String) = s.lowercase().let { Normalizer.normalize(it, Normalizer.Form.NFD) }.replace(marks, "").replace("ł", "l").replace("ı", "i").replace("ß", "ss").replace(Regex("[’`]"), "'").replace(Regex("\\s+"), " ")
    private val host = Regex("(?:https?://)?((?:[\\p{L}\\p{N}-]+\\.)+[\\p{L}]{2,24})(?::\\d+)?(?=[/?#\\s,;:!)\\]\"'<]|\\.?$|\\.\\s)", RegexOption.IGNORE_CASE)
    private val tld = Regex("\\.(pl|com|net|org|eu|info|biz|top|xyz|site|online|shop|store|icu|cc|me|io|app|link|click|live|life|club|vip|ly|gl|gd|co|uk|de|fr|es|it|pt|nl|cz|sk|ua|ru|tr|cn|sbs|cfd|lol|bond|pro|space|website|fun|cyou|rest|buzz|cloud|page|dev|help|support|today|world)$")
    fun hosts(s: String) = host.findAll(s).mapNotNull { m -> val h = m.groupValues[1].lowercase().removePrefix("www."); if (m.value.startsWith("http", true) || (tld.containsMatchIn(h) && !s.substring(0, m.range.first).endsWith("@"))) h else null }.toList()

    private fun inD(h: String, d: String) = h == d || h.endsWith(".$d")
    private val second = "com net org edu gov info biz co ac waw gda szczecin wroclaw krakow poznan lodz katowice lublin slask malopolska".split(' ').toSet()
    private fun base(h: String): String { val p = h.split('.'); return if (p.size > 2 && p.last().length == 2 && p[p.size - 2] in second) p.takeLast(3).joinToString(".") else p.takeLast(2).joinToString(".") }
    private val look = "аaеeоoрpсcхxуyіiӏlοoαaıiłlóoąaęe0o1l3e5s@a".chunked(2).associate { it[0] to it[1] }
    private fun flat(s: String) = Normalizer.normalize(s, Normalizer.Form.NFKD).replace(Regex("[\\u0300-\\u036f]"), "").map { look[it] ?: it }.joinToString("").replace("rn", "m").replace("vv", "w")
    private fun official(h: String, b: Brand): Boolean { if (b.ok.any { inD(h, it) }) return true; val d = base(h); val l = d.substringBefore('.'); val t = d.substringAfter('.'); return l == b.w && Regex("[a-z]{2}|com|eu").matches(t) && t !in setOf("tk", "ml", "ga", "cf", "gq", "cc", "ws", "to", "pw", "su", "ru", "cn") }
    /** Adres udający firmę: nazwa tej firmy. */
    fun fake(host: String): String? {
        val h = host.trimEnd('.'); if (inD(h, "gov.pl") || brands.any { official(h, it) }) return null; val label = base(h).substringBefore('.')
        for (b in brands) {
            if (b.ok.any { d -> '.' in d && Regex("(^|[.-])" + d.replace(".", "[.-]") + "[.-]").containsMatchIn(h) } && !Regex("(^|\\.)(web\\.archive\\.org|translate\\.goog)$").containsMatchIn(h)) return b.name
            if (label != b.w && label.length >= b.w.length && flat(label) == b.w) return b.name
        }
        return null
    }
    fun trusted(h: String) = brands.any { official(h, it) }

    /** Rodzaj oszustwa albo null. */
    fun check(text: String): String? {
        val s = text.take(12000); hosts(s).firstNotNullOfOrNull { fake(it) }?.let { return "link" }
        if (s.length <= 700) return one(s)?.first
        var best: Pair<String, Int>? = null; var i = 0; while (i < s.length) { val r = one(s.substring(i, minOf(s.length, i + 500))); if (r != null && (best == null || r.second > best.second)) best = r; if (best?.second == 2) break; i += 350 }; return best?.first
    }
    private fun one(raw: String): Pair<String, Int>? {
        if (raw.trim().length < 6) return null; val t = fold(raw)
        fun has(n: String): Boolean { return r(n).containsMatchIn(t) }
        val link = hosts(raw).any { !trusted(it) }
        if (has("SAFE") && (has("POLICE") || has("MONEY"))) return "safe" to 2
        if (has("RAPP") && has("INSTALL") && has("WHYAPP")) return "remote" to 2
        if (has("PAYBTC") && has("EXTORT") && has("SHAME")) return "extort" to 2
        if (has("SEED") && (has("ASKC") || has("VERIFY") || link)) return "seed" to 2
        if (has("NEWNUM") && (has("MONEY") || has("URGENT") || has("RELATIVE") || has("WRITE"))) return "family" to if (has("RELATIVE") || has("MONEY")) 2 else 1
        if (has("BLIK") && (has("LEND") || has("ASKC"))) return "blik" to 2
        if (has("N_CODE") && !has("NOSHARE")) return "code" to 2
        if (link) {
            if (has("PARCEL") && (has("FEE") || has("HOLD"))) return "parcel" to 2
            if (has("TAX") || has("BILL")) return "fine" to 1
            if (has("N_ACC") && has("VERIFY")) return "account" to 2
            if (has("PRIZE")) return "prize" to 2
            if (has("VOTE")) return "vote" to 1
        }
        if ((has("RECEIVE") && (link || has("CARD"))) || (has("SHOPPAY") && link)) return "shop" to 2
        if (has("JOB") || (has("DAILY") && has("WRITE"))) return "job" to 2
        if (has("INVEST") && (has("GAIN") || has("DAILY"))) return "invest" to 2
        if (has("MONEY") && has("URGENT")) return "money" to 1
        return null
    }

    companion object {
        private val sixDigits = Regex("(?<!\\d)\\d{3}[ -]?\\d{3}$"); private val card = Regex("(?<!\\d)(?:\\d[ -]?){15}\\d$")
        /** Użytkownik sam właśnie wpisał kod BLIK albo numer karty: „blik”, „card” albo null. */
        fun leaking(before: String): String? {
            if (sixDigits.containsMatchIn(before) && Regex("blik", RegexOption.IGNORE_CASE).containsMatchIn(before.takeLast(160))) return "blik"
            val m = card.find(before) ?: return null; val d = m.value.filter { it.isDigit() }; var s = 0
            for ((i, c) in d.reversed().withIndex()) { var v = c - '0'; if (i % 2 == 1) { v *= 2; if (v > 9) v -= 9 }; s += v }
            return if (s % 10 == 0 && d[0] in "23456") "card" else null
        }
    }
}
