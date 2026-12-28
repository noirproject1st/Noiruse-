package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.browser.ReaderArticle
import com.example.browser.ReaderBlockKind
import com.example.data.ReaderFont
import com.example.data.ReaderTheme
import com.example.ui.theme.NoiruseThemeTokens

@Composable
fun ReaderOverlay(
    article: ReaderArticle?,
    isLoading: Boolean,
    readerTheme: ReaderTheme,
    readerFont: ReaderFont,
    fontScale: Float,
    onSelectTheme: (ReaderTheme) -> Unit,
    onSelectFont: (ReaderFont) -> Unit,
    onAdjustScale: (Float) -> Unit,
    onListen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val effectiveDark = when (readerTheme) {
        ReaderTheme.AUTO -> glass.isDark
        ReaderTheme.DARK -> true
        ReaderTheme.LIGHT, ReaderTheme.SEPIA -> false
    }
    val bgColor = when (readerTheme) {
        ReaderTheme.SEPIA -> Color(0xFFF6EFE2)
        else -> if (effectiveDark) Color(0xFF0E1117) else Color(0xFFFCFCFE)
    }
    val fgColor = when (readerTheme) {
        ReaderTheme.SEPIA -> Color(0xFF33291E)
        else -> if (effectiveDark) Color(0xFFEDEFF5) else Color(0xFF141820)
    }
    val mutedColor = fgColor.copy(alpha = 0.64f)
    val fontFamily = if (readerFont == ReaderFont.SERIF) FontFamily.Serif else MaterialTheme.typography.bodyLarge.fontFamily

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .testTag("reader_overlay"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.reader_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = fgColor,
                    modifier = Modifier.padding(start = 8.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (article != null) {
                        IconButton(
                            onClick = onListen,
                            modifier = Modifier.testTag("reader_listen_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = stringResource(R.string.listen_action),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("reader_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = fgColor,
                        )
                    }
                }
            }

            // Reader customization strip (Theme, Font, Size)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReaderTheme.entries.forEach { option ->
                        val selected = option == readerTheme
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectTheme(option) }
                                .padding(vertical = 8.dp)
                                .testTag("reader_theme_${option.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else fgColor.copy(alpha = 0.08f),
                                modifier = Modifier.border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(50),
                                ),
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary else fgColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (readerFont == ReaderFont.SERIF) "Serif" else "Sans",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = fontFamily),
                        color = fgColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onSelectFont(if (readerFont == ReaderFont.SANS) ReaderFont.SERIF else ReaderFont.SANS)
                            }
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .testTag("reader_font_toggle"),
                    )
                    Text(
                        text = "A-",
                        style = MaterialTheme.typography.labelLarge,
                        color = fgColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onAdjustScale((fontScale - 0.1f).coerceAtLeast(0.85f)) }
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .testTag("reader_size_down"),
                    )
                    Text(
                        text = "A+",
                        style = MaterialTheme.typography.labelLarge,
                        color = fgColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onAdjustScale((fontScale + 0.1f).coerceAtMost(1.6f)) }
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .testTag("reader_size_up"),
                    )
                }
            }

            HorizontalDivider(color = fgColor.copy(alpha = 0.08f))

            if (isLoading || article == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.reader_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = mutedColor,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item(key = "header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp),
                        ) {
                            if (article.siteName.isNotBlank()) {
                                Text(
                                    text = article.siteName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            if (article.title.isNotBlank()) {
                                Text(
                                    text = article.title,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (26f * fontScale).sp,
                                    lineHeight = (34f * fontScale).sp,
                                    color = fgColor,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            if (article.byline.isNotBlank()) {
                                Text(
                                    text = article.byline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mutedColor,
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                            }
                        }
                    }

                    items(article.blocks) { block ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                                .padding(bottom = 14.dp),
                        ) {
                            when (block.kind) {
                                ReaderBlockKind.HEADING -> Text(
                                    text = block.text,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = (20f * fontScale).sp,
                                    lineHeight = (27f * fontScale).sp,
                                    color = fgColor,
                                )

                                ReaderBlockKind.QUOTE -> Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(fgColor.copy(alpha = 0.05f), RoundedCornerShape(10.dp))
                                        .padding(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(24.dp)
                                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = block.text,
                                        fontFamily = fontFamily,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = (16f * fontScale).sp,
                                        lineHeight = (25f * fontScale).sp,
                                        color = mutedColor,
                                    )
                                }

                                ReaderBlockKind.LIST_ITEM -> Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "•  ",
                                        fontSize = (17f * fontScale).sp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = block.text,
                                        fontFamily = fontFamily,
                                        fontSize = (16.5f * fontScale).sp,
                                        lineHeight = (26f * fontScale).sp,
                                        color = fgColor,
                                    )
                                }

                                ReaderBlockKind.PARAGRAPH -> Text(
                                    text = block.text,
                                    fontFamily = fontFamily,
                                    fontSize = (17f * fontScale).sp,
                                    lineHeight = (28f * fontScale).sp,
                                    color = fgColor,
                                )
                            }
                        }
                    }

                    item(key = "bottom_pad") {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }
    }
}
