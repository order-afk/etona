package com.orderafk.sadetv.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.orderafk.sadetv.R
import com.orderafk.sadetv.ui.CardShape
import com.orderafk.sadetv.ui.ChannelUi
import com.orderafk.sadetv.ui.ProgramUi
import com.orderafk.sadetv.ui.ScheduleUi
import com.orderafk.sadetv.ui.isTurkish

internal val SchedulePanelWidth = 340.dp
internal const val SCHEDULE_PANEL_TAG = "schedule_panel"

/**
 * The next programs of [channel], beside the channel list. Nothing in it takes
 * the focus, which stays in the list; a finger closes it with a tap.
 *
 * @param schedule may still be that of the channel before; then no programs are shown.
 */
@Composable
internal fun SchedulePanel(channel: ChannelUi, schedule: ScheduleUi?, now: Long, onClose: () -> Unit) = TvPanelContent {
    Column(
        modifier = Modifier
            .testTag(SCHEDULE_PANEL_TAG)
            .fillMaxHeight()
            .width(SchedulePanelWidth)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = PANEL_ALPHA))
            .onTap { onClose() }
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        TvLine(
            text = channel.name,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 12.dp).semantics { heading() },
        )
        TvLine(
            text = stringResource(R.string.schedule),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 12.dp)
                .clipToBounds()
                // Programs that do not fit are cut off, not squeezed.
                .wrapContentHeight(Alignment.Top, unbounded = true),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (schedule?.channelId == channel.id) {
                // Feeds overlap at times. The channel list names the first one as well.
                val onAir = schedule.programs.firstOrNull { it.start <= now && now < it.stop }
                for (program in schedule.programs) ProgramRow(program, onAir = program === onAir, now)
                if (schedule.programs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.schedule_empty),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        TvLine(
            text = stringResource(R.string.tv_schedule_close),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

/** The one on air is filled and shows how much of it is over. */
@Composable
private fun ProgramRow(program: ProgramUi, onAir: Boolean, now: Long) {
    val colors = MaterialTheme.colorScheme
    CompositionLocalProvider(
        LocalContentColor provides if (onAir) colors.onPrimaryContainer else colors.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onAir) Modifier.clip(CardShape).background(colors.primaryContainer) else Modifier)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = programTime(program.start, turkish = isTurkish()),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                softWrap = false,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = program.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onAir) ProgramProgress(program.start, program.stop, now, Modifier.fillMaxWidth())
            }
        }
    }
}
