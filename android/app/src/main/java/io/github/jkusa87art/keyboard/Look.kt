package io.github.jkusa87art.keyboard

import android.graphics.Color

/** Kolory klawiatury: jasne i ciemne (szare klawisze na prawie czarnym tle). */
class Look(val dark: Boolean) {
    private fun c(l: String, d: String) = Color.parseColor(if (dark) d else l)
    val bg = c("#E1E6EE", "#0B101B"); val key = c("#FFFFFF", "#1F283A"); val fn = c("#CBD3E0", "#141B2A"); val down = c("#FFD9B8", "#4A3426")
    val ink = c("#101828", "#F3F6FB"); val soft = c("#4B5870", "#B3BFD3"); val acc = c("#F97316", "#F97316"); val onAcc = c("#101828", "#101828"); val accText = c("#9A3412", "#FDBA74")
    val line = c("#C3CBD9", "#263147"); val warn = c("#B3263B", "#FF7384"); val warnBg = c("#FBE3E6", "#3A1A22"); val panel = c("#FFFFFF", "#141B2A")
}
