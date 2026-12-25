package io.github.jkusa87art.keyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import io.github.jkusa87art.keyboard.core.*
import java.io.File
import java.util.concurrent.Executors

/** Słowniki i to, czego klawiatura się nauczyła. Cała praca idzie w jednym wątku w tle. */
object Store {
    val work = Executors.newSingleThreadExecutor { Thread(it, "slownik").apply { priority = Thread.MAX_PRIORITY } }
    private val packs = HashMap<String, Pack>(); private val main = Handler(Looper.getMainLooper())
    @Volatile var engine: Engine? = null; private set
    @Volatile var scam: Scam? = null; private set
    private var want = ""

    private fun file(c: Context, l: String) = File(c.noBackupFilesDir, "nauczone-$l.txt")
    private fun pack(c: Context, l: String): Pack = packs.getOrPut(l) {
        val lang = Lang.of(l); val t = System.nanoTime(); val lx = c.assets.open("dict/$l.bin").use(Lexicon::read)
        val own = Personal(lang); file(c, l).takeIf { it.exists() }?.let { try { own.load(it.readText()) } catch (e: Exception) { Log.w("Paker", "nauczone", e) } }
        Log.i("Paker", "słownik $l: ${lx.size} słów, ${(System.nanoTime() - t) / 1000000} ms"); Pack(lang, lx, own)
    }
    fun open(ctx: Context, main1: String, second: String?, done: () -> Unit) {
        val c = ctx.applicationContext; val k = "$main1+$second"; if (k == want && engine != null) { done(); return }; want = k; if (engine?.lang?.code != main1) engine = null
        work.execute { try { val e = Engine(pack(c, main1), second?.takeIf { it != main1 }?.let { pack(c, it) }); if (want == k) engine = e; packs.keys.retainAll(setOf(main1, second)); if (scam == null) scam = Scam(c.assets.open("ochrona.tsv").bufferedReader().readText()) } catch (e: Exception) { Log.e("Paker", "słownik", e) }; main.post(done) }
    }
    fun save(ctx: Context) { val c = ctx.applicationContext; work.execute { for ((l, p) in packs) if (p.own.changed) write(c, l, p.own) } }
    private fun write(c: Context, l: String, o: Personal) { val f = file(c, l); val t = File(f.path + ".tmp"); t.writeText(o.save()); t.renameTo(f) }
    /** Zmiana z okna ustawień; [f] dostaje pamięć danego języka. */
    fun <T> own(ctx: Context, l: String, f: (Personal) -> T): T { val c = ctx.applicationContext; return work.submit<T> { val o = packs[l]?.own ?: Personal(Lang.of(l)).also { p -> file(c, l).takeIf { it.exists() }?.let { p.load(it.readText()) } }; val r = f(o); if (o.changed) write(c, l, o); r }.get() }
}
