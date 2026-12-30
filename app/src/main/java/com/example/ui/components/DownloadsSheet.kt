package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DownloadEntity
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.DownloadHelper

@Composable
fun DownloadsSheet(
    downloads: List<DownloadEntity>,
    onRefresh: () -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
    progressBytes: Map<String, Pair<Long, Long>> = emptyMap(),
    onPause: (String) -> Unit = {},
    onResume: (DownloadEntity) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val context = LocalContext.current

    Box(
        modifier = modifier
            .background(glass.glassScrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .navigationBarsPadding()
                .padding(14.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("downloads_sheet"),
            shape = RoundedCornerShape(30.dp),
            strong = true,
            elevation = 20.dp,
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.downloads_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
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
                    TextButton(
                        onClick = { DownloadHelper.openDownloadsApp(context) },
                        modifier = Modifier.testTag("downloads_open_system"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.downloads_open_system))
                    }
                    if (downloads.isNotEmpty()) {
                        TextButton(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("downloads_clear_all"),
                        ) {
                            Text(
                                text = stringResource(R.string.action_clear_all),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (downloads.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.downloads_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.downloads_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(downloads, key = { it.id }) { item ->
                            val statusIcon = when (item.status) {
                                DownloadEntity.STATUS_COMPLETED -> Icons.Rounded.DownloadDone
                                DownloadEntity.STATUS_FAILED -> Icons.Rounded.ErrorOutline
                                DownloadEntity.STATUS_PAUSED -> Icons.Rounded.Pause
                                else -> Icons.Rounded.Download
                            }
                            val statusLabel = when (item.status) {
                                DownloadEntity.STATUS_COMPLETED -> stringResource(R.string.download_status_completed)
                                DownloadEntity.STATUS_FAILED -> stringResource(R.string.download_status_failed)
                                DownloadEntity.STATUS_PAUSED -> stringResource(R.string.download_status_paused)
                                else -> stringResource(R.string.download_status_running)
                            }
                            val livePair = progressBytes[item.id]
                            val downloadedBytes = livePair?.first ?: item.sizeBytes
                            val totalBytes = livePair?.second ?: item.sizeBytes
                            val sizeLabel = when {
                                livePair != null && totalBytes > 0L ->
                                    " · ${DownloadHelper.formatBytes(downloadedBytes)} / ${DownloadHelper.formatBytes(totalBytes)}"
                                downloadedBytes > 0L ->
                                    " · ${DownloadHelper.formatBytes(downloadedBytes)}"
                                else -> ""
                            }
                            val fraction = if (totalBytes > 0L && (item.status == DownloadEntity.STATUS_RUNNING || item.status == DownloadEntity.STATUS_PAUSED)) {
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                null
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(glass.glassFillInput)
                                    .clickable {
                                        if (item.status == DownloadEntity.STATUS_COMPLETED) {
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
                                        tint = if (item.status == DownloadEntity.STATUS_FAILED) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = statusLabel + sizeLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (item.status == DownloadEntity.STATUS_RUNNING) {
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
                                    } else if (item.status == DownloadEntity.STATUS_PAUSED) {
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
                                if (fraction != null) {
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(end = 8.dp, top = 6.dp)
                                            .clip(RoundedCornerShape(4.dp)),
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
