package studio.surfaces.bench

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.CaptioningManager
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

/** The reasons as this phone gives them now. Volume keys, reader and captions may change while the bench is open. */
@Composable
internal fun rememberWordReasons(
    titleSilent: Boolean,
    words: BenchWords,
): WordReasons {
    val phone = LocalContext.current
    val silent = heard(phone, phone::mediaSilent, phone::onVolume)
    val reader = heard(phone, phone::readerOn, phone::onReader)
    val captions = heard(phone, phone::captionsOn, phone::onCaptions)
    val says = PhoneSays(silent, reader, captions)
    return WordReasons(titleSilent, phone = says, readsNotes = words.readsNotes, asked = words.asked)
}

/** What the phone says now, and again whenever it [tells] of a change. */
@Composable
private fun heard(
    phone: Context,
    says: () -> Boolean,
    tells: (() -> Unit) -> (() -> Unit),
): Boolean {
    var now by remember(phone) { mutableStateOf(says()) }
    DisposableEffect(phone) {
        val stop = tells { now = says() }
        onDispose { stop() }
    }
    return now
}

private fun Context.mediaSilent() =
    getSystemService(AudioManager::class.java)?.getStreamVolume(AudioManager.STREAM_MUSIC) == FIRST

private fun Context.onVolume(change: () -> Unit): () -> Unit {
    val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = change()
        }
    contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
    return { contentResolver.unregisterContentObserver(observer) }
}

private fun Context.readerOn() = getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true

private fun Context.onReader(change: () -> Unit): () -> Unit {
    val manager = getSystemService(AccessibilityManager::class.java)
    val listener = AccessibilityManager.TouchExplorationStateChangeListener { change() }
    manager?.addTouchExplorationStateChangeListener(listener)
    return { manager?.removeTouchExplorationStateChangeListener(listener) }
}

private fun Context.captionsOn() = getSystemService(CaptioningManager::class.java)?.isEnabled == true

private fun Context.onCaptions(change: () -> Unit): () -> Unit {
    val manager = getSystemService(CaptioningManager::class.java)
    val listener =
        object : CaptioningManager.CaptioningChangeListener() {
            override fun onEnabledChanged(enabled: Boolean) = change()
        }
    manager?.addCaptioningChangeListener(listener)
    return { manager?.removeCaptioningChangeListener(listener) }
}
