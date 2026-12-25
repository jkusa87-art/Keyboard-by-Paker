package io.github.jkusa87art.keyboard

import android.annotation.SuppressLint
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import io.github.jkusa87art.keyboard.core.*
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/** Klawiatura: łączy klawisze, słowniki i pole tekstowe innego programu. */
class KeyboardService : InputMethodService(), KeysView.Listener {
    lateinit var prefs: Prefs; private set
    var look = Look(false); private set
    private var root: FrameLayout? = null; private lateinit var column: LinearLayout; private lateinit var body: FrameLayout; private lateinit var row: LinearLayout; private lateinit var keys: KeysView; private lateinit var strip: Strip; private lateinit var over: Overlay
    private val ui = Handler(Looper.getMainLooper())
    private var panel: View? = null; private var dictation: Dictation? = null
    private var lang = Lang.of("pl")

    /* stan pisania */
    private val comp = StringBuilder(); private val taps = ArrayList<Tap>(); private var glided: List<String>? = null; private var answer: Engine.Answer? = null; private var job: Future<Engine.Answer?>? = null; private var gen = 0
    private var prev = ""; private var start = true; private var auto = false // spacja dodana przez klawiaturę
    private var undo: Pair<String, String>? = null; private var spaceAt = 0L; private var edited = 0L
    private var secret = false; private var plain = false; private var noFix = false; private var raw = false; private var noLearn = false; private var action = 0

    private val clips by lazy { Clips(this) }
    private var clipSeen = 0L; private var clipWarn: String? = null; private var dismissed = ""
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { newClip() }

    override fun onCreate() { super.onCreate(); prefs = Prefs(this); Tx.load(this); getSystemService(ClipboardManager::class.java).addPrimaryClipChangedListener(clipListener) }
    override fun onDestroy() { getSystemService(ClipboardManager::class.java).removePrimaryClipChangedListener(clipListener); dictation?.close(); Store.save(this); super.onDestroy() }
    override fun onEvaluateFullscreenMode() = false

