package studio.apps.calls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import studio.apps.calls.sound.CallOutput
import studio.apps.calls.sound.CallTone
import studio.apps.calls.sound.Loudness
import studio.apps.calls.sound.play
import studio.engine.query.OptionView
import studio.kernel.ContactId
import studio.script.model.CallRole
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.HapticSpec

/** One ringing phone with everything a story can offer. */
internal object CallSample {
    private const val QUESTION = 7
    const val LATE = "In a meeting. I'll call you."
    const val BUSY = "Can't talk now, text me."
    val ravi = Caller(Contact(ContactId("ravi"), "Ravi"))
    val longName = Caller(Contact(ContactId("bala"), "Balasubramaniam Venkataraghavan"))
    val stranger = Caller(Contact(ContactId("unknown"), "+91 •••• ••42", kind = ContactKind.UNKNOWN_NUMBER))
    val offer =
        RingOffer(
            question = QUESTION,
            answer = act(CallRole.Answer, "Answer"),
            decline = act(CallRole.Decline, "Decline"),
            messages = listOf(act(CallRole.Message, LATE), act(CallRole.Message, BUSY)),
        )

    private fun act(
        role: CallRole,
        label: String,
    ) = RingAct(role, OptionView(role.ordinal, label, tried = false))
}

private const val NO_ROUND = 0

/** The rounds of a ring, without its sound. */
@Composable
private fun ringing(): IntState {
    val rounds = remember { mutableIntStateOf(NO_ROUND) }
    LaunchedEffect(rounds) {
        CallTone.RING.play({ Loudness.SILENT }, Silence) { rounds.intValue = rounds.intValue.inc() }
    }
    return rounds
}

private object Silence : CallOutput {
    override fun sound(id: String) = Unit

    override fun touch(spec: HapticSpec) = Unit
}

@Composable
@Suppress("LongParameterList")
internal fun sampleCall(
    ring: Ring,
    hand: RingHand,
    dark: Boolean = true,
    reduceMotion: Boolean = false,
    film: CallFilmSlot? = null,
    leave: () -> Unit = {},
) {
    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
        StudioTheme(dark = dark, reduceMotion = reduceMotion) {
            incomingCall(ring, hand, ringing(), CallLook(film = film), leave)
        }
    }
}
