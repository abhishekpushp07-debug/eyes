package androidx.compose.foundation.gestures

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset

/** Newer than the desk's Compose: the form that also names the middle of the fingers, unknown here. */
@Composable
fun rememberTransformableState(onTransformation: (centroid: Offset, zoom: Float, pan: Offset, rotation: Float) -> Unit): TransformableState =
    rememberTransformableState { zoom: Float, pan: Offset, rotation: Float -> onTransformation(Offset.Unspecified, zoom, pan, rotation) }
