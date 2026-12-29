package androidx.activity.compose

import androidx.activity.BackEventCompat
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow

val LocalActivity = staticCompositionLocalOf<Activity?> { null }

@Composable fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) = Unit

@Composable fun PredictiveBackHandler(enabled: Boolean = true, onBack: suspend (Flow<BackEventCompat>) -> Unit) = Unit
