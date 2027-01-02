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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PrivacyRepository
import com.example.data.SitePermissionEntity
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens

@Composable
fun SitePermissionsSheet(
    currentHost: String,
    rules: List<SitePermissionEntity>,
    onUpdateRule: (
        host: String,
        camera: Int?,
        microphone: Int?,
        location: Int?,
        popupsAllowed: Boolean?,
        contentBlockerAllowed: Boolean?,
    ) -> Unit,
    onRemoveRule: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val normalizedCurrent = PrivacyRepository.normalizeHost(currentHost)
    val currentRule = rules.firstOrNull { it.host == normalizedCurrent }
        ?: SitePermissionEntity(host = normalizedCurrent)
    val scrollState = rememberScrollState()

    DraggableGlassSheetScrim(
        onDismiss = onDismiss,
        modifier = modifier,
    ) { dragModifier ->
        LiquidGlassSurface(
            modifier = dragModifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("site_permissions_sheet"),
            shape = RoundedCornerShape(NoiruseRadius.sheetTop),
            tier = GlassTier.SHEET,
            elevation = NoiruseElevation.sheet,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .verticalScroll(scrollState),
            ) {
                SheetGrabHandle(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 10.dp),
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
                            icon = Icons.Rounded.Tune,
                            brush = NoiruseGradients.badgeTeal,
                            size = 34.dp,
                            iconSize = 18.dp,
                        )
                        Text(
                            text = stringResource(R.string.site_permissions_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("site_permissions_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (normalizedCurrent.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.site_permissions_current_site),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(glass.glassFillInput)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = normalizedCurrent,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        PermissionTriStateRow(
                            label = stringResource(R.string.site_perm_camera),
                            value = currentRule.camera,
                            tagPrefix = "perm_camera",
                            onSelect = { next ->
                                onUpdateRule(normalizedCurrent, next, null, null, null, null)
                            },
                        )
                        PermissionTriStateRow(
                            label = stringResource(R.string.site_perm_microphone),
                            value = currentRule.microphone,
                            tagPrefix = "perm_mic",
                            onSelect = { next ->
                                onUpdateRule(normalizedCurrent, null, next, null, null, null)
                            },
                        )
                        PermissionTriStateRow(
                            label = stringResource(R.string.site_perm_location),
                            value = currentRule.location,
                            tagPrefix = "perm_location",
                            onSelect = { next ->
                                onUpdateRule(normalizedCurrent, null, null, next, null, null)
                            },
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.site_perm_popups),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            NoiruseGlassSwitch(
                                checked = currentRule.popupsAllowed,
                                onCheckedChange = { allowed ->
                                    onUpdateRule(normalizedCurrent, null, null, null, allowed, null)
                                },
                                modifier = Modifier.testTag("perm_popups_switch"),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.site_perm_allow_content),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            NoiruseGlassSwitch(
                                checked = currentRule.contentBlockerAllowed,
                                onCheckedChange = { allowed ->
                                    onUpdateRule(normalizedCurrent, null, null, null, null, allowed)
                                },
                                modifier = Modifier.testTag("perm_allow_content_switch"),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.site_permissions_saved_sites),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))

                if (rules.isEmpty()) {
                    Text(
                        text = stringResource(R.string.site_permissions_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    rules.forEach { rule ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(glass.glassFillInput)
                                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.host,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatRuleSummary(rule),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onRemoveRule(rule.host) },
                                modifier = Modifier.testTag("remove_site_rule_${rule.host}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = glass.dangerTint,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionTriStateRow(
    label: String,
    value: Int,
    tagPrefix: String,
    onSelect: (Int) -> Unit,
) {
    val glass = NoiruseThemeTokens.glass
    val options = listOf(
        SitePermissionEntity.PERMISSION_ASK to stringResource(R.string.site_perm_state_ask),
        SitePermissionEntity.PERMISSION_ALLOW to stringResource(R.string.site_perm_state_allow),
        SitePermissionEntity.PERMISSION_BLOCK to stringResource(R.string.site_perm_state_block),
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (code, text) ->
                val selected = value == code
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(NoiruseRadius.Pill)
                        .then(
                            if (selected) {
                                Modifier.background(NoiruseGradients.badgeBlue)
                            } else {
                                Modifier.background(glass.glassFillInput)
                            },
                        )
                        .clickable { onSelect(code) }
                        .testTag("${tagPrefix}_$code"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun formatRuleSummary(rule: SitePermissionEntity): String {
    val parts = mutableListOf<String>()
    fun stateLabel(code: Int): String = when (code) {
        SitePermissionEntity.PERMISSION_ALLOW -> "Allow"
        SitePermissionEntity.PERMISSION_BLOCK -> "Block"
        else -> "Ask"
    }
    if (rule.camera != SitePermissionEntity.PERMISSION_ASK) parts.add("Camera: ${stateLabel(rule.camera)}")
    if (rule.microphone != SitePermissionEntity.PERMISSION_ASK) parts.add("Mic: ${stateLabel(rule.microphone)}")
    if (rule.location != SitePermissionEntity.PERMISSION_ASK) parts.add("Location: ${stateLabel(rule.location)}")
    if (rule.popupsAllowed) parts.add("Pop-ups: Allow")
    if (rule.contentBlockerAllowed) parts.add("Trackers: Allow")
    return parts.joinToString(" · ").ifBlank { "Default" }
}
