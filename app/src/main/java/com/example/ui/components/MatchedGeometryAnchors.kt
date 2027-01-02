package com.example.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize

/**
 * Lightweight shared anchor registry enabling true matched-geometry transitions across
 * independent Z-layers (WebView active surface ↔ Tab card, LiveDownloadCapsule ↔ DownloadsSheet,
 * and floating toolbar buttons ↔ morphing popups) without reparenting platform views.
 */
@Stable
class NoiruseMatchedGeometryState {
    var moreButtonRect by mutableStateOf<Rect?>(null)
    var pageMenuButtonRect by mutableStateOf<Rect?>(null)
    var downloadCapsuleRect by mutableStateOf<Rect?>(null)
    var activeTabCardRect by mutableStateOf<Rect?>(null)
    var openedDownloadsFromCapsule by mutableStateOf(false)
    var rootSize by mutableStateOf(IntSize.Zero)
}

val LocalNoiruseMatchedGeometry = staticCompositionLocalOf<NoiruseMatchedGeometryState?> { null }

/**
 * Reports this composable's root-space bounds whenever its layout changes while attached.
 */
fun Modifier.reportAnchorRect(onRect: (Rect) -> Unit): Modifier =
    this.onGloballyPositioned { coordinates ->
        if (coordinates.isAttached) {
            onRect(coordinates.boundsInRoot())
        }
    }

/**
 * Computes a normalized [TransformOrigin] pointing at [anchor]'s center inside [containerSize],
 * falling back to [fallback] when bounds are unavailable.
 */
fun transformOriginForAnchor(
    anchor: Rect?,
    containerSize: IntSize,
    fallback: TransformOrigin = TransformOrigin.Center,
): TransformOrigin {
    if (anchor == null || containerSize.width <= 0 || containerSize.height <= 0) {
        return fallback
    }
    val fx = (anchor.center.x / containerSize.width.toFloat()).coerceIn(0f, 1f)
    val fy = (anchor.center.y / containerSize.height.toFloat()).coerceIn(0f, 1f)
    return TransformOrigin(fx, fy)
}
