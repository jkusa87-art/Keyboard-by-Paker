import android.view.inputmethod.InputConnection
import io.github.jkusa87art.keyboard.Field
/** Field na atrapie wolnego programu: zgłoszenia kursora przychodzą spóźnione. */
class Slow : InputConnection { val t = StringBuilder(); var comp = 0; var dead = false; val ev = ArrayDeque<Int>()
    override fun getTextBeforeCursor(n: Int, f: Int): CharSequence? = if (dead) null else t.toString().takeLast(n)
    override fun commitText(s: CharSequence, p: Int): Boolean { t.setLength(t.length - comp); t.append(s); comp = 0; ev.add(t.length); return true }
    override fun setComposingText(s: CharSequence, p: Int): Boolean { t.setLength(t.length - comp); t.append(s); comp = s.length; ev.add(t.length); return true }
    override fun finishComposingText(): Boolean { comp = 0; ev.add(t.length); return true }
    override fun deleteSurroundingText(a: Int, b: Int): Boolean { t.setLength(t.length - a); ev.add(t.length); return true }
    override fun beginBatchEdit() = true; override fun endBatchEdit() = true }
fun main() { var clock = 0L; val c = Slow(); c.t.append("Ala "); val f = Field({ clock }) { c }; f.open(4, 4)
    fun eq(a: Any?, b: Any?) { check(a == b) { "$a ≠ $b" } }
    eq(f.before(10), "Ala "); f.compose("m"); f.compose("ma"); f.commit("ma"); f.commit(" "); f.compose("k"); eq(f.before(20), "Ala ma k"); eq(c.t.toString(), "Ala ma k")
    clock += 3000; while (c.ev.isNotEmpty()) { val e = c.ev.removeFirst(); check(!f.outside(e, e)) { "spóźnione zgłoszenie $e uznane za ruch" } }; eq(f.before(20), "Ala ma k")
    f.commit("kot"); f.finish(); f.commit(" "); f.compose("je"); clock += 3000; while (c.ev.isNotEmpty()) { val e = c.ev.removeFirst(); check(!f.outside(e, e)) { "podwójne zgłoszenie $e" } }
    check(f.outside(2, 2)); f.finish(); f.batch { f.commit("X") }; f.open(3, 7); check(f.selected); f.commit("z"); check(!f.selected); check(!f.outside(4, 4))
    c.t.setLength(0); c.t.append("Jutro "); f.open(6, 6); f.batch { f.delete(1); f.commit(". ") }; eq(f.before(9), "Jutro. "); eq(c.t.toString(), "Jutro. ")
    c.dead = true; f.open(-1, -1); eq(f.before(5), null); f.commit("a"); check(!f.outside(1, 1)); println("pole tekstowe: w porządku") }
