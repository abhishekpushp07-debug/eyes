package studio.surfaces.field

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import studio.engine.query.Field
import studio.kernel.AssetId
import studio.kernel.Graphemes
import studio.script.model.story.RadioCall
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Text

/** Plays a voice and comes back when it is over, or at once where there is none. */
internal typealias Speak = suspend (AssetId) -> Unit

/** What is said in one scene. Each call is said once, one after the other, also when he was away in between. */
@Stable
internal class Voices(
    said: Int = NONE,
    heard: Int = said,
) {
    /** How many calls of the run stand on the screen. */
    var said: Int by mutableIntStateOf(said)
        private set

    /** How many of them have had their time. */
    var heard: Int by mutableIntStateOf(heard)
        private set

    /** How many of them were given to the player of the voices. */
    private var spoken = said

    /** The two numbers, for the phone to write down. */
    val left: List<Any?> get() = listOf(said, heard)

    /** As he [left] them. What was not said to its end is said again, but no voice is heard twice. */
    fun goOn(left: List<Any?>) {
        val (said, heard) = left.map { it as? Int }.takeIf { it.size == TWO } ?: return
        if (said == null || heard == null || heard < NONE || heard !in said - ONE..said) return
        this.said = said
        this.heard = heard
        spoken = said
    }

    /** The one that is said at this moment. */
    fun now(calls: List<RadioCall>): RadioCall? = calls.getOrNull(said - ONE).takeIf { heard < said }

    /** What is new in [calls]. The words stay as long as they need, and longer where the voice is slower. */
    suspend fun say(
        calls: List<RadioCall>,
        speak: Speak,
    ) {
        while (heard < calls.size) {
            // Whoever went away in the middle of a call finds its words again, with their whole time.
            if (said == heard) said++
            val call = calls[said - ONE]
            coroutineScope {
                val voice = launch { speakOnce(call, speak) }
                var past = START
                whileSeen { ms ->
                    past += ms
                    past < call.readMs || (voice.isActive && past < LONGEST)
                }
                voice.cancel()
            }
            heard = said
        }
    }

    /** Without a clock he has read what stands here, and the next one comes. */
    fun next(calls: List<RadioCall>) {
        heard = said
        if (said < calls.size) said++
    }

    /** Speaks whatever he goes on to. The words wait for him and not for the voice. */
    suspend fun follow(
        calls: List<RadioCall>,
        speak: Speak,
    ): Unit = snapshotFlow { said }.collectLatest { said -> calls.getOrNull(said - ONE)?.let { speakOnce(it, speak) } }

    private suspend fun speakOnce(
        call: RadioCall,
        speak: Speak,
    ) {
        if (spoken == said) return
        spoken = said
        call.voice?.let { speak(it) }
    }

    private companion object {
        const val START = 0L

        /** A player that hangs must not keep him from the end. */
        const val LONGEST = 20_000L
    }
}

/** The calls up to this [minute], in the order in which they are said. */
internal fun Field.Run.calls(minute: Int = Int.MAX_VALUE): List<RadioCall> =
    moments.filter { it.step.minute <= minute }.flatMap { it.calls }

/** A look, and then every written letter. */
internal val RadioCall.readMs: Long get() = LOOK_MS + Graphemes.count(words) * LETTER_MS

/** Who speaks, and what he says. */
internal val RadioCall.words: String get() = sign?.let { "$it: $line" } ?: line

/** The last [calls]: the newest on top and read out, the two before it under it. */
@Composable
internal fun callStrip(calls: List<RadioCall>) {
    if (calls.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
        Text(calls.last().words, Modifier.liveRegion(polite = true), Studio.type.body)
        for (call in calls.dropLast(ONE).takeLast(TWO).asReversed()) {
            Text(call.words, style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)
        }
    }
}

private const val NONE = 0
private const val ONE = 1
private const val TWO = 2
private const val LOOK_MS = 900L
private const val LETTER_MS = 60L
