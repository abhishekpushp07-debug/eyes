package studio.media.bench

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import studio.media.audio.TitleSound

/** Whether somebody who spoke now would be heard. To ask takes the voice from nobody. */
public val TitleSound.audible: Boolean get() = playable && voiceOn

/**
 * Whether the voice comes back to whoever runs unheard. A phone call that was there before the title refuses the sound once and
 * never says that it is over. Only he can ask again then, with a press, and his silent strip is not stopped for it.
 */
public val TitleSound.comesBack: Boolean get() = audible && focusHeld != false

/** While [mute] says that a sound runs which nobody hears, it is [tried] twice a second whether a voice would be heard again. */
public suspend fun heardAgain(
    mute: Flow<Boolean>,
    tried: () -> Unit,
): Unit =
    mute.collectLatest {
        while (it) {
            delay(ASK_MS)
            tried()
        }
    }

private const val ASK_MS = 500L
