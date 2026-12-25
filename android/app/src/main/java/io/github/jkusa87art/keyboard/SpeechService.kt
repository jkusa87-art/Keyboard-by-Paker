package io.github.jkusa87art.keyboard

import android.app.Service
import android.content.Intent
import android.os.*
import android.util.Log
import com.k2fsa.sherpa.onnx.*
import java.io.File

/** Rozpoznawanie mowy w telefonie. Osobny proces: model zajmuje dużo pamięci, a klawiatura ma działać także wtedy, gdy system go zamknie. */
class SpeechService : Service() {
    companion object { const val LOAD = 1; const val SOUND = 2; const val END = 3; const val READY = 11; const val TEXT = 12; const val FAIL = 13 }
    private val thread = HandlerThread("mowa").apply { start() }; private var rec: OfflineRecognizer? = null; private val parts = ArrayList<ShortArray>()
    private val work = object : Handler(thread.looper) {
        override fun handleMessage(m: Message) { val to = m.replyTo; try { when (m.what) {
            LOAD -> { load(); to?.send(Message.obtain(null, READY)) }
            SOUND -> parts.add(m.data.getShortArray("s")!!)
            END -> { val n = parts.sumOf { it.size }; val f = FloatArray(n); var i = 0; for (p in parts) for (v in p) f[i++] = v / 32768f; parts.clear(); load(); val t0 = SystemClock.uptimeMillis(); val r = rec!!; val s = r.createStream(); s.acceptWaveform(f, 16000); r.decode(s); val t = r.getResult(s).text.trim(); s.release()
                Log.i("Paker", "mowa: ${n / 16000f} s dźwięku w ${SystemClock.uptimeMillis() - t0} ms"); to?.send(Message.obtain(null, TEXT).apply { data = Bundle().apply { putString("t", t) } }) }
        } } catch (e: Throwable) { Log.e("Paker", "mowa", e); parts.clear(); try { to?.send(Message.obtain(null, FAIL)) } catch (_: RemoteException) {} } }
    }
    private fun load() {
        if (rec != null) return; val d = Model.dir(this); val f = { n: String -> File(d, n).path }; val t0 = SystemClock.uptimeMillis()
        rec = OfflineRecognizer(config = OfflineRecognizerConfig(featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80), modelConfig = OfflineModelConfig(transducer = OfflineTransducerModelConfig(encoder = f("encoder.int8.onnx"), decoder = f("decoder.int8.onnx"), joiner = f("joiner.int8.onnx")), tokens = f("tokens.txt"), modelType = "nemo_transducer", numThreads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4))))
        Log.i("Paker", "mowa: model wczytany w ${SystemClock.uptimeMillis() - t0} ms")
    }
    private val box = Messenger(work)
    override fun onBind(i: Intent?): IBinder = box.binder
    override fun onDestroy() { super.onDestroy(); thread.quitSafely(); Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, 200) } // oddaje całą pamięć modelu
}
