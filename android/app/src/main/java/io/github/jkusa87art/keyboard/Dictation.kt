package io.github.jkusa87art.keyboard

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.*
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import io.github.jkusa87art.keyboard.core.Lang
import java.io.File
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/** Dyktowanie: bez internetu (model w telefonie) albo rozpoznawanie mowy, które ma telefon. */
class Dictation(private val c: KeyboardService) {
    private val ui = Handler(Looper.getMainLooper()); private var panel: VoicePanel? = null; private var out: (String) -> Unit = {}; @Volatile private var run = 0
    private var sys: SpeechRecognizer? = null; private var lang = Lang.of("pl")

    fun start(l: Lang, p: VoicePanel, f: (String) -> Unit) { stop(); lang = l; panel = p; out = f; run++; if (Prefs(c).voice == "offline" && l.code in Model.LANGS && Model.ready(c)) offline(run) else system(run) }
    fun stop() { if (panel == null) return; run++; panel = null; sys?.let { try { it.stopListening() } catch (_: Exception) {}; val s = it; sys = null; ui.postDelayed({ s.destroy() }, 1500) }; ui.postDelayed(free, 180_000) }
    fun close() { stop(); ui.removeCallbacks(free); free.run() }

    /* ---------------- rozpoznawanie z telefonu ---------------- */
    private fun system(id: Int) {
        val p = panel ?: return; if (!SpeechRecognizer.isRecognitionAvailable(c)) { p.status(Tx.t("Ten telefon nie ma rozpoznawania mowy. W ustawieniach pobierz dyktowanie bez internetu.")); return }
        p.status(Tx.t("Mów…")); val r = SpeechRecognizer.createSpeechRecognizer(c); sys = r; var fails = 0
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, TAG[lang.code]).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, c.packageName)
        if (Build.VERSION.SDK_INT >= 33) i.putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
        fun text(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(b: Bundle?) {}; override fun onBeginningOfSpeech() {}; override fun onBufferReceived(b: ByteArray?) {}; override fun onEndOfSpeech() {}; override fun onEvent(t: Int, b: Bundle?) {}
            override fun onRmsChanged(v: Float) { if (id == run) panel?.level((v + 2) / 12) }
            override fun onPartialResults(b: Bundle?) { if (id == run) panel?.partial(text(b)) }
            override fun onResults(b: Bundle?) { val t = text(b); if (t.isNotEmpty()) { fails = 0; out(words(t)) }; if (id == run) { panel?.partial(""); r.startListening(i) } }
            override fun onError(e: Int) { if (id != run) return
                if ((e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) && fails++ < 2) { r.startListening(i); return }
                panel?.level(0f); panel?.status(when (e) { SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> Tx.t("Brak internetu. W ustawieniach możesz pobrać dyktowanie bez internetu."); SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> Tx.t("Nic nie słychać. Dotknij mikrofonu, żeby spróbować jeszcze raz."); else -> Tx.t("Rozpoznawanie mowy nie działa. Spróbuj jeszcze raz.") }) }
        }); r.startListening(i)
    }
    /** „kropka”, „przecinek”, „nowa linia”… wypowiedziane jako polecenia. */
    private fun words(t: String): String { var s = " $t "; for ((w, z) in SAY[lang.code] ?: return t) s = s.replace(Regex("(?i)\\s+${Regex.escape(w)}(?=\\s)"), z); return s.replace(Regex("([.?!] )(\\p{Ll})")) { it.groupValues[1] + it.groupValues[2].uppercase() }.trim(' ') }

    /* ---------------- bez internetu ---------------- */
    private var svc: Messenger? = null; private var bound = false; private var onSvc: ((Messenger) -> Unit)? = null; private var pending = 0; private var ready = false
    private val conn = object : ServiceConnection { override fun onServiceConnected(n: ComponentName?, b: IBinder?) { svc = Messenger(b); onSvc?.invoke(svc!!) }; override fun onServiceDisconnected(n: ComponentName?) { svc = null; ready = false; if (panel != null) panel?.status(Tx.t("Rozpoznawanie mowy nie działa. Spróbuj jeszcze raz.")) } }
    private val free = Runnable { if (bound) { c.unbindService(conn); bound = false; svc = null; ready = false } }
    private val reply = Messenger(object : Handler(Looper.getMainLooper()) { override fun handleMessage(m: Message) { when (m.what) {
        SpeechService.READY -> { ready = true; panel?.status(Tx.t("Mów…")) }
        SpeechService.TEXT -> { pending--; val t = m.data.getString("t") ?: ""; if (t.isNotEmpty()) out(t); if (pending <= 0) panel?.partial("") }
        SpeechService.FAIL -> { pending = 0; panel?.status(Tx.t("Za mało pamięci na dyktowanie bez internetu. Zamknij inne programy albo wybierz w ustawieniach rozpoznawanie z telefonu.")) }
    } } })
    private fun offline(id: Int) {
        ui.removeCallbacks(free); panel?.status(if (ready) Tx.t("Mów…") else Tx.t("Mów, wczytuję model…")); pending = 0; onSvc = { it.send(Message.obtain(null, SpeechService.LOAD).apply { replyTo = reply }) }
        val s = svc; if (s != null) onSvc!!(s) else bound = c.bindService(Intent(c, SpeechService::class.java), conn, Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT)
        Thread({ record(id) }, "mikrofon").start()
    }
    @SuppressLint("MissingPermission")
    private fun record(id: Int) {
        val test = File(c.getExternalFilesDir(null), "test.pcm").takeIf { BuildConfig.DEBUG && it.exists() }?.inputStream() // próba na emulatorze: nagranie zamiast mikrofonu
        val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT); val a = if (test != null) null else try { AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(min, 32000)).also { it.startRecording() } } catch (_: Exception) { null }
        if (test == null && a?.recordingState != AudioRecord.RECORDSTATE_RECORDING) { a?.release(); ui.post { if (id == run) panel?.status(Tx.t("Mikrofon jest zajęty przez inny program.")) }; return }
        val f = ShortArray(480); val buf = ArrayList<ShortArray>(); var floor = 200.0; var speech = 0; var quiet = 0; var idle = 0; val tb = ByteArray(960)
        while (id == run) {
            val n = if (test != null) { val k = test.read(tb); Thread.sleep(8); if (k <= 0) { f.fill(0); 480 } else { for (i in 0 until k / 2) f[i] = ((tb[2 * i].toInt() and 255) or (tb[2 * i + 1].toInt() shl 8)).toShort(); k / 2 } } else a!!.read(f, 0, 480); if (n <= 0) break
            var e = 0.0; for (i in 0 until n) e += f[i].toDouble() * f[i]; val rms = sqrt(e / n); floor = if (rms < floor) floor * .9 + rms * .1 else floor * 1.002; val loud = rms > max(floor * 2.6, 160.0); val lv = ((20 * log10(rms + 1) - 38) / 40).toFloat(); ui.post { if (id == run) panel?.level(lv) }
            buf.add(f.copyOf(n)); if (loud) { speech++; quiet = 0; idle = 0 } else { quiet++; idle++ }
            if (speech < 5) { while (buf.size > 14) buf.removeAt(0); if (quiet > 40) speech = 0 } // czekamy na mowę, zostawiając 0,4 s zapasu
            else if (quiet > 24 || (buf.size > 700 && quiet > 6) || buf.size > 950) { send(buf); buf.clear(); speech = 0; quiet = 0 }
            if (idle > 400 && buf.size < 30) { ui.post { if (id == run) { c.closePanel(); c.refresh() } }; break } // 12 s ciszy: mikrofon sam się wyłącza
        }
        if (speech >= 5) send(buf); try { a?.stop() } catch (_: Exception) {}; a?.release(); test?.close()
    }
    private fun send(l: List<ShortArray>) {
        val all = ShortArray(l.sumOf { it.size }); var i = 0; for (x in l) { x.copyInto(all, i); i += x.size }
        ui.post { val s = svc; if (s == null) { val was = onSvc; onSvc = { m -> was?.invoke(m); post(m, all) } } else post(s, all) }
    }
    private fun post(s: Messenger, all: ShortArray) { try { pending++; panel?.partial(Tx.t("Zapisuję…")); for (o in all.indices step 48000) s.send(Message.obtain(null, SpeechService.SOUND).apply { data = Bundle().apply { putShortArray("s", all.copyOfRange(o, minOf(all.size, o + 48000))) } }); s.send(Message.obtain(null, SpeechService.END).apply { replyTo = reply }) } catch (_: RemoteException) { pending = 0 } }

    companion object {
        private val TAG = mapOf("pl" to "pl-PL", "en" to "en-US", "de" to "de-DE", "fr" to "fr-FR", "es" to "es-ES", "it" to "it-IT", "pt" to "pt-PT", "nl" to "nl-NL", "cs" to "cs-CZ", "sk" to "sk-SK", "uk" to "uk-UA", "ru" to "ru-RU", "tr" to "tr-TR")
        private val SAY = mapOf("pl" to listOf("znak zapytania" to "?", "pytajnik" to "?", "wykrzyknik" to "!", "przecinek" to ",", "kropka" to ".", "dwukropek" to ":", "nowa linia" to "\n", "nowy wiersz" to "\n"), "en" to listOf("question mark" to "?", "exclamation mark" to "!", "comma" to ",", "full stop" to ".", "new line" to "\n"), "de" to listOf("Fragezeichen" to "?", "Ausrufezeichen" to "!", "Komma" to ",", "neue Zeile" to "\n"))
    }
}
