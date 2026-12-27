package com.orderafk.sadetv.ui.touch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.orderafk.sadetv.R
import com.orderafk.sadetv.ui.CardShape
import com.orderafk.sadetv.ui.theme.SadeTvDimens
import kotlin.math.roundToInt

/**
 * How much of a window of [width] x [height] lies below a centered 16:9 picture.
 *
 * @param fit whether the whole picture is shown; the other shapes fill the window.
 */
internal fun pictureBottomGap(width: Int, height: Int, fit: Boolean): Int =
    if (fit) ((height - width * 9f / 16f) / 2f).roundToInt().coerceAtLeast(0) else 0

/** Looks like "Geri", with the border of the bottom buttons to stand out from the picture. */
@Composable
internal fun FullscreenButton(enlarged: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.heightIn(min = SadeTvDimens.MinTouchTarget).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(if (enlarged) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen),
                contentDescription = null,
                Modifier.size(28.dp),
            )
            Text(
                stringResource(if (enlarged) R.string.fullscreen_exit else R.string.fullscreen),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
