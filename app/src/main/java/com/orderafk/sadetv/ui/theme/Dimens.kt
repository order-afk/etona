package com.orderafk.sadetv.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Whether "Büyük Görünüm" / "Large View" is active in the current theme scope. */
val LocalLargeUi = compositionLocalOf { false }

/** Shared size tokens tuned for elderly users and 10-foot viewing. */
object SadeTvDimens {
    /** Minimum touch target for cards and buttons on phones/tablets. */
    val MinTouchTarget = 56.dp
    val LargeMinTouchTarget = 64.dp

    fun minTouchTarget(largeUi: Boolean): Dp = if (largeUi) LargeMinTouchTarget else MinTouchTarget

    /** TV focus indicator. */
    val TvFocusBorder = 3.dp
    const val TV_FOCUS_SCALE = 1.04f

    /** Card corner radius; flat cards, no heavy elevation (2 GB RAM rule). */
    val CardCorner = 12.dp
    val CardElevation = 0.dp

    /** Text sizes called out in SPEC §4. */
    val TouchCardTitle = 18.sp
    val TvDrawerTitle = 20.sp

    /** Overlay auto-hide delay for player controls and TV info bar. */
    const val OVERLAY_AUTO_HIDE_MS = 4_000L
}
