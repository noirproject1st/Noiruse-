package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.ui.theme.LocalNoiruseReduceMotion
import com.example.ui.theme.NoiruseElevation
import com.example.ui.theme.NoiruseMotion
import com.example.ui.theme.NoiruseRadius
import com.example.ui.theme.NoiruseSpacing
import com.example.ui.theme.NoiruseSurfaceTokens
import com.example.ui.theme.NoiruseThemeTokens

/**
 * Centered frosted Liquid Glass dialog replacing stock Material AlertDialog.
 * Honors system Reduce Motion and supports backdrop tap-to-dismiss.
 */
@Composable
fun NoiruseGlassDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduceMotion = LocalNoiruseReduceMotion.current
    val scale = remember { Animatable(if (reduceMotion) 1f else 0.92f) }
    val alpha = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            scale.snapTo(1f)
            alpha.snapTo(1f)
        } else {
            scale.animateTo(1f, NoiruseMotion.sharedSpring())
        }
    }
    LaunchedEffect(reduceMotion) {
        if (!reduceMotion) {
            alpha.animateTo(1f, NoiruseMotion.sharedSpring())
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NoiruseSpacing.lg),
            contentAlignment = Alignment.Center,
        ) {
            LiquidGlassSurface(
                shape = NoiruseRadius.Menu,
                tier = GlassTier.MENU,
                elevation = NoiruseElevation.menu,
                modifier = modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .graphicsLayer {
                        this.alpha = alpha.value
                        scaleX = scale.value
                        scaleY = scale.value
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(NoiruseSpacing.lg),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(NoiruseSpacing.sm))
                    content()
                    Spacer(Modifier.height(NoiruseSpacing.lg))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dismissButton != null) {
                            dismissButton()
                            Spacer(Modifier.width(NoiruseSpacing.xs))
                        }
                        confirmButton()
                    }
                }
            }
        }
    }
}

/**
 * Frosted Liquid Glass popup menu replacing stock Material DropdownMenu.
 */
@Composable
fun NoiruseGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: IntOffset = IntOffset(0, 0),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val reduceMotion = LocalNoiruseReduceMotion.current
    val scale = remember { Animatable(if (reduceMotion) 1f else 0.90f) }
    val alpha = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(expanded, reduceMotion) {
        if (reduceMotion) {
            scale.snapTo(1f)
            alpha.snapTo(1f)
        } else {
            scale.animateTo(1f, NoiruseMotion.sharedSpring())
        }
    }
    LaunchedEffect(expanded, reduceMotion) {
        if (!reduceMotion) {
            alpha.animateTo(1f, NoiruseMotion.sharedSpring())
        }
    }

    Popup(
        alignment = Alignment.TopEnd,
        offset = offset,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        LiquidGlassSurface(
            shape = NoiruseRadius.Menu,
            tier = GlassTier.MENU,
            elevation = NoiruseElevation.menu,
            modifier = modifier
                .widthIn(min = 196.dp, max = 272.dp)
                .graphicsLayer {
                    this.alpha = alpha.value
                    scaleX = scale.value
                    scaleY = scale.value
                },
        ) {
            Column(
                modifier = Modifier.padding(vertical = NoiruseSpacing.xs, horizontal = 6.dp),
                content = content,
            )
        }
    }
}

/**
 * Single interactive menu row inside [NoiruseGlassDropdownMenu] with 48dp touch target.
 */
@Composable
fun NoiruseGlassDropdownItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val glass = NoiruseThemeTokens.glass
    val interaction = remember { MutableInteractionSource() }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
        destructive -> NoiruseSurfaceTokens.dangerText(glass.isDark)
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(NoiruseRadius.concentricShape(NoiruseRadius.menu, 8.dp))
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .liquidPress(interaction, pressedScale = 0.97f)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .height(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NoiruseSpacing.sm),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fg.copy(alpha = if (enabled) 0.92f else 0.42f),
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Compact wrapper row for glass dialogs & forms that keeps secondary/primary pill buttons properly sized.
 */
@Composable
fun NoiruseDialogButtonBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
