package io.github.jkusa87art.keyboard

import android.graphics.Color

/** Kolory klawiatury: jasne i ciemne, te same co w oknie programu. */
class Look(val dark: Boolean) {
    private fun c(l: String, d: String) = Color.parseColor(if (dark) d else l)
    val bg = c("#D9E0EC", "#0F1420"); val key = c("#FFFFFF", "#28324A"); val fn = c("#C0CADB", "#1A2235"); val down = c("#A9C8EE", "#3A4B70")
    val ink = c("#18202F", "#EEF2FA"); val soft = c("#4F5D73", "#9AA6C0"); val acc = c("#1556A5", "#3B9EFF"); val onAcc = c("#FFFFFF", "#04101F")
    val line = c("#B4C0D3", "#2A3550"); val warn = c("#B3263B", "#FF7384"); val warnBg = c("#FBE3E6", "#3A1A22"); val panel = c("#FFFFFF", "#171E2E")
}
