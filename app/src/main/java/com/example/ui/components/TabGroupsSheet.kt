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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TabEntity
import com.example.data.TabGroupEntity
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens

@Composable
fun TabGroupsSheet(
    groups: List<TabGroupEntity>,
    activeGroupId: String,
    allTabs: List<TabEntity>,
    onSelectGroup: (String) -> Unit,
    onCreateGroup: (String) -> Unit,
    onRenameGroup: (String, String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDismiss: () -> Unit,
    isMultiProfileSupported: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    var isCreating by remember { mutableStateOf(false) }
    var renamingGroup by remember { mutableStateOf<TabGroupEntity?>(null) }
    var nameInput by remember { mutableStateOf("") }

    Box(
        modifier = modifier
            .background(glass.glassScrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("tab_groups_sheet"),
            shape = RoundedCornerShape(NoiruseRadius.sheetTop),
            tier = GlassTier.SHEET,
            elevation = NoiruseElevation.sheet,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.tab_groups_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("groups_sheet_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isMultiProfileSupported) {
                                glass.accentSoft
                            } else {
                                glass.glassFillInput.copy(alpha = 0.7f)
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("tab_groups_profile_status"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isMultiProfileSupported) Icons.Rounded.Shield else Icons.Rounded.Info,
                        contentDescription = null,
                        tint = if (isMultiProfileSupported) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isMultiProfileSupported) {
                                R.string.multi_profile_supported
                            } else {
                                R.string.multi_profile_unsupported
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (isCreating || renamingGroup != null) {
                    val isRename = renamingGroup != null
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.tab_group_name_hint)) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tab_group_name_input"),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                isCreating = false
                                renamingGroup = null
                                nameInput = ""
                            },
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val trimmed = nameInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    if (isRename) {
                                        renamingGroup?.let { onRenameGroup(it.id, trimmed) }
                                    } else {
                                        onCreateGroup(trimmed)
                                    }
                                    isCreating = false
                                    renamingGroup = null
                                    nameInput = ""
                                }
                            },
                            enabled = nameInput.isNotBlank(),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("tab_group_confirm_button"),
                        ) {
                            Text(
                                stringResource(
                                    if (isRename) R.string.action_save else R.string.action_create,
                                ),
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(groups, key = { it.id }) { group ->
                            val isActive = group.id == activeGroupId
                            val count = allTabs.count { it.groupId == group.id }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (isActive) glass.accentSoft else glass.glassFillInput.copy(alpha = 0.55f),
                                    )
                                    .clickable { onSelectGroup(group.id) }
                                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                    .testTag("group_row_${group.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = if (isActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.name,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (count == 1) {
                                            stringResource(R.string.tab_grid_title_single)
                                        } else {
                                            stringResource(R.string.tab_grid_title_plural, count)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                if (!group.isDefault) {
                                    IconButton(
                                        onClick = {
                                            renamingGroup = group
                                            nameInput = group.name
                                        },
                                        modifier = Modifier.testTag("rename_group_${group.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.tab_group_rename),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteGroup(group.id) },
                                        modifier = Modifier.testTag("delete_group_${group.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.tab_group_delete),
                                            tint = glass.dangerTint,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(NoiruseRadius.Pill)
                            .background(NoiruseGradients.badgeBlue)
                            .clickable {
                                nameInput = ""
                                isCreating = true
                            }
                            .testTag("new_tab_group_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier.size(22.dp).clip(CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.tab_group_new),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}
