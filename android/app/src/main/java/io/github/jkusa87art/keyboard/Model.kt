package io.github.jkusa87art.keyboard

import android.app.ActivityManager
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Model mowy do dyktowania bez internetu: NVIDIA Parakeet TDT 0.6B v3 (CC BY 4.0) w wersji dla sherpa-onnx. Pobierany tylko na życzenie. */
object Model {
    private const val BASE = "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8/resolve/1b9656b62082e659d631466eedad15e7fa75b2e0/"
    class Part(val name: String, val size: Long, val sha: String)
    val PARTS = listOf(Part("encoder.int8.onnx", 653312901, "75746d7d8c3c386eb12e4a853f97bc821c577f2635aba078777ed3466c5dfd2f"), Part("decoder.int8.onnx", 11845274, "0222a86147299d4dee90edf95b6d13827edb42ad8b7c9cf0b2582f030937c0b5"), Part("joiner.int8.onnx", 6355277, "cbd02f3696e9944970111fb439d9c3fd365a80374565f13f2b9c7007d253fc98"), Part("tokens.txt", 93939, "d58544679ea4bc6ac563d1f545eb7d474bd6cfa467f0a6e2c1dc1c7d37e3c35d"))
    val LANGS = setOf("pl", "en", "de", "fr", "es", "it", "pt", "nl", "cs", "sk", "uk", "ru")
    val TOTAL = PARTS.sumOf { it.size }
    fun dir(c: Context) = File(c.getExternalFilesDir(null) ?: c.filesDir, "mowa")
    private fun flag(c: Context) = File(dir(c), "gotowe")
    fun ready(c: Context) = flag(c).exists() && PARTS.all { File(dir(c), it.name).length() == it.size }
    /** Model zajmuje w pracy ok. 1,5 GB pamięci. */
    fun strong(c: Context): Boolean { val m = ActivityManager.MemoryInfo(); c.getSystemService(ActivityManager::class.java).getMemoryInfo(m); return m.totalMem > 5_000_000_000L && android.os.Build.SUPPORTED_64_BIT_ABIS.isNotEmpty() }
    private fun dm(c: Context) = c.getSystemService(DownloadManager::class.java)
    private fun ids(c: Context) = Prefs(c).p.getString("model", "")!!.split(',').mapNotNull { it.toLongOrNull() }.toLongArray()
    @Volatile private var checking = false; @Volatile private var bad = false

    fun download(c: Context, mobile: Boolean) {
        remove(c); bad = false; dir(c).mkdirs(); if (dir(c).usableSpace < TOTAL + 300_000_000L) { Prefs(c).p.edit().putString("modelErr", "space").apply(); return }
        val l = PARTS.map { p -> dm(c).enqueue(DownloadManager.Request(Uri.parse(BASE + p.name)).setTitle(Tx.t("Model dyktowania")).setAllowedOverMetered(mobile).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE).setDestinationUri(Uri.fromFile(File(dir(c), p.name)))) }
        Prefs(c).p.edit().putString("model", l.joinToString(",")).remove("modelErr").apply()
    }
    fun remove(c: Context) { val i = ids(c); if (i.isNotEmpty()) dm(c).remove(*i); Prefs(c).p.edit().remove("model").remove("modelErr").apply(); dir(c).listFiles()?.forEach { it.delete() } }

    fun state(c: Context): JSONObject {
        val o = JSONObject().put("size", TOTAL).put("strong", strong(c)); if (ready(c)) return o.put("s", "ready"); val err = Prefs(c).p.getString("modelErr", null); if (err != null) return o.put("s", "error").put("why", err)
        val i = ids(c); if (i.isEmpty()) return o.put("s", "none"); if (checking) return o.put("s", "check"); var got = 0L; var ok = 0; var wait = false; var fail = false; var n = 0
        dm(c).query(DownloadManager.Query().setFilterById(*i)).use { q -> while (q.moveToNext()) { n++; got += maxOf(0, q.getLong(q.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))); when (q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) { DownloadManager.STATUS_SUCCESSFUL -> ok++; DownloadManager.STATUS_FAILED -> fail = true; DownloadManager.STATUS_PAUSED -> wait = true } } }
        if (fail || n < PARTS.size) { fail(c, "net"); return o.put("s", "error").put("why", "net") }
        if (ok == PARTS.size) { check(c.applicationContext); return o.put("s", "check") }
        return o.put("s", if (wait) "wait" else "load").put("got", got)
    }
    private fun fail(c: Context, w: String) { remove(c); Prefs(c).p.edit().putString("modelErr", w).apply() }
    private fun check(c: Context) { synchronized(this) { if (checking) return; checking = true }
        Thread { try { val good = PARTS.all { p -> val d = MessageDigest.getInstance("SHA-256"); File(dir(c), p.name).inputStream().use { s -> val b = ByteArray(1 shl 18); while (true) { val n = s.read(b); if (n < 0) break; d.update(b, 0, n) } }; d.digest().joinToString("") { "%02x".format(it) } == p.sha }
            if (good) { flag(c).createNewFile(); val p = Prefs(c); p.p.edit().remove("model").apply(); p.voice = "offline" } else fail(c, "file") } catch (_: Exception) { fail(c, "file") } finally { checking = false } }.start() }
}
