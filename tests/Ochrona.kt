import io.github.jkusa87art.keyboard.core.*
import java.io.File
/** Porównuje Scam.kt ze wzorcowym oszustwa.js: tests/ochrona.sh */
fun main(a: Array<String>) { val s = Scam(File(a[0]).readText()); var bad = 0; var n = 0
    for (l in File(a[1]).readLines()) { val (want, t) = l.split('\t', limit = 2); val got = s.check(t.replace("\\n", "\n")) ?: "-"; n++; if (got != want && got != "link") { bad++; println("RÓŻNICA $want ≠ $got | $t") } }
    check(s.fake("olx.pl-dostawa.xyz") == "OLX" && s.fake("a11egro.pl") == "Allegro" && s.fake("allegro.pl") == null && s.fake("onet.pl") == null)
    check(Scam.leaking("mój blik 123 456") == "blik" && Scam.leaking("4111 1111 1111 1111") == "card" && Scam.leaking("kod 123456") == null && Scam.leaking("tel 501 234 567") == null)
    println("ochrona: $n tekstów, różnic $bad"); if (bad > 0) System.exit(1) }
