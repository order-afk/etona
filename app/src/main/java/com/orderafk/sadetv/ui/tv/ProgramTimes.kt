package com.orderafk.sadetv.ui.tv

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

internal const val PROGRAM_PROGRESS_TAG = "program_progress"

private const val MINUTE_MILLIS = 60_000L
private val TurkishTime = DateTimeFormatter.ofPattern("HH.mm", Locale.ROOT)
private val EnglishTime = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val ElapsedHeight = 8.dp
private val TrackHeight = 3.dp

/** As in TV listings: 24 hours, with a dot in Turkish and a colon in English. */
internal fun programTime(millis: Long, zone: ZoneId = ZoneId.systemDefault(), turkish: Boolean = true): String =
    (if (turkish) TurkishTime else EnglishTime).format(Instant.ofEpochMilli(millis).atZone(zone))

/** The part that is over, from 0 to 1 even if the clock is wrong or the feed has the end before the start. */
internal fun programFraction(start: Long, stop: Long, now: Long): Float =
    if (stop <= start) 0f else ((now - start).toFloat() / (stop - start)).coerceIn(0f, 1f)

/** The time now, then again at every full minute while composed. */
@Composable
internal fun rememberMinuteClock(clock: () -> Long): State<Long> = produceState(clock(), clock) {
    while (true) {
        delay(MINUTE_MILLIS - Math.floorMod(clock(), MINUTE_MILLIS))
        value = clock()
    }
}

/**
 * How much of a program is over. The colors of plain text and borders, also on a
 * filled row, whose own text color is close to that of the focus border. The two
 * are close to each other, so the elapsed part is also thicker than the rest.
 */
@Composable
internal fun ProgramProgress(start: Long, stop: Long, now: Long, modifier: Modifier = Modifier) {
    val fraction = programFraction(start, stop, now)
    val elapsed = MaterialTheme.colorScheme.onSurface
    val track = MaterialTheme.colorScheme.borderVariant
    Canvas(modifier.testTag(PROGRAM_PROGRESS_TAG).progressSemantics(fraction).height(ElapsedHeight)) {
        val trackHeight = TrackHeight.toPx()
        drawRoundRect(
            color = track,
            topLeft = Offset(0f, (size.height - trackHeight) / 2),
            size = Size(size.width, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2),
        )
        drawRoundRect(
            color = elapsed,
            size = Size(size.width * fraction, size.height),
            cornerRadius = CornerRadius(size.height / 2),
        )
    }
}
