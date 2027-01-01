package com.orderafk.sadetv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.orderafk.sadetv.ui.tv.programTime
import com.orderafk.sadetv.ui.tv.rememberMinuteClock

internal const val CLOCK_BADGE_TAG = "clock_badge"

/**
 * Corner clock pill for both UIs, reusing the existing minute ticker and
 * formatter from [ProgramTimes]. Never adds a per-second timer.
 */
@Composable
internal fun CornerClockBadge(
    style: TextStyle,
    clock: () -> Long,
    modifier: Modifier = Modifier,
) {
    val now by rememberMinuteClock(clock)
    BasicText(
        text = programTime(now, turkish = isTurkish()),
        style = style.copy(color = Color.White),
        modifier = modifier
            .testTag(CLOCK_BADGE_TAG)
            .clip(CardShape)
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
