@file:Suppress("PackageDirectoryMismatch", "unused")

package androidx.compose.foundation.gestures

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset

/** Newer than the desktop version used here, which does not tell where the fingers are. */
@Composable
fun rememberTransformableState(onTransformation: (centroid: Offset, zoom: Float, pan: Offset, rotation: Float) -> Unit): TransformableState =
    rememberTransformableState { zoom: Float, pan: Offset, rotation: Float -> onTransformation(Offset.Unspecified, zoom, pan, rotation) }
