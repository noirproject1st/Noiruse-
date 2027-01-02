package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseReaderTokens
import com.example.ui.theme.NoiruseSpacing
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
    val reduceMotion = LocalNoiruseReduceMotion.current
    val effectiveDark = when (readerTheme) {
        ReaderTheme.AUTO -> glass.isDark
        ReaderTheme.DARK -> true
        ReaderTheme.LIGHT, ReaderTheme.SEPIA -> false
    }
    val targetBg = when (readerTheme) {
        ReaderTheme.SEPIA -> NoiruseReaderTokens.sepiaBackground
        else -> if (effectiveDark) NoiruseReaderTokens.darkBackground else NoiruseReaderTokens.lightBackground
    }
    val targetFg = when (readerTheme) {
        ReaderTheme.SEPIA -> NoiruseReaderTokens.sepiaForeground
        else -> if (effectiveDark) NoiruseReaderTokens.darkForeground else NoiruseReaderTokens.lightForeground
    }
    val colorSpec = NoiruseMotion.adaptive<Color>(reduceMotion, NoiruseMotion.sharedSpring())
    val bgColor by animateColorAsState(targetValue = targetBg, animationSpec = colorSpec, label = "readerBg")
    val fgColor by animateColorAsState(targetValue = targetFg, animationSpec = colorSpec, label = "readerFg")
    val mutedColor = fgColor.copy(alpha = 0.64f)
    val fontFamily = if (readerFont == ReaderFont.SERIF) FontFamily.Serif else MaterialTheme.typography.bodyLarge.fontFamily
    val chromeTint = bgColor.copy(alpha = if (effectiveDark) 0.86f else 0.88f)
    val shimmerBase = fgColor.copy(alpha = 0.08f)
    val shimmerHighlight = if (effectiveDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f)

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
            // Floating frosted glass reader header & control strip
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = NoiruseSpacing.sm, vertical = NoiruseSpacing.xs),
                shape = NoiruseRadius.Card,
                tier = GlassTier.CARD,
                elevation = NoiruseElevation.card,
                fillOverride = chromeTint,
                borderHighlightColor = fgColor.copy(alpha = 0.14f),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.reader_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = fgColor,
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
                            .padding(start = 10.dp, end = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ReaderTheme.entries.forEach { option ->
                                val selected = option == readerTheme
                                val interaction = remember { MutableInteractionSource() }
                                val chipBg by animateColorAsState(
                                    targetValue = if (selected) {
                                        Color.Transparent
                                    } else {
                                        fgColor.copy(alpha = 0.08f)
                                    },
                                    animationSpec = colorSpec,
                                    label = "readerThemeChipBg",
                                )
                                Box(
                                    modifier = Modifier
                                        .height(NoiruseSpacing.minTouchTarget)
                                        .clickable(
                                            interactionSource = interaction,
                                            indication = null,
                                            role = Role.RadioButton,
                                            onClick = { onSelectTheme(option) },
                                        )
                                        .liquidPress(interaction, pressedScale = 0.94f)
                                        .testTag("reader_theme_${option.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(NoiruseRadius.Pill)
                                            .then(
                                                if (selected) {
                                                    Modifier.background(NoiruseGradients.badgeBlue)
                                                } else {
                                                    Modifier.background(chipBg)
                                                },
                                            )
                                            .border(
                                                width = if (selected) 0.75.dp else 0.5.dp,
                                                color = if (selected) {
                                                    Color.White.copy(alpha = 0.55f)
                                                } else {
                                                    fgColor.copy(alpha = 0.14f)
                                                },
                                                shape = NoiruseRadius.Pill,
                                            )
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = if (selected) Color.White else fgColor,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            ReaderStepPill(
                                label = if (readerFont == ReaderFont.SERIF) "Serif" else "Sans",
                                fgColor = fgColor,
                                fontFamily = fontFamily,
                                onClick = {
                                    onSelectFont(if (readerFont == ReaderFont.SANS) ReaderFont.SERIF else ReaderFont.SANS)
                                },
                                modifier = Modifier.testTag("reader_font_toggle"),
                            )
                            ReaderStepPill(
                                label = "A-",
                                fgColor = fgColor,
                                onClick = { onAdjustScale((fontScale - 0.1f).coerceAtLeast(0.85f)) },
                                modifier = Modifier.testTag("reader_size_down"),
                            )
                            ReaderStepPill(
                                label = "A+",
                                fgColor = fgColor,
                                onClick = { onAdjustScale((fontScale + 0.1f).coerceAtMost(1.6f)) },
                                modifier = Modifier.testTag("reader_size_up"),
                            )
                        }
                    }
                }
            }

            if (isLoading || article == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NoiruseGlassCircularLoader(
                                size = 18.dp,
                                strokeWidth = 2.2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.reader_loading),
                                style = MaterialTheme.typography.labelLarge,
                                color = mutedColor,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        // Title shimmer
                        NoiruseShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.32f)
                                .height(12.dp),
                            shape = NoiruseRadius.Pill,
                            baseColor = shimmerBase,
                            highlightColor = shimmerHighlight,
                        )
                        NoiruseShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .height(26.dp),
                            shape = NoiruseRadius.Micro,
                            baseColor = shimmerBase,
                            highlightColor = shimmerHighlight,
                        )
                        NoiruseShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .height(26.dp),
                            shape = NoiruseRadius.Micro,
                            baseColor = shimmerBase,
                            highlightColor = shimmerHighlight,
                        )
                        NoiruseShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(14.dp),
                            shape = NoiruseRadius.Pill,
                            baseColor = shimmerBase,
                            highlightColor = shimmerHighlight,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        // Staggered paragraph lines
                        listOf(1f, 0.96f, 0.90f, 0.72f, 1f, 0.93f, 0.85f, 0.60f).forEach { fraction ->
                            NoiruseShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(15.dp),
                                shape = NoiruseRadius.Pill,
                                baseColor = shimmerBase,
                                highlightColor = shimmerHighlight,
                            )
                        }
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
                                        .background(fgColor.copy(alpha = 0.05f), NoiruseRadius.Inner)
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

@Composable
private fun ReaderStepPill(
    label: String,
    fgColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(NoiruseSpacing.minTouchTarget)
            .clip(NoiruseRadius.Pill)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .liquidPress(interaction, pressedScale = 0.92f)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(34.dp)
                .clip(NoiruseRadius.Pill)
                .background(fgColor.copy(alpha = 0.08f))
                .border(0.5.dp, fgColor.copy(alpha = 0.14f), NoiruseRadius.Pill)
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = fontFamily ?: MaterialTheme.typography.labelMedium.fontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = fgColor,
            )
        }
    }
}

