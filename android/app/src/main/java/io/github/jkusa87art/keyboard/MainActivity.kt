package io.github.jkusa87art.keyboard

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.webkit.WebViewAssetLoader
import io.github.jkusa87art.keyboard.core.Lang
import org.json.JSONArray
import org.json.JSONObject

/** Okno ustawień. Interfejs to wspólny kod z folderu shared/ (WebView). */
class MainActivity : Activity() {
    private lateinit var web: WebView; private lateinit var prefs: Prefs; private var ready = false; private var tab: String? = null; private val ui = Handler(Looper.getMainLooper())
    companion object { private var goneAt = -60_000L; private const val HOST = "appassets.androidplatform.net"; private const val MIC = 1; private const val MIC_BACK = 2 }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); prefs = Prefs(this); Tx.load(this)
        window.statusBarColor = Color.parseColor("#0B101B"); window.navigationBarColor = Color.parseColor("#0B101B")
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true) // tylko wersja testowa
        web = WebView(this); web.setBackgroundColor(Color.parseColor("#0B101B")); web.settings.javaScriptEnabled = true; web.settings.domStorageEnabled = true; web.settings.allowFileAccess = false; web.settings.allowContentAccess = false
        val loader = WebViewAssetLoader.Builder().addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web.webViewClient = object : WebViewClient() {
            /* Gdy systemowi zabraknie pamięci, zamyka proces strony. Bez tej obsługi Android zamykał wtedy cały program. */
            override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                android.util.Log.w("PakerKeyboard", "WebView renderer gone, crash=" + detail.didCrash())
                (view.parent as? android.view.ViewGroup)?.removeView(view)
                ready = false; gone = true; if (shown) window.decorView.post { revive() }
                return true
            }
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? = loader.shouldInterceptRequest(r.url)
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean { if (r.url.host == HOST) return false; open(r.url.toString()); return true }
            override fun onPageFinished(v: WebView, url: String) { ready = true; push(); tab?.let { go(it) } }
        }
        web.addJavascriptInterface(Bridge(), "PakerAndroid")
        val root = FrameLayout(this); root.addView(web, FrameLayout.LayoutParams(-1, -1)); setContentView(PakerEdge.wrap(this, root)); web.loadUrl("https://$HOST/assets/ui/index.html"); extra(intent)
    }
    private var gone = false
    /** Okno od nowa: od razu, gdy je widać, a w tle dopiero po powrocie. */
    private fun revive() {
        if (!gone || isFinishing || isDestroyed) return
        gone = false; val now = android.os.SystemClock.elapsedRealtime(); val again = now - goneAt < 10_000; goneAt = now
        if (again) finish() else recreate() // pada raz za razem: nie kręcimy się w kółko
    }
    private var shown = false
    override fun onStart() { super.onStart(); shown = true; if (gone) window.decorView.post { revive() } }
    override fun onStop() { shown = false; super.onStop() }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); extra(i) }
    private fun extra(i: Intent) { if (i.getBooleanExtra("mic", false)) { i.removeExtra("mic"); requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC_BACK) }; i.getStringExtra("tab")?.takeIf { it.isNotEmpty() }?.let { tab = it; if (ready) go(it) } }
    private fun go(t: String) { tab = null; web.evaluateJavascript("window.PakerKeys&&PakerKeys.tab(${JSONObject.quote(t)})", null) }
    private val tick = object : Runnable { override fun run() { push(); ui.postDelayed(this, 1000) } }
    override fun onResume() { super.onResume(); ui.post(tick) }
    override fun onPause() { ui.removeCallbacks(tick); super.onPause() }
    override fun onWindowFocusChanged(f: Boolean) { super.onWindowFocusChanged(f); if (f) push() }
    override fun onDestroy() { web.destroy(); super.onDestroy() }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { web.evaluateJavascript("window.PakerKeys&&PakerKeys.back()") { if (it != "true" && !isFinishing) finish() } }

    private fun open(u: String) { if (Regex("^(https|mailto):").containsMatchIn(u)) try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (_: ActivityNotFoundException) {} }
    private var last = ""
    private fun push() { if (!ready || isDestroyed) return; val s = state().toString(); if (s == last) return; last = s; web.evaluateJavascript("window.PakerKeys&&PakerKeys.state($s)", null) }
    private fun state(): JSONObject {
        val im = getSystemService(InputMethodManager::class.java); val chosen = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        val o = JSONObject().put("enabled", im.enabledInputMethodList.any { it.packageName == packageName }).put("chosen", chosen.startsWith("$packageName/")).put("mic", checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        val p = JSONObject(); Prefs.BOOL.keys.forEach { p.put(it, prefs.on(it)) }; Prefs.INT.keys.forEach { p.put(it, prefs.int(it)) }; o.put("p", p).put("voice", prefs.voice).put("langs", JSONArray(prefs.langs)).put("active", prefs.active).put("model", Model.state(this)).put("wide", resources.configuration.smallestScreenWidthDp >= 560)
        o.put("all", JSONArray().also { a -> Lang.ALL.forEach { a.put(JSONArray().put(it.code).put(it.name)) } }).put("voiceLangs", JSONArray(Model.LANGS.toList()))
        return o.put("short", JSONArray().also { a -> prefs.shortcuts.forEach { a.put(JSONObject().put("k", it.first).put("t", it.second)) } })
    }
    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(code, p, r); val ok = r.firstOrNull() == PackageManager.PERMISSION_GRANTED
        if (!ok && p.isNotEmpty() && !shouldShowRequestPermissionRationale(p[0])) try { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) } catch (_: Exception) {}
        if (ok && code == MIC_BACK) { prefs.p.edit().putBoolean("dictate", true).apply(); moveTaskToBack(true) }; push()
    }

    /** Most JS → Android (window.PakerAndroid). */
    inner class Bridge {
        /** „Aktualizuj” przy nowej wersji: Menedżer aplikacji Paker instaluje sam; bez niego program otwiera plik z wydania. */
        @JavascriptInterface fun openManager(): Boolean {
            val p = "io.github.jkusa87art.pakermenedzer"; val i = packageManager.getLaunchIntentForPackage(p) ?: packageManager.getLeanbackLaunchIntentForPackage(p) ?: return false
            runOnUiThread { try { startActivity(i) } catch (e: android.content.ActivityNotFoundException) { } }; return true
        }
        @JavascriptInterface fun state(): String = this@MainActivity.state().toString()
        @JavascriptInterface fun version(): String = packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        @JavascriptInterface fun openUrl(u: String) { runOnUiThread { open(u) } }
        @JavascriptInterface fun setLang(l: String) { prefs.p.edit().putString("lang", l).apply(); runOnUiThread { Tx.load(this@MainActivity) } }
        @JavascriptInterface fun setTheme(t: String) { prefs.p.edit().putString("theme", t).apply() }
        @JavascriptInterface fun learned(l: String): String = JSONArray(Store.own(this@MainActivity, l) { it.list() }).toString()
        @JavascriptInterface fun cmd(name: String, arg: String) { runOnUiThread { if (!isDestroyed) { run(name, arg); push() } } }
        private fun run(name: String, arg: String) {
            val c = this@MainActivity; val e = prefs.p.edit()
            when (name) {
                "enable" -> try { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) } catch (_: Exception) {}
                "choose" -> getSystemService(InputMethodManager::class.java).showInputMethodPicker()
                "bool" -> { val (k, v) = arg.split(':'); if (k in Prefs.BOOL) e.putBoolean(k, v == "1").apply() }
                "int" -> { val (k, v) = arg.split(':'); if (k in Prefs.INT) e.putInt(k, v.toInt()).apply() }
                "voice" -> prefs.voice = if (arg == "offline") "offline" else "system"
                "langs" -> { val l = arg.split(',').filter { x -> Lang.ALL.any { it.code == x } }; if (l.isNotEmpty()) prefs.langs = l }
                "mic" -> requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC)
                "model" -> when (arg) { "wifi" -> Model.download(c, false); "any" -> Model.download(c, true); else -> { Model.remove(c); prefs.voice = "system" } }
                "short" -> { val a = JSONArray(arg); prefs.shortcuts = (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getString("k") to o.getString("t") } } }
                "unlearn" -> { val (l, w) = arg.split(':', limit = 2); Store.own(c, l) { it.forget(w) } }
                "clear" -> Store.own(c, arg) { it.clear() }
            }
        }
    }
}
