package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import studio.engine.session.SessionState
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.surfaces.hearing.HearingPlugin
import studio.surfaces.hearing.hearing
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.tokens.HapticSpec
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/** The player at the table: what is seen, touched and laid down, and what the phone around the hearing is told. */
internal class Desk(
    val hearing: HearingSession,
) {
    lateinit var screen: SpokenScreen
    val laid = mutableListOf<Target>()
    val misses = mutableListOf<SessionState>()

    /** What his fingers felt. */
    val felt = mutableListOf<HapticSpec>()
    var attach: ((Target) -> Boolean)? = null

    /** He is somewhere else on his phone. */
    var away by mutableStateOf(false)

    fun nodes() = screen.nodes()

    fun pick(label: String) = screen.pick(label)

    /** Lays the paper down and waits until the room answers. */
    fun lay() {
        pick(LAY)
        screen.advance(QUIET)
    }

    fun pull(paper: String) = checkNotNull(nodes().find(paper)) { "No '$paper' on the table" }.activate()

    fun List<SemanticsNode>.find(label: String): SemanticsNode? = firstOrNull { it.clickable && it.label == label }

    val host =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) {
                laid.add(target)
                hearing.play(target)
            }

            override fun choose(optionIndex: Int) = error("No list was open")

            override fun dismiss() = error("Nobody left")
        }
    val links =
        object : ArgumentOffers {
            override fun offer(target: Target) = null

            override fun find(
                frame: SessionState,
                attach: (Target) -> Boolean,
            ): AutoCloseable {
                this@Desk.attach = attach
                return AutoCloseable { this@Desk.attach = null }
            }
        }
}

/**
 * Sits down at the first of these questions, in the real session and before the real instrument. With [letters] he does it on the
 * smallest phone.
 */
internal fun sit(
    vararg questions: HearingQuestion,
    sitting: (Sitting) -> Sitting = { it },
    letters: Float? = null,
    play: Desk.() -> Unit,
) = HearingSession(testimony, questions.toList(), sitting = sitting).use { hearing ->
    val desk = Desk(hearing)
    val plugin = HearingPlugin(hearing.session, hearing.cast, emptyList(), NoSitting)
    val request = SurfaceRequest(plugin.kind, checkNotNull(hearing.state.interaction))
    val room = @Composable { shown(plugin, request, desk) }
    spokenScreen({ if (letters == null) room() else smallestPhone(letters, room) }) {
        desk.screen = this
        desk.play()
    }
}

@Composable
private fun shown(
    plugin: HearingPlugin,
    request: SurfaceRequest,
    desk: Desk,
) = hearingDesk {
    CompositionLocalProvider(
        LocalArgumentLinks provides desk.links,
        LocalAnswerMiss provides { desk.misses.add(it) },
        LocalHapticPlayer provides { desk.felt.add(it) },
    ) {
        if (!desk.away) plugin.Surface(request, desk.host)
    }
}

internal val testimony =
    listOf(
        spoken("Theo: \"$ASKED\"", "10:02"),
        spoken("Nell: \"$AT_HOME\"", "10:03"),
        spoken("Kit: \"Thank you.\"", "10:04"),
    )
internal const val ASKED = "Where were you that evening?"
internal val LAY = words("hearing.paper.lay")

internal fun words(key: String): String = HearingWords.ENGLISH.lexicon.text(key)

private const val QUIET = 700L
