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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens

@Composable
fun ClearDataSheet(
    onClearSelected: (
        history: Boolean,
        cookiesAndSiteData: Boolean,
        cacheAndFormData: Boolean,
        offlinePages: Boolean,
        privacyStats: Boolean,
        sitePermissions: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    var clearHistory by remember { mutableStateOf(true) }
    var clearCookies by remember { mutableStateOf(false) }
    var clearCache by remember { mutableStateOf(true) }
    var clearOffline by remember { mutableStateOf(false) }
    var clearStats by remember { mutableStateOf(false) }
    var clearPerms by remember { mutableStateOf(false) }

    val hasSelection = clearHistory || clearCookies || clearCache || clearOffline || clearStats || clearPerms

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
                .heightIn(max = 640.dp)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("clear_data_sheet"),
            shape = RoundedCornerShape(NoiruseRadius.sheetTop),
            tier = GlassTier.SHEET,
            elevation = NoiruseElevation.sheet,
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NoiruseIconBadge(
                            icon = Icons.Rounded.DeleteSweep,
                            brush = NoiruseGradients.badgePink,
                            size = 38.dp,
                            iconSize = 20.dp,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.clear_data_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.clear_data_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("clear_data_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                ClearDataOptionRow(
                    title = stringResource(R.string.clear_data_history),
                    subtitle = stringResource(R.string.clear_data_history_sub),
                    checked = clearHistory,
                    tag = "clear_option_history",
                    onToggle = { clearHistory = !clearHistory },
                )
                ClearDataOptionRow(
                    title = stringResource(R.string.clear_data_cookies),
                    subtitle = stringResource(R.string.clear_data_cookies_sub),
                    checked = clearCookies,
                    tag = "clear_option_cookies",
                    onToggle = { clearCookies = !clearCookies },
                )
                ClearDataOptionRow(
                    title = stringResource(R.string.clear_data_cache),
                    subtitle = stringResource(R.string.clear_data_cache_sub),
                    checked = clearCache,
                    tag = "clear_option_cache",
                    onToggle = { clearCache = !clearCache },
                )
                ClearDataOptionRow(
                    title = stringResource(R.string.clear_data_offline),
                    subtitle = stringResource(R.string.clear_data_offline_sub),
                    checked = clearOffline,
                    tag = "clear_option_offline",
                    onToggle = { clearOffline = !clearOffline },
                )
                ClearDataOptionRow(
                    title = stringResource(R.string.clear_data_privacy_stats),
                    subtitle = stringResource(R.string.clear_data_privacy_stats_sub),
                    checked = clearStats,
                    tag = "clear_option_stats",
                    onToggle = { clearStats = !clearStats },
                )
                ClearDataOptionRow(
                    title = stringResource(R.string.clear_data_site_perms),
                    subtitle = stringResource(R.string.clear_data_site_perms_sub),
                    checked = clearPerms,
                    tag = "clear_option_perms",
                    onToggle = { clearPerms = !clearPerms },
                )

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        onClearSelected(
                            clearHistory,
                            clearCookies,
                            clearCache,
                            clearOffline,
                            clearStats,
                            clearPerms,
                        )
                    },
                    enabled = hasSelection,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glass.dangerTint,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("clear_data_confirm_button"),
                ) {
                    Text(text = stringResource(R.string.clear_data_confirm))
                }
            }
        }
    }
}

@Composable
private fun ClearDataOptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
