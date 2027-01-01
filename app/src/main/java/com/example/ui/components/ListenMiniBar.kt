package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseRadius
import com.example.util.SpeechState
import java.util.Locale

private val SPEECH_RATES = listOf(0.8f, 1.0f, 1.25f, 1.5f, 1.8f)

@Composable
fun ListenMiniBar(
    speechState: SpeechState,
    onTogglePlayPause: () -> Unit,
    onSelectRate: (Float) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassSurface(
        shape = NoiruseRadius.Card,
        tier = GlassTier.MENU,
        contourGlow = speechState.isPlaying,
        elevation = NoiruseElevation.capsule,
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .testTag("listen_mini_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NoiruseIconBadge(
                icon = Icons.Rounded.VolumeUp,
                brush = NoiruseGradients.badgeViolet,
                size = 32.dp,
                iconSize = 18.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = speechState.title.ifBlank { stringResource(R.string.listen_playing) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = speechState.error
                    ?: if (speechState.totalChunks > 1) {
                        stringResource(R.string.listen_progress, speechState.chunkIndex + 1, speechState.totalChunks)
                    } else {
                        stringResource(if (speechState.isPlaying) R.string.listen_playing else R.string.listen_paused)
                    }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (speechState.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = String.format(Locale.US, "%.2gx", speechState.speechRate),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        val idx = SPEECH_RATES.indexOfFirst { kotlin.math.abs(it - speechState.speechRate) < 0.08f }
                        val next = SPEECH_RATES[(idx + 1) % SPEECH_RATES.size]
                        onSelectRate(next)
                    }
                    .padding(horizontal = 10.dp, vertical = 12.dp)
                    .testTag("listen_rate_button"),
            )
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.testTag("listen_play_pause_button"),
            ) {
                Icon(
                    imageVector = if (speechState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (speechState.isPlaying) R.string.listen_pause else R.string.listen_play),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = onStop,
                modifier = Modifier.testTag("listen_stop_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.listen_stop),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
