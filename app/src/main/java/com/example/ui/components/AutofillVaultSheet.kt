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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SavedLoginEntity
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.AutofillSystemHelper

@Composable
fun AutofillVaultSheet(
    logins: List<SavedLoginEntity>,
    currentHost: String,
    isCurrentPageHttps: Boolean,
    onSaveLogin: (host: String, username: String, password: String) -> Unit,
    onFillLogin: (SavedLoginEntity) -> Unit,
    onDeleteLogin: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val context = LocalContext.current
    val systemStatus = remember(context) { AutofillSystemHelper.getStatus(context) }
    var showAddDialog by remember { mutableStateOf(false) }

    DraggableGlassSheetScrim(
        onDismiss = onDismiss,
        modifier = modifier,
    ) { dragModifier ->
        LiquidGlassSurface(
            modifier = dragModifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .navigationBarsPadding()
                .padding(14.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("autofill_sheet"),
            shape = RoundedCornerShape(NoiruseRadius.sheetTop),
            tier = GlassTier.SHEET,
            elevation = NoiruseElevation.sheet,
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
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
                            icon = Icons.Rounded.Key,
                            brush = NoiruseGradients.badgeAmber,
                            size = 34.dp,
                            iconSize = 18.dp,
                        )
                        Text(
                            text = stringResource(R.string.autofill_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("autofill_close")) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item(key = "system_autofill_card") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(glass.glassFillInput, NoiruseRadius.Tile)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.autofill_system_section),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = systemStatus.providerSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(
                                    if (systemStatus.supportsSystemPasskeys) {
                                        R.string.autofill_passkey_supported
                                    } else {
                                        R.string.autofill_passkey_older
                                    },
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            NoiruseGlassPillButton(
                                label = stringResource(R.string.autofill_open_settings),
                                onClick = { AutofillSystemHelper.openSystemAutofillSettings(context) },
                                primary = false,
                                outlined = true,
                                leadingContent = {
                                    Icon(
                                        Icons.Rounded.OpenInNew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier = Modifier.testTag("autofill_open_system_settings"),
                            )
                        }
                    }

                    item(key = "vault_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.autofill_vault_section),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            NoiruseGlassTextButton(
                                label = stringResource(R.string.autofill_add_login),
                                onClick = { showAddDialog = true },
                                modifier = Modifier.testTag("autofill_add_button"),
                            )
                        }
                        Text(
                            text = stringResource(R.string.autofill_vault_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (logins.isEmpty()) {
                        item(key = "vault_empty") {
                            NoiruseEmptyState(
                                icon = Icons.Rounded.Password,
                                title = stringResource(R.string.autofill_vault_section),
                                subtitle = stringResource(R.string.autofill_empty),
                                accentBrush = NoiruseGradients.badgeAmber,
                            )
                        }
                    } else {
                        items(logins, key = { it.id }) { login ->
                            val matchesActive = isCurrentPageHttps && currentHost.equals(login.host, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(glass.glassFillInput)
                                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                                    .testTag("login_item_${login.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Password,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = login.host,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = login.username,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (matchesActive) {
                                    NoiruseGlassPillButton(
                                        label = stringResource(R.string.autofill_fill_action),
                                        onClick = { onFillLogin(login) },
                                        primary = true,
                                        modifier = Modifier.testTag("login_fill_${login.id}"),
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteLogin(login.id) },
                                    modifier = Modifier.testTag("login_delete_${login.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var host by remember { mutableStateOf(currentHost) }
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }

        NoiruseGlassDialog(
            onDismissRequest = { showAddDialog = false },
            title = stringResource(R.string.autofill_add_login),
            confirmButton = {
                NoiruseGlassPillButton(
                    label = stringResource(R.string.action_save),
                    onClick = {
                        if (host.isNotBlank() && username.isNotBlank() && password.isNotEmpty()) {
                            onSaveLogin(host.trim(), username.trim(), password)
                            showAddDialog = false
                        }
                    },
                    primary = true,
                    enabled = host.isNotBlank() && username.isNotBlank() && password.isNotEmpty(),
                    modifier = Modifier.testTag("autofill_save_confirm"),
                )
            },
            dismissButton = {
                NoiruseGlassTextButton(
                    label = stringResource(R.string.action_cancel),
                    onClick = { showAddDialog = false },
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    singleLine = true,
                    shape = NoiruseRadius.Control,
                    label = { Text(stringResource(R.string.autofill_host_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("autofill_host_input"),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    singleLine = true,
                    shape = NoiruseRadius.Control,
                    label = { Text(stringResource(R.string.autofill_username_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("autofill_username_input"),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    shape = NoiruseRadius.Control,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text(stringResource(R.string.autofill_password_hint)) },
                    modifier = Modifier.fillMaxWidth().testTag("autofill_password_input"),
                )
            }
        }
    }
}
