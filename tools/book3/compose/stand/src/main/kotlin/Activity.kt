@file:Suppress("PackageDirectoryMismatch", "unused")

package androidx.activity.compose

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow

val LocalActivity: ProvidableCompositionLocal<ComponentActivity?> = staticCompositionLocalOf { null }

/** A picture has no back key. */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) = Unit

@Composable
fun PredictiveBackHandler(enabled: Boolean = true, onBack: suspend (progress: Flow<BackEventCompat>) -> Unit) = Unit
