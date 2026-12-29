package studio.surfaces.bench

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

/** A thumb that begins on a fader at the edge of the glass means the fader and not the way back. */
internal fun Modifier.edgesAreOurs(): Modifier = systemGestureExclusion()

/** The reasons as this phone gives them now. The volume keys and the screen reader change them while the bench is open. */
@Composable
internal fun rememberWordReasons(
    titleSilent: Boolean,
    asked: Boolean,
): WordReasons {
    val context = LocalContext.current
    var silent by remember(context) { mutableStateOf(context.mediaSilent()) }
    var reader by remember(context) { mutableStateOf(context.readerOn()) }
    DisposableEffect(context) {
        val volume =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    silent = context.mediaSilent()
                }
            }
        val manager = context.getSystemService(AccessibilityManager::class.java)
        val touch = AccessibilityManager.TouchExplorationStateChangeListener { reader = it }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, volume)
        manager?.addTouchExplorationStateChangeListener(touch)
        onDispose {
            context.contentResolver.unregisterContentObserver(volume)
            manager?.removeTouchExplorationStateChangeListener(touch)
        }
    }
    return WordReasons(titleSilent, silent, reader, asked)
}

private fun Context.mediaSilent() =
    getSystemService(AudioManager::class.java)?.getStreamVolume(AudioManager.STREAM_MUSIC) == FIRST

private fun Context.readerOn() = getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
