package studio.apps.calls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import studio.apps.calls.sound.CallOutput
import studio.apps.calls.sound.CallTone
import studio.apps.calls.sound.Loudness
import studio.apps.calls.sound.play
import studio.engine.director.TimePolicy
import studio.engine.query.OptionView
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.script.model.CallRole
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.HapticSpec
import studio.ui.phone.call.CallErrand
import studio.ui.phone.call.LocalCallErrand
import studio.ui.phone.plugin.ImageSlot

/** One ringing phone with everything a story can offer. */
internal object CallSample {
    private const val QUESTION = 7
    private const val PORCH = 11
    private const val SHUT = 12
    private const val WIM = 13
    private const val FROM_MS = 12_000L
    private const val TO_MS = 21_000L
    private const val OVER_MS = 4_000L
    private const val START_MS = 0L
    private const val LONG_MS = 400_000L
    private const val HALF_MS = 200_000L
    private const val HALF = 0.5f
    private const val FIRST = 0
    private const val NEXT = 1
    const val NEVER = "He never picks up."
    const val ONE = "It's one in the morning."
    const val LATE = "In a meeting. I'll call you."
    const val BUSY = "Can't talk now, text me."
    val ravi = Caller(Contact(ContactId("ravi"), "Ravi"))
    val longName = Caller(Contact(ContactId("bala"), "Balasubramaniam Venkataraghavan"))

    /** Twice as long as the longest name of our small titles, in short words and in long ones. */
    val twice =
        listOf("Harbour Locksmith 24h", "Miss Odell, Miss Odell", "Mrs Van den Berg Rao").map {
            Caller(Contact(ContactId("shop"), it))
        }
    val stranger = Caller(Contact(ContactId("unknown"), "+91 •••• ••42", kind = ContactKind.UNKNOWN_NUMBER))
    val offer =
        RingOffer(
            question = QUESTION,
            answer = act(CallRole.Answer, "Answer"),
            decline = act(CallRole.Decline, "Decline"),
            messages = listOf(act(CallRole.Message, LATE), act(CallRole.Message, BUSY)),
        )

    val lines =
        listOf(
            Spoken(PORCH, "Did you try the window?", Spoken.Voice.Hers),
            Spoken(SHUT, "It's shut. Everything is shut.", Spoken.Voice.Mine),
            Spoken(WIM, "Then it has to be Wim. He has my spare key since the flood.", Spoken.Voice.Hers),
        )

    /** It stands, so that a picture is always the same one. */
    val halfGone = CallTime(TimePolicy.Deadline(QUESTION, LONG_MS, HALF_MS, null))
    val speaks = Talk(ravi, Talk.Phase.Open, lines, time = TalkTime(FROM_MS, TO_MS, OVER_MS))
    val waits = speaks.copy(turn = Turn.Say(WIM, "On the porch. My key is inside."), time = TalkTime(TO_MS))
    val asks =
        speaks.copy(
            turn =
                Turn.Choose(
                    QUESTION,
                    listOf(OptionView(FIRST, NEVER, tried = false), OptionView(NEXT, ONE, tried = false)),
                ),
            time = TalkTime(TO_MS),
            answerIn = halfGone,
        )
    val key = Thing(PinId("key"), "Spare key")
    val note = Thing(PinId("note"), "Note from Wim", shown = true)
    val wants = speaks.copy(turn = Turn.Show(QUESTION, listOf(key, note)), time = TalkTime(TO_MS))
    val sends = speaks.copy(turn = Turn.Look(QUESTION), time = TalkTime(TO_MS))
    val lapses = Talk(ravi, Talk.Phase.Open, time = TalkTime(START_MS, LONG_MS, OVER_MS, lapse = true))
    val ended = Talk(ravi, Talk.Phase.Closed, lines, time = TalkTime(LONG_MS), note = "a clock strikes one")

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
    tongue: String = "en",
    leave: () -> Unit = {},
) {
    CompositionLocalProvider(LocalStudioLexicon provides Words.of(tongue)) {
        StudioTheme(dark = dark, reduceMotion = reduceMotion) {
            incomingCall(ring, hand, CallLook(ringing(), film = film), leave)
        }
    }
}

/** The open call of a frame. Without a [time] the clock stands where the talk begins. */
@Composable
@Suppress("LongParameterList")
internal fun sampleTalk(
    talk: Talk,
    hand: TalkHand,
    time: TalkClock = remember { TalkClock(talk.time) },
    reduceMotion: Boolean = false,
    film: CallFilmSlot? = null,
    images: ImageSlot? = null,
    errand: CallErrand? = null,
    open: Boolean = true,
    leave: () -> Unit = {},
) {
    SideEffect { hand.turn(talk.turn) }
    time.follow(talk)
    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), LocalCallErrand provides errand) {
        StudioTheme(dark = true, reduceMotion = reduceMotion) {
            if (open) openCall(talk, hand, time, CallLook(ringing(), images, film), leave)
        }
    }
}
