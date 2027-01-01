package com.orderafk.sadetv.ui.touch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orderafk.sadetv.R
import com.orderafk.sadetv.data.settings.AspectMode
import com.orderafk.sadetv.data.settings.VideoQuality
import com.orderafk.sadetv.ui.CardShape
import com.orderafk.sadetv.ui.label
import com.orderafk.sadetv.ui.theme.SadeTvDimens

/**
 * Picture shape, quality and audio boost, for the side panel. A choice leaves the panel open,
 * so that the mark and the picture beside it show the result.
 */
@Composable
internal fun PicturePanel(
    aspectMode: AspectMode,
    quality: VideoQuality,
    options: List<VideoQuality>,
    onAspectMode: (AspectMode) -> Unit,
    onQuality: (VideoQuality) -> Unit,
    audioBoostEnabled: Boolean = false,
    onAudioBoostEnabled: (Boolean) -> Unit = {},
    showClockOverlay: Boolean = false,
    onShowClockOverlay: (Boolean) -> Unit = {},
) {
    // Taller than a phone held sideways.
    Column(Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle(stringResource(R.string.picture_shape))
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (mode in AspectMode.entries) {
                ShapeChip(
                    label = stringResource(mode.label),
                    selected = mode == aspectMode,
                    onClick = { onAspectMode(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        SectionTitle(stringResource(R.string.quality))
        Column(Modifier.selectableGroup()) {
            for (option in options) {
                PanelRow(selected = option == quality, onClick = { onQuality(option) }) {
                    Text(stringResource(option.label), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        SectionTitle(stringResource(R.string.audio_boost_title))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SadeTvDimens.MinTouchTarget)
                .toggleable(
                    value = audioBoostEnabled,
                    role = Role.Switch,
                    onValueChange = onAudioBoostEnabled,
                )
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.audio_boost_hint),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Switch(checked = audioBoostEnabled, onCheckedChange = null)
        }
        SectionTitle(stringResource(R.string.clock_overlay_title))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SadeTvDimens.MinTouchTarget)
                .toggleable(
                    value = showClockOverlay,
                    role = Role.Switch,
                    onValueChange = onShowClockOverlay,
                )
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.clock_overlay_hint),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Switch(checked = showClockOverlay, onCheckedChange = null)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
    )
}

/** Three of these share a line. */
@Composable
private fun ShapeChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = CardShape,
        color = if (selected) colors.primaryContainer else colors.surfaceVariant,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = if (selected) BorderStroke(3.dp, colors.primary) else null,
    ) {
        Box(
            modifier = Modifier.heightIn(min = SadeTvDimens.MinTouchTarget).padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
