package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DownloadEntity
import androidx.compose.foundation.layout.Box
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.DownloadHelper
import com.example.util.DownloadLiveProgress
import com.example.util.SegmentedDownloadEngine

@Composable
fun DownloadsSheet(
    downloads: List<DownloadEntity>,
    onRefresh: () -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
    progressBytes: Map<String, Pair<Long, Long>> = emptyMap(),
    liveProgressMap: Map<String, DownloadLiveProgress> = emptyMap(),
    onPause: (String) -> Unit = {},
    onResume: (DownloadEntity) -> Unit = {},
    onCancel: (DownloadEntity) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val context = LocalContext.current
    val matchedGeometry = LocalNoiruseMatchedGeometry.current
    val reduceMotion = com.example.ui.theme.LocalNoiruseReduceMotion.current
    val fromCapsule = matchedGeometry?.openedDownloadsFromCapsule == true && matchedGeometry.downloadCapsuleRect != null
    val capsuleProgress = remember {
        androidx.compose.animation.core.Animatable(if (fromCapsule && !reduceMotion) 0f else 1f)
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (fromCapsule && !reduceMotion) {
            capsuleProgress.animateTo(1f, NoiruseMotion.sheetSpring())
        } else {
            capsuleProgress.snapTo(1f)
        }
        matchedGeometry?.openedDownloadsFromCapsule = false
    }

    val p = capsuleProgress.value
    val density = androidx.compose.ui.platform.LocalDensity.current
    val capsuleRect = matchedGeometry?.downloadCapsuleRect
    val rootHeight = (matchedGeometry?.rootSize?.height ?: 0).toFloat()
    val startOffsetY = if (fromCapsule && capsuleRect != null && rootHeight > 0f) {
        -((rootHeight - capsuleRect.center.y) * 0.55f).coerceAtLeast(with(density) { 120.dp.toPx() })
    } else {
        0f
    }

    DraggableGlassSheetScrim(
        onDismiss = onDismiss,
        modifier = modifier,
    ) { dragModifier ->
        LiquidGlassSurface(
            modifier = dragModifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .navigationBarsPadding()
                .padding(14.dp)
                .graphicsLayer {
                    if (fromCapsule && !reduceMotion && p < 0.999f) {
                        val s = 0.86f + 0.14f * p
                        scaleX = s
                        scaleY = s
                        translationY = (1f - p) * startOffsetY
                        transformOrigin = TransformOrigin(0.5f, 0.08f)
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .testTag("downloads_sheet"),
            shape = RoundedCornerShape(NoiruseRadius.sheetTop),
            tier = GlassTier.SHEET,
            elevation = NoiruseElevation.sheet,
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                SheetGrabHandle(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 8.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NoiruseIconBadge(
                            icon = Icons.Rounded.Download,
                            brush = NoiruseGradients.badgeBlue,
                            size = 34.dp,
                            iconSize = 18.dp,
                        )
                        Text(
                            text = stringResource(R.string.downloads_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onRefresh, modifier = Modifier.testTag("downloads_refresh")) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.nav_reload),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("downloads_close")) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NoiruseGlassPillButton(
                        label = stringResource(R.string.downloads_open_system),
                        onClick = { DownloadHelper.openDownloadsApp(context) },
                        primary = false,
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag("downloads_open_system"),
                    )
                    if (downloads.isNotEmpty()) {
                        NoiruseGlassTextButton(
                            label = stringResource(R.string.action_clear_all),
                            onClick = onClearAll,
                            destructive = true,
                            modifier = Modifier.testTag("downloads_clear_all"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (downloads.isEmpty()) {
                    NoiruseEmptyState(
                        icon = Icons.Rounded.Download,
                        title = stringResource(R.string.downloads_empty_title),
                        subtitle = stringResource(R.string.downloads_empty_body),
                        accentBrush = NoiruseGradients.tealBlue,
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(downloads, key = { it.id }) { item ->
                            val live = liveProgressMap[item.id]
                            val effectiveStatus = live?.status ?: item.status
                            val statusIcon = when (effectiveStatus) {
                                DownloadEntity.STATUS_COMPLETED -> Icons.Rounded.DownloadDone
                                DownloadEntity.STATUS_FAILED,
                                SegmentedDownloadEngine.STATUS_CANCELLED,
                                -> Icons.Rounded.ErrorOutline
                                DownloadEntity.STATUS_PAUSED,
                                SegmentedDownloadEngine.STATUS_WAITING_NETWORK,
                                -> Icons.Rounded.Pause
                                else -> Icons.Rounded.Download
                            }
                            val statusLabel = when (effectiveStatus) {
                                DownloadEntity.STATUS_COMPLETED -> stringResource(R.string.download_status_completed)
                                DownloadEntity.STATUS_FAILED -> stringResource(R.string.download_status_failed)
                                DownloadEntity.STATUS_PAUSED -> stringResource(R.string.download_status_paused)
                                SegmentedDownloadEngine.STATUS_WAITING_NETWORK -> stringResource(R.string.download_status_waiting_network)
                                SegmentedDownloadEngine.STATUS_CANCELLED -> stringResource(R.string.download_status_cancelled)
                                else -> stringResource(R.string.download_status_running)
                            }
                            val livePair = progressBytes[item.id]
                            val downloadedBytes = live?.downloadedBytes ?: livePair?.first ?: item.sizeBytes
                            val totalBytes = live?.totalBytes ?: livePair?.second ?: -1L
                            val isActive = effectiveStatus == DownloadEntity.STATUS_RUNNING ||
                                effectiveStatus == SegmentedDownloadEngine.STATUS_WAITING_NETWORK
                            val isPaused = effectiveStatus == DownloadEntity.STATUS_PAUSED

                            val detailText = when {
                                live != null && (isActive || isPaused) -> {
                                    SegmentedDownloadEngine.formatProgressDetail(live)
                                }
                                livePair != null && totalBytes > 0L -> {
                                    val pct = ((downloadedBytes * 100L) / totalBytes).coerceIn(0L, 100L)
                                    "$pct% · ${DownloadHelper.formatBytes(downloadedBytes)} / ${DownloadHelper.formatBytes(totalBytes)}"
                                }
                                downloadedBytes > 0L -> DownloadHelper.formatBytes(downloadedBytes)
                                else -> ""
                            }
                            // Only show determinate progress when total size is genuinely known — never fake %
                            val fraction: Float? = when {
                                live != null && (isActive || isPaused) -> live.progressFraction
                                totalBytes > 0L && (isActive || isPaused) ->
                                    (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                else -> null
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(placementSpec = NoiruseMotion.placementSpring())
                                    .clip(NoiruseRadius.Tile)
                                    .background(glass.glassFillInput)
                                    .clickable {
                                        if (effectiveStatus == DownloadEntity.STATUS_COMPLETED) {
                                            DownloadHelper.openDownloadedFile(context, item)
                                        }
                                    }
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                    .testTag("download_item_${item.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = statusLabel,
                                        tint = if (effectiveStatus == DownloadEntity.STATUS_FAILED) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = item.fileName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (live != null && live.segmentCount > 1 && (isActive || isPaused)) {
                                                Text(
                                                    text = stringResource(R.string.download_parts_badge, live.segmentCount),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (detailText.isNotBlank()) "$statusLabel · $detailText" else statusLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("download_detail_${item.id}"),
                                        )
                                    }
                                    if (isActive) {
                                        IconButton(
                                            onClick = { onPause(item.id) },
                                            modifier = Modifier.testTag("download_pause_${item.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Pause,
                                                contentDescription = stringResource(R.string.download_pause),
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onCancel(item) },
                                            modifier = Modifier.testTag("download_cancel_${item.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Cancel,
                                                contentDescription = stringResource(R.string.download_cancel),
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    } else if (isPaused) {
                                        IconButton(
                                            onClick = { onResume(item) },
                                            modifier = Modifier.testTag("download_resume_${item.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = stringResource(R.string.download_resume),
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onCancel(item) },
                                            modifier = Modifier.testTag("download_cancel_${item.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Cancel,
                                                contentDescription = stringResource(R.string.download_cancel),
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDelete(item.id) },
                                        modifier = Modifier.testTag("download_delete_${item.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (isActive || isPaused) {
                                    if (fraction != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(end = 8.dp, top = 6.dp)
                                                .height(5.dp)
                                                .clip(NoiruseRadius.Pill)
                                                .background(glass.progressTrack)
                                                .testTag("download_progress_determinate_${item.id}"),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                                                    .height(5.dp)
                                                    .clip(NoiruseRadius.Pill)
                                                    .background(
                                                        if (glass.isDark) NoiruseGradients.progressBarDark else NoiruseGradients.progressBar,
                                                    ),
                                            )
                                        }
                                    } else {
                                        NoiruseGlassProgressBar(
                                            progress = null,
                                            height = 5.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(end = 8.dp, top = 6.dp)
                                                .testTag("download_progress_indeterminate_${item.id}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
