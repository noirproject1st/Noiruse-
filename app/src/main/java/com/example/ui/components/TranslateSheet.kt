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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.TranslateHelper

@Composable
fun TranslateSheet(
    onSelectLanguage: (String) -> Unit,
    onDismiss: () -> Unit,
    onTranslateOnDevice: (String) -> Unit = {},
    isTranslating: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    DraggableGlassSheetScrim(
        onDismiss = onDismiss,
        modifier = modifier,
    ) { dragModifier ->
        LiquidGlassSurface(
            modifier = dragModifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(14.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("translate_sheet"),
            shape = RoundedCornerShape(NoiruseRadius.sheetTop),
            tier = GlassTier.SHEET,
            elevation = NoiruseElevation.sheet,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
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
                            icon = Icons.Rounded.Translate,
                            brush = NoiruseGradients.badgeViolet,
                            size = 34.dp,
                            iconSize = 18.dp,
                        )
                        Text(
                            text = stringResource(R.string.translate_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("translate_close")) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.translate_mlkit_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.translate_mlkit_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NoiruseGlassPillButton(
                        label = "English",
                        onClick = { onTranslateOnDevice("en") },
                        primary = false,
                        enabled = !isTranslating,
                        fillWidth = true,
                        leadingContent = if (isTranslating) {
                            { NoiruseGlassCircularLoader(size = 16.dp, strokeWidth = 2.dp) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("translate_mlkit_en"),
                    )
                    NoiruseGlassPillButton(
                        label = "বাংলা",
                        onClick = { onTranslateOnDevice("bn") },
                        primary = false,
                        enabled = !isTranslating,
                        fillWidth = true,
                        leadingContent = if (isTranslating) {
                            { NoiruseGlassCircularLoader(size = 16.dp, strokeWidth = 2.dp) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("translate_mlkit_bn"),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = glass.glassDivider)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.translate_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                TranslateHelper.supportedLanguages.forEach { lang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(NoiruseRadius.Inner)
                            .clickable { onSelectLanguage(lang.code) }
                            .padding(horizontal = 14.dp)
                            .testTag("translate_lang_${lang.code}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = lang.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = lang.code.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
