package studio.media.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

/** The one request of a title for the ear of the player. */
internal class GameFocus(
    context: Context,
    private val changed: (FocusChange) -> Unit,
) {
    private val system = context.getSystemService(AudioManager::class.java)
    private var held = false
    private val request =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
            .setOnAudioFocusChangeListener(::heard)
            .build()

    fun take(): Boolean {
        if (held) return true
        held = system?.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return held
    }

    fun give() {
        if (held) system?.abandonAudioFocusRequest(request)
        held = false
    }

    private fun heard(change: Int) {
        val event =
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> FocusChange.GAIN
                AudioManager.AUDIOFOCUS_LOSS -> FocusChange.PERMANENT_LOSS
                else -> FocusChange.TRANSIENT_LOSS
            }
        if (event == FocusChange.PERMANENT_LOSS) held = false
        changed(event)
    }
}
