package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.browser.LinkPreviewTarget
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.UrlResolver

@Composable
fun LinkPreviewSheet(
    target: LinkPreviewTarget,
    onOpen: () -> Unit,
    onOpenNewTab: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onAddToReadingList: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val host = remember(target.url) { UrlResolver.displayHost(target.url) }
    val isSecure = remember(target.url) { UrlResolver.isSecure(target.url) }
    var copied by remember(target.url) { mutableStateOf(false) }

    DraggableGlassSheetScrim(
        onDismiss = onDismiss,
        modifier = modifier,
    ) { dragModifier ->
        LiquidGlassSurface(
            modifier = dragModifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("link_preview_sheet"),
            shape = RoundedCornerShape(NoiruseRadius.sheetTop),
            tier = GlassTier.SHEET,
            elevation = NoiruseElevation.sheet,
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                SheetGrabHandle(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 12.dp),
                )
                if (!target.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = target.imageUrl,
                        contentDescription = stringResource(R.string.preview_image_label),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(glass.tabCardPlaceholder),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // URL header card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(glass.glassFillInput.copy(alpha = 0.6f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = when {
                            target.isImageOnly -> Icons.Rounded.Image
                            isSecure -> Icons.Rounded.Lock
                            else -> Icons.Rounded.Link
                        },
                        contentDescription = null,
                        tint = if (isSecure) glass.secureTint else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = host.ifBlank {
                                stringResource(
                                    if (target.isImageOnly) R.string.preview_image_label else R.string.preview_link_label,
                                )
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = target.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                PreviewActionRow(
                    icon = Icons.Rounded.OpenInBrowser,
                    label = stringResource(R.string.preview_open),
                    tag = "preview_open_button",
                    onClick = onOpen,
                )
                PreviewActionRow(
                    icon = Icons.Rounded.Add,
                    label = stringResource(R.string.preview_open_new_tab),
                    tag = "preview_open_new_tab_button",
                    onClick = onOpenNewTab,
                )
                PreviewActionRow(
                    icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    label = stringResource(
                        if (copied) R.string.preview_link_copied else R.string.preview_copy_link,
                    ),
                    tag = "preview_copy_button",
                    onClick = {
                        copied = true
                        onCopy()
                    },
                )
                if (onAddToReadingList != null && !target.isImageOnly) {
                    PreviewActionRow(
                        icon = Icons.Rounded.Subscriptions,
                        label = stringResource(R.string.reading_list_add),
                        tag = "preview_reading_list_button",
                        onClick = onAddToReadingList,
                    )
                }
                PreviewActionRow(
                    icon = Icons.Rounded.IosShare,
                    label = stringResource(R.string.nav_share),
                    tag = "preview_share_button",
                    onClick = onShare,
                )
            }
        }
    }
}

@Composable
private fun PreviewActionRow(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