    /* ---------------- okno ---------------- */
    @SuppressLint("InflateParams")
    override fun onCreateInputView(): View {
        look = Look(prefs.dark); val f = FrameLayout(this); column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        strip = Strip(this); keys = KeysView(this, this); over = Overlay(this).apply { isClickable = false; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }; keys.over = over
        body = FrameLayout(this); row = LinearLayout(this); row.addView(keys, LinearLayout.LayoutParams(0, -1, 1f)); body.addView(row, FrameLayout.LayoutParams(-1, -1))
        column.addView(strip.view, LinearLayout.LayoutParams(-1, dp(44))); column.addView(body, LinearLayout.LayoutParams(-1, keysHeight())); f.addView(column, FrameLayout.LayoutParams(-1, -2)); f.addView(over, FrameLayout.LayoutParams(-1, -1))
        f.setOnApplyWindowInsetsListener { v, i -> // miejsce na przyciski Androida pod klawiaturą
            @Suppress("DEPRECATION") val b = if (Build.VERSION.SDK_INT >= 30) i.getInsets(WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout()) else null
            @Suppress("DEPRECATION") if (b != null) v.setPadding(b.left, 0, b.right, b.bottom) else v.setPadding(0, 0, 0, i.systemWindowInsetBottom); i }
        f.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener { override fun onViewAttachedToWindow(v: View) { v.requestApplyInsets() }; override fun onViewDetachedFromWindow(v: View) {} })
        panel = null; root = f; style(); return f
    }
    fun dp(v: Int) = (v * resources.displayMetrics.density + .5f).toInt()
    private fun landscape() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    private fun rows() = 4 + if (prefs.on("numbers") && keys.mode == KeysView.LETTERS) 1 else 0
    private fun keysHeight(): Int {
        val r = when (prefs.int("size")) { 0 -> 46; 2 -> 62; 3 -> 74; else -> 54 }; val m = resources.displayMetrics
        val full = dp(r * 4 + if (prefs.on("numbers")) (r * .82f).toInt() else 0); val max = (m.heightPixels * (if (landscape()) .5f else if (prefs.int("size") == 3) .52f else .45f)).toInt(); return minOf(full, max)
    }
    private fun style() {
        look = Look(prefs.dark); root?.setBackgroundColor(look.bg); strip.style(look); keys.look = look
        window.window?.let { w -> if (Build.VERSION.SDK_INT < 35) @Suppress("DEPRECATION") { w.navigationBarColor = look.bg }; if (Build.VERSION.SDK_INT >= 29) w.isNavigationBarContrastEnforced = false
            if (Build.VERSION.SDK_INT >= 30) w.insetsController?.setSystemBarsAppearance(if (look.dark) 0 else WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS, WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS) }
        keys.big = prefs.int("size") == 3; keys.numbers = prefs.on("numbers"); keys.glideOn = prefs.on("glide") && !secret && !raw; keys.preview = prefs.on("preview") && !secret
        val wide = resources.displayMetrics.widthPixels / resources.displayMetrics.density; keys.split = prefs.on("split") && wide >= 560
        body.layoutParams = body.layoutParams.apply { height = keysHeight() }
        row.removeAllViews(); val hand = if (wide < 560 || landscape()) prefs.int("hand") else 0; val side = LinearLayout.LayoutParams(0, -1, .2f)
        if (hand == 2) row.addView(strip.side(false), side); row.addView(keys, LinearLayout.LayoutParams(0, -1, if (hand == 0) 1f else .8f)); if (hand == 1) row.addView(strip.side(true), side)
        keys.rebuild()
    }
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); if (root != null) { Tx.load(this); setInputView(onCreateInputView()); loadLang() } }

    private fun loadLang() {
        lang = Lang.of(prefs.active); keys.lang = lang; keys.globe = prefs.langs.size > 1; keys.spaceLabel = lang.name; keys.rebuild()
        val second = if (prefs.on("both") && lang.latin) prefs.langs.firstOrNull { it != lang.code && Lang.of(it).latin } else null
        Store.open(this, lang.code, second) { if (root != null) refresh() }
    }
    private val engine get() = Store.engine?.takeIf { it.lang.code == lang.code }

    override fun onStartInputView(i: EditorInfo, restarting: Boolean) {
        super.onStartInputView(i, restarting); Tx.load(this); reset(); undo = null; auto = false; closePanel()
        val cls = i.inputType and InputType.TYPE_MASK_CLASS; val v = i.inputType and InputType.TYPE_MASK_VARIATION; val text = cls == InputType.TYPE_CLASS_TEXT
        secret = (text && v in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)) || (cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        val addr = text && v in listOf(InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)
        raw = i.inputType == InputType.TYPE_NULL; plain = secret || raw || !text || addr; noLearn = secret || addr || i.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        noFix = i.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0 && i.inputType and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT == 0
        keys.mode = if (cls in listOf(InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME)) KeysView.NUMBER else KeysView.LETTERS
        keys.spare = if (addr) (if (v == InputType.TYPE_TEXT_VARIATION_URI) '/' else '@') else ','
        action = if (i.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) 0 else i.imeOptions and EditorInfo.IME_MASK_ACTION
        keys.enterIcon = when (action) { EditorInfo.IME_ACTION_SEARCH -> "search"; EditorInfo.IME_ACTION_SEND -> "send"; EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_NEXT -> "next"; EditorInfo.IME_ACTION_DONE -> "done"; else -> "enter" }; keys.enterAccent = keys.enterIcon != "enter"
        style(); loadLang(); root?.requestApplyInsets(); if (prefs.p.getBoolean("dictate", false)) { prefs.p.edit().remove("dictate").apply(); ui.postDelayed({ voice() }, 300) }
        caps(); refresh()
    }
    override fun onFinishInputView(f: Boolean) { super.onFinishInputView(f); closePanel(); reset(); Store.save(this) }
    override fun onWindowShown() { super.onWindowShown(); root?.requestApplyInsets() }
    override fun onWindowHidden() { super.onWindowHidden(); closePanel() }

    /* ---------------- pole tekstowe ---------------- */
    private val ic: InputConnection? get() = currentInputConnection
    private fun touch() { edited = SystemClock.uptimeMillis() }
    private fun reset() { comp.clear(); taps.clear(); glided = null; answer = null; job = null; gen++ }
    override fun onUpdateSelection(os: Int, oe: Int, ns: Int, ne: Int, cs: Int, ce: Int) {
        super.onUpdateSelection(os, oe, ns, ne, cs, ce)
        val late = cs == -1 && SystemClock.uptimeMillis() - edited < 400
        if (comp.isNotEmpty() && !late && (ns != ce || ne != ce)) { ic?.finishComposingText(); reset(); undo = null }
        else if (comp.isEmpty() && SystemClock.uptimeMillis() - edited > 400) { undo = null; auto = false }
        if (comp.isEmpty()) { ui.removeCallbacks(late0); ui.postDelayed(late0, 60) }
    }
    private val late0 = Runnable { if (comp.isEmpty()) { caps(); refresh() } }
    private fun before(n: Int = 80) = ic?.getTextBeforeCursor(n, 0)?.toString() ?: ""
    /** Poprzednie słowo i czy zaczyna się zdanie. */
    private fun context() {
        val b = before().trimEnd(' '); val last = b.lastOrNull(); start = last == null || last in ".!?…\n"; prev = ""
        if (!start && last != null && (last.isLetter() || last == '\'')) { var i = b.length; while (i > 0 && (b[i - 1].isLetter() || b[i - 1] == '\'' || b[i - 1] == '-')) i--; prev = b.substring(i) }
    }
    private fun caps() {
        if (keys.shift == 2) return; val m = currentInputEditorInfo?.inputType ?: 0; var s = 0
        val want = InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        if (prefs.on("caps") && !plain && comp.isEmpty() && m and want != 0) { val b = before(8); val t = b.trimEnd(' '); if ((ic?.getCursorCapsMode(m) ?: 0) != 0 || t.isEmpty() || t.last() == '\n' || (t.last() in ".!?…" && t.length < b.length)) s = 1 }
        if (keys.shift != s && !manual) { keys.shift = s; keys.rebuild() }
    }
    private var manual = false; private var shiftAt = 0L
    private fun shiftUsed() { manual = false; if (keys.shift == 1) { keys.shift = 0; keys.rebuild() } }

    /* ---------------- klawisze ---------------- */
    override fun char(ch: Char, tap: Tap?, exact: Boolean) {
        undo = null; hideWarn()
        if (tap != null && !plain) { // litera słowa
            if (glided != null) { accept(" ") }
            if (comp.isEmpty()) { context(); val b = before(1); if (b.isNotEmpty() && b[0].isLetterOrDigit()) { put("$ch"); shiftUsed(); return } } // dopisywanie w środku słowa
            comp.append(ch); taps.add(tap); touch(); ic?.setComposingText(comp, 1); shiftUsed(); ask(); return
        }
        if (ch == '\'' && comp.isNotEmpty() && glided == null) { comp.append(ch); touch(); ic?.setComposingText(comp, 1); return }
        if (comp.isNotEmpty()) finishWord(ch)
        val b = before(2)
        if (auto && ch in ".,!?;:)…" && b.endsWith(" ")) { ic?.beginBatchEdit(); ic?.deleteSurroundingText(1, 0); put(if (ch == ')' || plain) "$ch" else "$ch "); ic?.endBatchEdit(); auto = ch != ')' && !plain }
        else { put("$ch"); auto = false }
        shiftUsed(); if (keys.mode == KeysView.SYMBOLS && ch == '\'') setMode(KeysView.LETTERS); caps(); refresh(); if (ch.isDigit()) checkLeak()
    }
    private fun put(s: String) { touch(); if (raw && s.length == 1 && s[0].isDigit()) sendDownUpKeyEvents(KeyEvent.KEYCODE_0 + (s[0] - '0')) else ic?.commitText(s, 1) }
    override fun text(s: String) { undo = null; finishWord(' '); put(s); auto = false; refresh() }

    /** Prosi słownik o podpowiedzi dla wpisywanego słowa. */
    private fun ask() {
        val e = engine; val g = ++gen; answer = null; if (e == null || comp.isEmpty() || (!prefs.on("suggest") && prefs.int("fix") == 0)) { strip.words(listOf(comp.toString()), 0); return }
        val t = taps.toList(); val p = prev; val s = start; val f = if (noFix) Engine.Fix.OFF else Engine.Fix.entries[prefs.int("fix")]
        job = Store.work.submit<Engine.Answer?> { if (g != gen) return@submit null; val a = try { e.suggest(t, p, s, f) } catch (x: Exception) { android.util.Log.e("Paker", "podpowiedzi", x); null }; ui.post { if (g == gen && a != null) { answer = a; showAnswer(a) } }; a }
    }
    private fun shortcut(w: String) = prefs.shortcuts.firstOrNull { it.first.equals(w, true) }?.second
    private fun showAnswer(a: Engine.Answer) {
        val typed = comp.toString(); val s = shortcut(typed); val l = ArrayList<String>(); if (s != null) l.add(s)
        if (a.fix != null && s == null) { l.add(typed); l.add(a.fix); l.addAll(a.words.filter { it != a.fix }) } else { if (s == null) l.add(typed); l.addAll(a.words) }
        strip.words(if (prefs.on("suggest")) l else l.take(2), if (s != null) 0 else if (a.fix != null) 1 else -1)
    }
    /** Zatwierdza wpisywane słowo, w razie potrzeby poprawione. [sep] to znak, który po nim nastąpi. */
    private fun finishWord(sep: Char) {
        if (comp.isEmpty()) return; val typed = comp.toString(); if (glided != null) { ic?.finishComposingText(); learn(typed); reset(); return }
        var a = answer; if (a == null) a = try { job?.get(180, TimeUnit.MILLISECONDS) } catch (_: Exception) { null }
        val s = if (sep == ' ' || sep == '\n') shortcut(typed) else null; val out = s ?: a?.fix ?: typed; touch(); ic?.commitText(out, 1); reset()
        undo = if (out != typed) typed to out + sep else null; if (s == null) learn(out)
    }
    private fun learn(w: String) { if (noLearn || !prefs.on("learn") || !w.all { it.isLetter() || it == '\'' || it == '-' }) return; val e = engine ?: return; val p = prev; val s = start; Store.work.execute { e.learn(p, s, w) } }
    private fun accept(tail: String) { if (comp.isEmpty()) return; val w = comp.toString(); touch(); ic?.finishComposingText(); learn(w); reset(); if (tail.isNotEmpty()) put(tail) }

    override fun code(code: Int) {
        hideWarn()
        when (code) {
            KeysView.SPACE -> space(); KeysView.DEL -> back(); KeysView.ENTER -> enter()
            KeysView.SHIFT -> { val n = SystemClock.uptimeMillis(); keys.shift = if (keys.shift == 2) 0 else if (n - shiftAt < 350) 2 else if (keys.shift == 1) 0 else 1; manual = keys.shift != 0; shiftAt = n; keys.rebuild(); recase() }
            KeysView.SYM -> setMode(KeysView.SYMBOLS); KeysView.SYM2 -> setMode(KeysView.MORE); KeysView.ABC -> setMode(KeysView.LETTERS)
            KeysView.EMOJI -> openPanel(EmojiPanel(this)); KeysView.LANG -> nextLang()
        }
    }
    private fun recase() { val g = glided ?: return; val e = engine ?: return; val w = e.cased(lang.lower(comp.toString()), keys.shift); comp.clear(); comp.append(w); glided = g.map { e.cased(it, keys.shift) }; touch(); ic?.setComposingText(comp, 1); strip.words(glided!!, 0) }
    private fun setMode(m: Int) { keys.mode = m; keys.rebuild() }
    private fun space() {
        val n = SystemClock.uptimeMillis()
        if (comp.isNotEmpty()) { finishWord(' '); put(" "); auto = false }
        else if (auto) { auto = false; if (!before(1).endsWith(" ")) put(" ") }
        else if (prefs.on("dots") && !plain && n - spaceAt < 420 && Regex("[\\p{L}\\p{N})] $").containsMatchIn(before(2))) { ic?.beginBatchEdit(); ic?.deleteSurroundingText(1, 0); put(". "); ic?.endBatchEdit(); spaceAt = 0; caps(); refresh(); return }
        else put(" ")
        spaceAt = n; if (keys.mode == KeysView.SYMBOLS || keys.mode == KeysView.MORE) setMode(KeysView.LETTERS); caps(); refresh()
    }
    private fun back() {
        val u = undo; undo = null; auto = false
        if (u != null && comp.isEmpty() && before(u.second.length) == u.second) { // cofnięcie poprawki: wraca to, co wpisano, i nie będzie już poprawiane
            touch(); ic?.beginBatchEdit(); ic?.deleteSurroundingText(u.second.length, 0); ic?.commitText(u.first + " ", 1); ic?.endBatchEdit(); if (shortcut(u.first) == null) { val e = engine; val w = u.first; Store.work.execute { e?.keep(w); if (!noLearn && prefs.on("learn")) e?.main?.own?.add(w) } }; refresh(); return
        }
        if (glided != null) { touch(); ic?.setComposingText("", 1); ic?.finishComposingText(); reset(); caps(); refresh(); return }
        if (comp.isNotEmpty()) {
            val c = comp.last(); comp.setLength(comp.length - 1); if (c.isLetter() && taps.isNotEmpty()) taps.removeAt(taps.size - 1); touch(); ic?.setComposingText(comp, 1)
            if (comp.isEmpty()) { ic?.finishComposingText(); reset(); caps(); refresh() } else ask(); return
        }
        if (raw) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) else {
            touch(); if (!ic?.getSelectedText(0).isNullOrEmpty()) ic?.commitText("", 1) else { val b = before(16); if (b.isEmpty()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) else { val it = android.icu.text.BreakIterator.getCharacterInstance(); it.setText(b); val e = it.last(); ic?.deleteSurroundingText(e - it.previous(), 0) } } }
        caps(); refresh()
    }
    override fun deleteWord() {
        undo = null; auto = false; if (comp.isNotEmpty()) { touch(); ic?.setComposingText("", 1); ic?.finishComposingText(); reset() }
        else { val b = before(64); if (b.isEmpty()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) else { var i = b.length; while (i > 0 && b[i - 1].isWhitespace()) i--; if (i > 0 && !b[i - 1].isLetterOrDigit()) i-- else while (i > 0 && (b[i - 1].isLetterOrDigit() || b[i - 1] == '\'')) i--; touch(); ic?.deleteSurroundingText(b.length - i, 0) } }
        caps(); refresh()
    }
    private fun enter() {
        finishWord('\n'); undo = null; auto = false; touch()
        if (action != 0 && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) ic?.performEditorAction(action) else if (raw) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) else if (currentInputEditorInfo.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0 || currentInputEditorInfo.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) ic?.commitText("\n", 1) else sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        caps(); refresh()
    }
    override fun cursor(step: Int) {
        undo = null; auto = false; if (comp.isNotEmpty()) accept(""); touch(); if (step == 0) return
        if (raw) { repeat(kotlin.math.abs(step)) { sendDownUpKeyEvents(if (step < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT) }; return }
        val t = ic?.getExtractedText(android.view.inputmethod.ExtractedTextRequest(), 0); if (t == null) { sendDownUpKeyEvents(if (step < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT); return }
        val len = t.text?.length ?: 0; var p = t.selectionEnd; repeat(kotlin.math.abs(step)) { if (step < 0 && p > 0) { p--; if (p > 0 && t.text[p].isLowSurrogate()) p-- } else if (step > 0 && p < len) { p++; if (p < len && t.text[p].isLowSurrogate()) p++ } }; ic?.setSelection(t.startOffset + p, t.startOffset + p)
    }
    override fun glide(x: FloatArray, y: FloatArray, n: Int) {
        undo = null; hideWarn(); val e = engine; if (e == null || plain) return; val st = if (keys.shift == 2) 2 else keys.shift
        if (comp.isNotEmpty()) { finishWord(' '); put(" ") } else { val b = before(1); if (b.isNotEmpty() && (b[0].isLetterOrDigit() || b[0] in ".,!?;:)")) put(" ") }
        undo = null; context(); val p = prev; val s = start; val g = ++gen
        val f = Store.work.submit<List<String>> { try { e.glide(x, y, n, p, s, st) } catch (ex: Exception) { android.util.Log.e("Paker", "przesuwanie", ex); emptyList() } }
        val l = try { f.get(700, TimeUnit.MILLISECONDS) } catch (_: Exception) { emptyList() }; if (g != gen || l.isEmpty()) return
        comp.append(l[0]); glided = l; touch(); ic?.setComposingText(comp, 1); shiftUsed(); auto = false; strip.words(l, 0)
    }
    override fun holdSpace() { if (prefs.langs.size > 1) nextLang() else getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
    private fun nextLang() { accept(""); val l = prefs.langs; prefs.active = l[(l.indexOf(prefs.active) + 1) % l.size]; loadLang(); caps() }
    override fun feedback(code: Int) {
        if (prefs.on("haptic")) keys.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (prefs.on("sound")) getSystemService(AudioManager::class.java).playSoundEffect(when (code) { KeysView.DEL -> AudioManager.FX_KEYPRESS_DELETE; KeysView.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR; KeysView.ENTER -> AudioManager.FX_KEYPRESS_RETURN; else -> AudioManager.FX_KEYPRESS_STANDARD }, .5f)
    }

    /* ---------------- pasek podpowiedzi ---------------- */
    fun pick(w: String) {
        undo = null; val typed = comp.toString()
        if (glided != null) { if (w == typed) { accept(" "); auto = true; caps(); refresh(); return }; comp.clear(); comp.append(w); touch(); ic?.setComposingText(comp, 1); strip.words(glided!!, glided!!.indexOf(w)); return }
        touch(); if (comp.isNotEmpty()) { ic?.commitText("$w ", 1); val own = w == typed; reset(); if (shortcut(typed) != w) { if (own && !noLearn && prefs.on("learn")) { val e = engine; Store.work.execute { if (e != null && !e.known(w)) { e.main.own.add(w); e.keep(w) } } }; learn(w) } }
        else { val b = before(1); context(); ic?.commitText((if (b.isNotEmpty() && !b[0].isWhitespace() && b[0] !in "([„\"'/-") " " else "") + "$w ", 1); learn(w) }
        auto = true; caps(); refresh()
    }
    fun forget(w: String) { val e = engine ?: return; Store.work.execute { e.forget(w) }; if (comp.isNotEmpty() && glided == null) ask() else refresh() }
    /** Gdy nic nie jest wpisywane: następne słowa, świeży schowek albo przyciski. */
    fun refresh() {
        if (root == null || comp.isNotEmpty() || panel != null) return
        if (secret) { strip.note(Tx.t("Pole hasła: klawiatura niczego tu nie zapamiętuje")); return }
        if (warn != null) return
        val c = clips.fresh(); if (c != null && clipSeen != c.time && before(1).isEmpty() && !raw) { strip.paste(c.text, clipWarn); return }
        val e = engine; if (plain || e == null || !prefs.on("suggest")) { strip.tools(); return }
        context(); val b = before(1); if (b.isNotEmpty() && !b[0].isWhitespace() && b[0].isLetterOrDigit()) { strip.tools(); return }
        val p = prev; val s = start; val g = gen; if (p.isEmpty() && !s) { strip.tools(); return }
        Store.work.execute { val l = try { e.next(p, s) } catch (_: Exception) { emptyList() }; ui.post { if (g == gen && comp.isEmpty() && warn == null && panel == null) if (l.isEmpty() || (s && before(1).isEmpty())) strip.tools() else strip.words(l, -1) } }
    }

    /* ---------------- ostrzeżenia ---------------- */
    private var warn: String? = null
    private fun hideWarn() { if (warn != null) { warn = null; strip.tools() } }
    private fun checkLeak() { if (!prefs.on("scam") || secret || plain) return; val b = before(200); val k = Scam.leaking(b) ?: return; val id = k + b.takeLast(20); if (id == dismissed) return; dismissed = id; warn = k
        strip.warn(if (k == "blik") Tx.t("Kod BLIK to pieniądze. Zanim go wyślesz, zadzwoń do tej osoby.") else Tx.t("To wygląda na numer karty. Nie wysyłaj go w wiadomości."), null) { warn = null; refresh() } }
    private fun newClip() {
        val cm = getSystemService(ClipboardManager::class.java); val d = try { cm.primaryClip } catch (_: Exception) { null } ?: return
        if (Build.VERSION.SDK_INT >= 24 && d.description.extras?.getBoolean(if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE") == true || secret) return
        val t = d.getItemAt(0)?.text?.toString()?.takeIf { it.isNotBlank() && it.length < 20000 } ?: return; clips.add(t, prefs.on("clip")); clipWarn = null
        if (prefs.on("scam")) { val s = Store.scam; if (s != null) Store.work.execute { val k = try { s.check(t) } catch (_: Exception) { null }; ui.post { clipWarn = k; refresh() } } else refresh() } else refresh()
    }
    fun paste(t: String, sure: Boolean = false) {
        val s = Store.scam; if (!sure && prefs.on("scam") && s != null) { val k = try { Store.work.submit<String?> { s.check(t) }.get(400, TimeUnit.MILLISECONDS) } catch (_: Exception) { null }; if (k != null) { closePanel(); warn = k; strip.warn(Tx.t(if (k == "link") "ochrona:link" else "ochrona:$k"), Tx.t("Wklej mimo to")) { ok -> warn = null; if (ok) paste(t, true) else { seenClip(); refresh() } }; return } }
        accept(""); undo = null; put(t); auto = false; seenClip(); refresh()
    }
    fun seenClip() { clips.fresh()?.let { clipSeen = it.time } }

    /* ---------------- panele ---------------- */
    fun openPanel(p: View) { accept(""); closePanel(); panel = p; row.visibility = View.GONE; body.addView(p, FrameLayout.LayoutParams(-1, -1)) }
    fun closePanel() { dictation?.stop(); val p = panel ?: return; panel = null; body.removeView(p); row.visibility = View.VISIBLE; if (root != null) strip.tools() }
    fun clipboard() { if (panel is ClipPanel) { closePanel(); refresh() } else openPanel(ClipPanel(this, clips)) }
    fun shortcutsPanel() { if (panel is ShortPanel) { closePanel(); refresh() } else openPanel(ShortPanel(this)) }
    fun emojiPanel() { if (panel is EmojiPanel) { closePanel(); refresh() } else openPanel(EmojiPanel(this)) }
    fun insert(t: String, learnIt: Boolean = false) { touch(); undo = null; auto = false; ic?.commitText(t, 1) }
    fun back1() = back()
    fun settings(tab: String = "") { requestHideSelf(0); startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("tab", tab)) }
    fun hand() { prefs.p.edit().putInt("hand", (prefs.int("hand") + 1) % 3).apply(); style() }
    fun handSwap(v: Int) { prefs.p.edit().putInt("hand", v).apply(); style() }
    fun voice() {
        if (secret) return; if (panel is VoicePanel) { closePanel(); refresh(); return }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) { requestHideSelf(0); startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("mic", true)); return }
        val v = VoicePanel(this); openPanel(v); val d = dictation ?: Dictation(this).also { dictation = it }
        d.start(lang, v) { t -> spoken(t) }
    }
    /** Wstawia podyktowany fragment, dbając o odstęp i wielką literę. */
    private fun spoken(t0: String) {
        var t = t0.trim(); if (t.isEmpty()) return; val b = before(3); val e = b.trimEnd(' '); if (e.isEmpty() || e.last() in ".!?\n") t = lang.cap(t); touch()
        ic?.commitText((if (b.isNotEmpty() && !b.last().isWhitespace() && t[0] !in ".,!?;:\n") " " else "") + t + if (t.endsWith("\n")) "" else " ", 1); auto = true
        if (t[0] in ".,!?;:" && b.endsWith(" ")) { ic?.deleteSurroundingText(t.length + 2, 0); ic?.commitText("$t ", 1) }
    }
    fun typing() = comp.isNotEmpty() && glided == null
}
