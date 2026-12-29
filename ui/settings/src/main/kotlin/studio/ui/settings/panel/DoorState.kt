package studio.ui.settings.panel

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.panel.PanelYes
import studio.script.model.seal.Invitation

/**
 * The version of the words he says yes to. It changes when the promise or one of the yeses changes its meaning. The door
 * then takes an older yes for none, but whoever is in already does not come by it again: ask him in the same commit.
 */
internal const val WORDING = 1

public enum class DoorStep { SHUT, OPENING, OPEN }

/** What is said under the code while he types. */
internal sealed interface CodeSays {
    data object Paste : CodeSays

    data class More(
        val signs: Int,
    ) : CodeSays

    data object Whole : CodeSays

    data object Slip : CodeSays

    data object NotThere : CodeSays

    data object OtherBuild : CodeSays
}

/** The door of a sealed title: three sentences, a promise, a yes that may stay a no, and the code. */
@Stable
public class DoorState(
    /** What he said here before, for example on a phone that can no longer read his key. */
    private val before: PanelYes = PanelYes(),
    /** Tries the key on the seal. When it fits, his yeses are written down before the door opens, and never without it. */
    private val admit: suspend (Invitation, PanelYes) -> Boolean,
) {
    internal var promise by mutableStateOf(before.promise == WORDING)
    internal var counts by mutableStateOf(before.counts == WORDING)
    internal val typed = TextFieldState()
    private var answer by mutableStateOf<CodeSays?>(null)
    private var knocked by mutableStateOf(false)

    public var step: DoorStep by mutableStateOf(DoorStep.SHUT)
        private set

    /** The door says why it stays shut, but not before he has tried it. */
    internal val wantsPromise: Boolean get() = knocked && !promise

    /** The same for a code that is not whole yet. As soon as he types on, nobody hurries him. */
    internal val wantsCode: Boolean get() = knocked && Invitation.of(code) == null

    internal val says: CodeSays
        get() =
            answer ?: when (val reading = Invitation.read(code)) {
                is Invitation.Reading.Whole -> {
                    CodeSays.Whole
                }

                is Invitation.Reading.Slip -> {
                    CodeSays.Slip
                }

                is Invitation.Reading.Unfinished -> {
                    if (signs(code).isEmpty()) CodeSays.Paste else CodeSays.More(Invitation.LENGTH - reading.signs)
                }
            }

    private val code: String
        get() = typed.text.toString()

    /** Four signs are said at a time, as he would read them to somebody. */
    internal val spoken: String get() = signs(code).chunked(GROUP).joinToString()

    /** A pasted message leaves only its code behind. One without a code changes nothing, and he is told so. */
    internal val tidy =
        InputTransformation {
            val next = asCharSequence().toString()
            val found = Invitation.find(next)?.shown
            val tooLong = found == null && signs(next).length > Invitation.LENGTH
            when {
                step != DoorStep.SHUT -> {
                    revertAllChanges()
                }

                tooLong -> {
                    if (next.length > originalText.length.inc()) answer = CodeSays.NotThere
                    revertAllChanges()
                }

                next != originalText.toString() -> {
                    answer = null
                    knocked = false
                    if (found != null && found != next) replace(START, length, found)
                }
            }
        }

    internal suspend fun knock() {
        if (step != DoorStep.SHUT) return
        knocked = true
        val invitation = Invitation.of(code) ?: return
        if (!promise) return
        val yes = before.copy(promise = WORDING, counts = WORDING.takeIf { counts })
        var next = DoorStep.SHUT
        step = DoorStep.OPENING
        try {
            if (admit(invitation, yes)) next = DoorStep.OPEN else answer = CodeSays.OtherBuild
        } finally {
            // Whoever turns his phone in this second finds the door shut and his code still in it.
            step = next
        }
    }

    private fun signs(text: String) = text.filter(Char::isLetterOrDigit)

    private companion object {
        const val GROUP = 4
        const val START = 0
    }
}
