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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.GTranslate
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.UrlResolver

@Composable
fun PageActionsSheet(
    url: String,
    title: String,
    isBookmarked: Boolean,
    isFavorite: Boolean,
    isInReadingList: Boolean,
    isSavedOffline: Boolean,
    isPrivateMode: Boolean = false,
    isDesktopSite: Boolean = false,
    textZoomPercent: Int = 100,
    onToggleBookmark: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleReadingList: () -> Unit,
    onSaveOffline: () -> Unit,
    onShare: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenPrivacyReport: () -> Unit = {},
    onOpenSitePermissions: () -> Unit = {},
    onOpenClearData: () -> Unit = {},
    onTogglePrivateMode: () -> Unit = {},
    onOpenReader: () -> Unit = {},
    onListenToPage: () -> Unit = {},
    onOpenTranslate: () -> Unit = {},
    onOpenFindInPage: () -> Unit = {},
    onAdjustTextZoom: (Int) -> Unit = {},
    onResetTextZoom: () -> Unit = {},
    onToggleDesktopSite: () -> Unit = {},
    onAddToHomeScreen: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenAutofill: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val isOfflineFile = UrlResolver.isOfflineFile(url)
    val host = UrlResolver.displayHost(url)

    Box(
        modifier = modifier
            .background(glass.glassScrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("page_actions_sheet"),
            shape = RoundedCornerShape(30.dp),
            strong = true,
            elevation = 20.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title.ifBlank { host.ifBlank { stringResource(R.string.page_actions_title) } },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (host.isNotBlank()) {
                            Text(
                                text = host,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("page_actions_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!isOfflineFile) {
                    // Text Size stepper bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.glassFillInput)
                            .padding(horizontal = 14.dp)
                            .testTag("page_action_text_size"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.text_size_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "A-",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onStepTextZoom(-10) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("page_action_zoom_down"),
                            )
                            Text(
                                text = "$textZoomPercent%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onResetTextZoom() }
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                                    .testTag("page_action_zoom_reset"),
                            )
                            Text(
                                text = "A+",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onStepTextZoom(10) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("page_action_zoom_up"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    PageActionItem(
                        icon = Icons.Rounded.ChromeReaderMode,
                        label = stringResource(R.string.reader_open_action),
                        active = false,
                        tag = "page_action_reader",
                        onClick = onOpenReader,
                    )
                    PageActionItem(
                        icon = Icons.Rounded.VolumeUp,
                        label = stringResource(R.string.listen_action),
                        active = false,
                        tag = "page_action_listen",
                        onClick = onListenToPage,
                    )
                    PageActionItem(
                        icon = Icons.Rounded.Translate,
                        label = stringResource(R.string.translate_action),
                        active = false,
                        tag = "page_action_translate",
                        onClick = onOpenTranslate,
                    )
                    PageActionItem(
                        icon = Icons.Rounded.FindInPage,
                        label = stringResource(R.string.find_action),
                        active = false,
                        tag = "page_action_find",
                        onClick = onOpenFindInPage,
                    )
                    PageActionItem(
                        icon = if (isDesktopSite) Icons.Rounded.PhoneAndroid else Icons.Rounded.DesktopWindows,
                        label = stringResource(
                            if (isDesktopSite) R.string.mobile_site_request else R.string.desktop_site_request,
                        ),
                        active = isDesktopSite,
                        tag = "page_action_desktop",
                        onClick = onToggleDesktopSite,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    PageActionItem(
                        icon = if (isBookmarked) Icons.Rounded.BookmarkRemove else Icons.Rounded.BookmarkAdd,
                        label = stringResource(if (isBookmarked) R.string.bookmark_remove else R.string.bookmark_add),
                        active = isBookmarked,
                        tag = "page_action_bookmark",
                        onClick = {
                            onToggleBookmark()
                            onDismiss()
                        },
                    )
                    PageActionItem(
                        icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        label = stringResource(
                            if (isFavorite) R.string.bookmark_remove_favorite else R.string.bookmark_add_favorite,
                        ),
                        active = isFavorite,
                        tag = "page_action_favorite",
                        onClick = {
                            onToggleFavorite()
                            onDismiss()
                        },
                    )
                    PageActionItem(
                        icon = Icons.Rounded.Subscriptions,
                        label = stringResource(
                            if (isInReadingList) R.string.reading_list_remove else R.string.reading_list_add,
                        ),
                        active = isInReadingList,
                        tag = "page_action_reading_list",
                        onClick = {
                            onToggleReadingList()
                            onDismiss()
                        },
                    )
                    PageActionItem(
                        icon = if (isSavedOffline) Icons.Rounded.DownloadDone else Icons.Rounded.DownloadForOffline,
                        label = stringResource(
                            if (isSavedOffline) R.string.offline_saved_badge else R.string.offline_save_action,
                        ),
                        active = isSavedOffline,
                        tag = "page_action_save_offline",
                        onClick = onSaveOffline,
                    )
                    PageActionItem(
                        icon = Icons.Rounded.WebAsset,
                        label = stringResource(R.string.add_home_screen_action),
                        active = false,
                        tag = "page_action_add_shortcut",
                        onClick = onAddToHomeScreen,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (!isOfflineFile) {
                    // Text size stepper row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(glass.glassFillInput)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.text_size_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onAdjustTextZoom(-1) },
                                modifier = Modifier.testTag("page_action_zoom_smaller"),
                            ) {
                                Text("A-", style = MaterialTheme.typography.titleSmall)
                            }
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onResetTextZoom)
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "$textZoomPercent%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = { onAdjustTextZoom(1) },
                                modifier = Modifier.testTag("page_action_zoom_larger"),
                            ) {
                                Text("A+", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    PageActionItem(
                        icon = Icons.Rounded.Article,
                        label = stringResource(R.string.reader_open),
                        active = false,
                        tag = "page_action_reader",
                        onClick = onOpenReader,
                    )
                    PageActionItem(
                        icon = Icons.Rounded.RecordVoiceOver,
                        label = stringResource(R.string.listen_action),
                        active = false,
                        tag = "page_action_listen",
                        onClick = onListenToPage,
                    )
                    PageActionItem(
                        icon = Icons.Rounded.GTranslate,
                        label = stringResource(R.string.translate_action),
                        active = false,
                        tag = "page_action_translate",
                        onClick = onOpenTranslate,
                    )
                    PageActionItem(
                        icon = Icons.Rounded.FindInPage,
                        label = stringResource(R.string.find_in_page_action),
                        active = false,
                        tag = "page_action_find",
                        onClick = onOpenFindInPage,
                    )
                    PageActionItem(
                        icon = if (isDesktopSite) Icons.Rounded.PhoneAndroid else Icons.Rounded.DesktopWindows,
                        label = stringResource(
                            if (isDesktopSite) R.string.desktop_site_off else R.string.desktop_site_on,
                        ),
                        active = isDesktopSite,
                        tag = "page_action_desktop_site",
                        onClick = onToggleDesktopSite,
                    )
                    PageActionItem(
                        icon = Icons.Rounded.AddToHomeScreen,
                        label = stringResource(R.string.add_home_screen_action),
                        active = false,
                        tag = "page_action_add_home",
                        onClick = onAddToHomeScreen,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                PageActionItem(
                    icon = Icons.Rounded.IosShare,
                    label = stringResource(R.string.nav_share),
                    active = false,
                    tag = "page_action_share",
                    onClick = {
                        onDismiss()
                        onShare()
                    },
                )
                PageActionItem(
                    icon = Icons.Rounded.MenuBook,
                    label = stringResource(R.string.library_title),
                    active = false,
                    tag = "page_action_open_library",
                    onClick = onOpenLibrary,
                )
                PageActionItem(
                    icon = Icons.Rounded.Download,
                    label = stringResource(R.string.downloads_title),
                    active = false,
                    tag = "page_action_downloads",
                    onClick = onOpenDownloads,
                )
                PageActionItem(
                    icon = Icons.Rounded.Key,
                    label = stringResource(R.string.autofill_title),
                    active = false,
                    tag = "page_action_autofill",
                    onClick = onOpenAutofill,
                )
                Spacer(modifier = Modifier.height(6.dp))
                PageActionItem(
                    icon = Icons.Rounded.Shield,
                    label = stringResource(R.string.privacy_report_title),
                    active = false,
                    tag = "page_action_privacy_report",
                    onClick = onOpenPrivacyReport,
                )
                if (!isOfflineFile) {
                    PageActionItem(
                        icon = Icons.Rounded.Tune,
                        label = stringResource(R.string.site_permissions_title),
                        active = false,
                        tag = "page_action_site_permissions",
                        onClick = onOpenSitePermissions,
                    )
                }
                PageActionItem(
                    icon = Icons.Rounded.Lock,
                    label = stringResource(
                        if (isPrivateMode) R.string.private_mode_toggle_off else R.string.private_mode_toggle_on,
                    ),
                    active = isPrivateMode,
                    tag = "page_action_toggle_private",
                    onClick = onTogglePrivateMode,
                )
                PageActionItem(
                    icon = Icons.Rounded.DeleteSweep,
                    label = stringResource(R.string.clear_data_title),
                    active = false,
                    tag = "page_action_clear_data",
                    onClick = onOpenClearData,
                )
                PageActionItem(
                    icon = Icons.Rounded.Settings,
                    label = stringResource(R.string.settings_title),
                    active = false,
                    tag = "page_action_settings",
                    onClick = onOpenSettings,
                )
            }
        }
    }
}

@Composable
private fun PageActionItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) glass.accentSoft else glass.glassFillInput.copy(alpha = 0f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
