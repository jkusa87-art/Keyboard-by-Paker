package io.github.jkusa87art.keyboard

import android.graphics.Color

/** Kolory klawiatury: jasne i ciemne (szare klawisze na prawie czarnym tle). */
class Look(val dark: Boolean) {
    private fun c(l: String, d: String) = Color.parseColor(if (dark) d else l)
    val bg = c("#D9E0EC", "#141414"); val key = c("#FFFFFF", "#232323"); val fn = c("#C0CADB", "#232323"); val down = c("#A9C8EE", "#4A4A4A")
    val ink = c("#18202F", "#F5F5F5"); val soft = c("#4F5D73", "#A3A3A3"); val acc = c("#1556A5", "#3B9EFF"); val onAcc = c("#FFFFFF", "#04101F")
    val line = c("#B4C0D3", "#3A3A3A"); val warn = c("#B3263B", "#FF7384"); val warnBg = c("#FBE3E6", "#3A1A22"); val panel = c("#FFFFFF", "#222222")
}
