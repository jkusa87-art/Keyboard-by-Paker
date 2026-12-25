package io.github.jkusa87art.keyboard

import android.view.inputmethod.InputConnection

/** Pole tekstowe innego programu. Pamięta tekst przed kursorem, żeby nie pytać o niego przy każdym klawiszu: wolny program nie wstrzymuje wtedy pisania. */
class Field(private val now: () -> Long, private val conn: () -> InputConnection?) {
    var selected = false; private set // zaznaczony tekst: następny znak go zastąpi
    private var asked = -5000L; private var edited = -5000L
    private val text = StringBuilder(); private var comp = 0; private var valid = false; private var all = false; private var pos = -1; private var seen = -1; private val mine = ArrayDeque<Int>()
    private val ic get() = conn()

    /** [known] = tekst przed kursorem podany przy otwarciu pola. */
    fun open(a: Int, b: Int, known: CharSequence? = null) { text.setLength(0); comp = 0; valid = false; asked = -5000L; pos = minOf(a, b); selected = a != b; seen = pos; mine.clear()
        if (a == 0 && b == 0) { valid = true; all = true } else if (known != null) { text.append(known.takeLast(400)); valid = true; all = known.length < 400 && known.length == pos } }
    fun stale() { valid = false; pos = -1; mine.clear(); edited = now() }
    private fun load() { if (valid || now() - asked < 700) return; val t = ic?.getTextBeforeCursor(400, 0); if (t == null) { asked = now(); return }; asked = -5000L; text.setLength(0); text.append(t); all = t.length < 400; valid = true }
    /** Do [n] znaków przed kursorem; null, gdy program nie odpowiada. */
    fun before(n: Int): String? { load(); if (!valid) return null; return text.substring(maxOf(0, text.length - n)) }

    private fun moved(d: Int) { selected = false; edited = now(); if (pos >= 0) { pos += d; mine.addLast(pos); if (mine.size > 60) mine.removeFirst() } }
    private fun swap(s: CharSequence, left: Int) { load(); val c = minOf(comp, text.length); if (valid) { text.setLength(text.length - c); text.append(s); if (text.length > 1200) { text.delete(0, text.length - 500); all = false } }; moved(s.length - comp); comp = left }
    fun commit(s: CharSequence) { swap(s, 0); ic?.commitText(s, 1) }
    fun compose(s: CharSequence) { swap(s, s.length); ic?.setComposingText(s, 1) }
    fun finish() { comp = 0; ic?.finishComposingText() }
    fun delete(n: Int) { if (n <= 0) return; load(); if (valid) text.setLength(maxOf(0, text.length - n)); moved(-n); ic?.deleteSurroundingText(n, 0); if (valid && text.isEmpty() && !all) valid = false }
    fun batch(f: () -> Unit) { val c = ic; c?.beginBatchEdit(); f(); c?.endBatchEdit() }

    /** Zgłoszenie zmiany kursora: true, gdy przestawił go użytkownik albo program, a nie nasza (choćby spóźniona) zmiana. */
    fun outside(start: Int, end: Int): Boolean {
        if (start == end) {
            val i = mine.indexOf(start); if (i >= 0) { repeat(i + 1) { mine.removeFirst() }; seen = start; return false }; if (start == pos || start == seen && mine.isNotEmpty()) return false // program potrafi zgłosić to samo miejsce dwa razy
            if (pos < 0) { if (now() - edited > 500) pos = start; return false } // po zmianie, której miejsca nie znamy, czekamy na spokojną chwilę
        }
        pos = minOf(start, end); selected = start != end; seen = pos; mine.clear(); valid = false; asked = -5000L; comp = 0; return true
    }
}
