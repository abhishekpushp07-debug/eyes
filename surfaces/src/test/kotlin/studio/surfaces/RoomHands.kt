package studio.surfaces

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.surfaces.hearing.HearingPlugin
import studio.surfaces.search.SearchFeedback
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.assertNotSame

/** The room as the phone draws it from its first word to its last, with the hands of a player in it. */
internal class RoomHands(
    val hearing: HearingSession,
    coached: Boolean,
) {
    lateinit var screen: SpokenScreen
    val choices = SearchFeedback(hearing.session).choices
    var plugin by mutableStateOf(plugin(coached))
    var covered by mutableStateOf(false)

    /** Gives him what he picks while he is somewhere else on his phone. */
    var attach: ((Target) -> Boolean)? = null
    private var hurries = false

    /** What the phone makes anew whenever he comes back from the settings. */
    fun plugin(coached: Boolean): HearingPlugin {
        val card = sessionCard(hearing.session, emptySet(), choices)
        return HearingPlugin(hearing.session, hearing.cast, emptyList(), card, choices = choices, coached = coached)
    }

    fun button(label: String): SemanticsNode =
        screen.nodes().firstOrNull { it.clickable && it.label == label } ?: error("No '$label': ${labels()}")

    fun labels(): List<String> = screen.nodes().map { it.label }.filter(String::isNotEmpty)

    fun press(label: String) = button(label).activate()

    /** Somebody on his phone goes offline, a notice is put away: the same moment of the story in a new frame. Nothing is drawn. */
    fun publish() {
        val before = hearing.state
        hurries = !hurries
        hearing.session.intent(Intent.SetPace(if (hurries) Pace.NORMAL else Pace.INSTANT))
        hearing.settle()
        assertNotSame(before, hearing.state)
    }

    /** What he has done reaches the story, and the page is drawn again. */
    fun answer(ms: Long = QUIET_OVER) {
        screen.advance(ms)
        hearing.settle()
        val _ = screen.nodes()
    }

    val marks: List<String> get() = hearing.view.exhibits.map { it.mark }
    val asked: Int? get() = hearing.state.interaction?.index

    val links =
        object : ArgumentOffers {
            override fun offer(target: Target) = null

            override fun find(
                frame: SessionState,
                attach: (Target) -> Boolean,
            ): AutoCloseable {
                this@RoomHands.attach = attach
                return AutoCloseable { this@RoomHands.attach = null }
            }
        }

    private companion object {
        const val QUIET_OVER = 700L
    }
}

internal fun inTheRoom(
    vararg questions: HearingQuestion,
    talk: List<Op> = testimony,
    still: Boolean = true,
    coached: Boolean = false,
    play: RoomHands.() -> Unit,
) = HearingSession(talk, questions.toList()).use { hearing ->
    val hands = RoomHands(hearing, coached)
    spokenScreen({
        StudioTheme(dark = false, reduceMotion = still) {
            hearingDesk {
                CompositionLocalProvider(
                    LocalArgumentLinks provides hands.links,
                    LocalAnswerMiss provides { hands.choices.missed(it) },
                ) { hands.plugin.Scene(hands.covered) {} }
            }
        }
    }) {
        hands.screen = this
        val _ = nodes()
        hands.play()
    }
}
