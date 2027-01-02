package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.ClosedTabUndo
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseGradients
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseSpacing
import com.example.ui.theme.NoiruseThemeTokens
import com.example.util.DownloadLiveProgress
import com.example.util.SegmentedDownloadEngine

@Composable
fun TopStatusPill(
    isOnline: Boolean,
    isSlowPage: Boolean,
    onDismissSlowPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val visible = !isOnline || isSlowPage

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        ) + fadeIn(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring())),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring()),
        ) + fadeOut(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring())),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 10.dp, start = NoiruseSpacing.md, end = NoiruseSpacing.md),
    ) {
        LiquidGlassSurface(
            shape = NoiruseRadius.Pill,
            tier = GlassTier.MENU,
            elevation = NoiruseElevation.card,
            borderHighlightColor = if (!isOnline) glass.warningTint else null,
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 14.dp,
                    end = if (isSlowPage && isOnline) 4.dp else 14.dp,
                    top = if (isSlowPage && isOnline) 0.dp else 8.dp,
                    bottom = if (isSlowPage && isOnline) 0.dp else 8.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (!isOnline) Icons.Rounded.WifiOff else Icons.Rounded.HourglassTop,
                    contentDescription = null,
                    tint = if (!isOnline) glass.warningTint else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(NoiruseSpacing.xs))
                Text(
                    text = if (!isOnline) {
                        stringResource(R.string.offline_banner)
                    } else {
                        stringResource(R.string.slow_page_banner)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isSlowPage && isOnline) {
                    IconButton(
                        onClick = onDismissSlowPage,
                        modifier = Modifier.testTag("slow_page_dismiss"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_dismiss),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating ColorOS-17-style Live Download Capsule displaying active download progress,
 * real percent (only when total size is known), and live speed. Tapping expands Downloads sheet.
 */
@Composable
fun LiveDownloadCapsule(
    activeDownloads: List<DownloadLiveProgress>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = NoiruseThemeTokens.glass
    val reduceMotion = LocalNoiruseReduceMotion.current
    val lead = activeDownloads.firstOrNull()
    val visible = lead != null
    val interaction = remember { MutableInteractionSource() }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        ) + scaleIn(
            initialScale = 0.88f,
            animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        ) + fadeIn(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring())),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring()),
        ) + scaleOut(
            targetScale = 0.88f,
            animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring()),
        ) + fadeOut(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring())),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 10.dp, start = NoiruseSpacing.md, end = NoiruseSpacing.md),
    ) {
        if (lead != null) {
            val pct = lead.progressFraction?.let { (it * 100f).toInt() }
            val speed = SegmentedDownloadEngine.formatSpeed(lead.speedBytesPerSec)
            val animatedFraction by animateFloatAsState(
                targetValue = lead.progressFraction ?: 0.35f,
                animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.floatSpring()),
                label = "liveDownloadFraction",
            )
            val subtitle = buildString {
                if (pct != null) append("$pct%")
                if (speed.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append(speed)
                }
                if (activeDownloads.size > 1) {
                    if (isNotEmpty()) append(" · ")
                    append("${activeDownloads.size} active")
                }
                if (isEmpty()) append("Downloading…")
            }

            val matchedGeometry = LocalNoiruseMatchedGeometry.current
            LiquidGlassSurface(
                shape = NoiruseRadius.Pill,
                tier = GlassTier.MENU,
                contourGlow = true,
                elevation = NoiruseElevation.capsule,
                modifier = Modifier
                    .widthIn(min = 180.dp, max = 300.dp)
                    .reportAnchorRect { matchedGeometry?.downloadCapsuleRect = it }
                    .liquidPress(interaction, pressedScale = NoiruseMotion.PRESS_SCALE)
                    .clip(NoiruseRadius.Pill)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            matchedGeometry?.openedDownloadsFromCapsule = true
                            onClick()
                        },
                    )
                    .testTag("live_download_capsule"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NoiruseIconBadge(
                        icon = Icons.Rounded.Download,
                        brush = if (glass.isDark) NoiruseGradients.tealBlueDark else NoiruseGradients.tealBlue,
                        size = 30.dp,
                        iconSize = 16.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = lead.fileName.ifBlank { "Downloading" },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .widthIn(min = 110.dp)
                                .height(3.dp)
                                .clip(NoiruseRadius.Pill)
                                .background(glass.progressTrack),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(120.dp * animatedFraction.coerceIn(0.08f, 1f))
                                    .height(3.dp)
                                    .clip(NoiruseRadius.Pill)
                                    .background(
                                        if (glass.isDark) NoiruseGradients.progressBarDark else NoiruseGradients.progressBar,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UndoTabClosedBanner(
    closedTab: ClosedTabUndo?,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalNoiruseReduceMotion.current
    AnimatedVisibility(
        visible = closedTab != null,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        ) + fadeIn(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring())),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring()),
        ) + fadeOut(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring())),
        modifier = modifier,
    ) {
        if (closedTab != null) {
            val label = closedTab.tab.title.ifBlank { stringResource(R.string.new_tab_title) }
            LiquidGlassSurface(
                shape = NoiruseRadius.Card,
                tier = GlassTier.MENU,
                elevation = NoiruseElevation.capsule,
            ) {
                Row(
                    modifier = Modifier.padding(start = NoiruseSpacing.md, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.tab_closed_message, label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    NoiruseGlassTextButton(
                        label = stringResource(R.string.action_undo),
                        onClick = onUndo,
                        modifier = Modifier.testTag("undo_close_tab_button"),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dismiss_undo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_dismiss),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusToastBanner(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalNoiruseReduceMotion.current
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring()),
        ) + fadeIn(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.sharedSpring())),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring()),
        ) + fadeOut(NoiruseMotion.adaptive(reduceMotion, NoiruseMotion.exitSpring())),
        modifier = modifier,
    ) {
        if (!message.isNullOrBlank()) {
            LiquidGlassSurface(
                shape = NoiruseRadius.Pill,
                tier = GlassTier.MENU,
                elevation = NoiruseElevation.capsule,
                modifier = Modifier.testTag("status_toast_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(start = 18.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_dismiss),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
