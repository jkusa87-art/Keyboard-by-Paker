package io.github.jkusa87art.keyboard

import android.content.Context
import android.content.res.Configuration
import io.github.jkusa87art.keyboard.core.Lang
import org.json.JSONArray
import org.json.JSONObject

/** Ustawienia klawiatury. */
class Prefs(private val c: Context) {
    val p = c.getSharedPreferences("klawiatura", Context.MODE_PRIVATE)
    companion object {
        val BOOL = mapOf("glide" to true, "suggest" to true, "caps" to true, "dots" to true, "learn" to true, "scam" to true, "both" to true, "clip" to true, "numbers" to false, "split" to false, "haptic" to true, "sound" to false, "preview" to true, "hints" to false)
        val INT = mapOf("fix" to 2, "size" to 1, "hand" to 0)
    }
    fun on(k: String) = p.getBoolean(k, BOOL[k]!!)
    fun int(k: String) = p.getInt(k, INT[k]!!)
    /** Wybrane języki pisania; pierwszy raz: języki telefonu i angielski. */
    var langs: List<String>
        get() {
            val s = p.getString("langs", null)?.split(',')?.filter { x -> Lang.ALL.any { it.code == x } }; if (!s.isNullOrEmpty()) return s
            val l = c.resources.configuration.locales; val sys = (0 until l.size()).map { l[it].language }.filter { x -> Lang.ALL.any { it.code == x } }
            return (sys.take(2) + "en").distinct().take(3)
        }
        set(v) { p.edit().putString("langs", v.joinToString(",")).apply() }
    var active: String get() = p.getString("active", null)?.takeIf { it in langs } ?: langs[0]; set(v) { p.edit().putString("active", v).apply() }
    var voice: String get() = p.getString("voice", "system")!!; set(v) { p.edit().putString("voice", v).apply() }
    val dark: Boolean get() = when (p.getString("theme", "system")) { "dark" -> true; "light" -> false; else -> c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES }
    var shortcuts: List<Pair<String, String>>
        get() = try { val a = JSONArray(p.getString("shortcuts", "[]")); (0 until a.length()).map { val o = a.getJSONObject(it); o.getString("k") to o.getString("t") } } catch (_: Exception) { emptyList() }
        set(v) { val a = JSONArray(); v.forEach { a.put(JSONObject().put("k", it.first).put("t", it.second)) }; p.edit().putString("shortcuts", a.toString()).apply() }
}

/** Napisy na klawiaturze w języku programu (te same 14 języków co w oknie ustawień). Kluczem jest polski tekst. */
object Tx {
    private val CODES = listOf("pl", "en", "de", "fr", "es", "it", "pt", "nl", "cs", "sk", "uk", "ru", "tr", "zh")
    private var d: JSONObject? = null; private var i = 1
    fun code(c: Context): String { val s = Prefs(c).p.getString("lang", null); if (s in CODES) return s!!; val l = c.resources.configuration.locales; for (k in 0 until l.size()) if (l[k].language in CODES) return l[k].language; return "en" }
    fun load(c: Context) { if (d == null) d = JSONObject(c.assets.open("teksty.json").bufferedReader().readText()); i = CODES.indexOf(code(c)) }
    fun t(k: String): String = d?.optJSONArray(k)?.getString(i) ?: k
}
