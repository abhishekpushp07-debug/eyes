package studio.media.audio

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

/** The sound of the phone, asked for as a game asks for it. [changed] hears what other apps do with it. */
internal fun gameFocus(changed: (FocusChange) -> Unit): AudioFocusRequest =
    AudioFocusRequest
        .Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
        .setOnAudioFocusChangeListener { change ->
            changed(
                when (change) {
                    AudioManager.AUDIOFOCUS_GAIN -> FocusChange.GAIN
                    AudioManager.AUDIOFOCUS_LOSS -> FocusChange.PERMANENT_LOSS
                    else -> FocusChange.TRANSIENT_LOSS
                },
            )
        }.build()
