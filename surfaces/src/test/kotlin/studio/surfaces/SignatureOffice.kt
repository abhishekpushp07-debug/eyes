package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.script.model.ir.Target
import studio.surfaces.AtTheDesk.FRAME
import studio.surfaces.AtTheDesk.WRITTEN
import studio.surfaces.statement.StatementPlugin
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The page before him, and an officer who takes what he signs. */
internal class Office(
    val desk: StatementSession,
) : SurfaceHost<Target> {
    lateinit var screen: SpokenScreen
    val taken = mutableListOf<Target>()
    val plugin = StatementPlugin(desk.session, desk.cast, NoPage)
    var covered by mutableStateOf(false)

    fun line(spoken: String): SemanticsNode? =
        screen.nodes().firstOrNull { it.description == spoken || it.label == spoken }

    /** The same, if the phone reads it out. */
    fun heard(spoken: String): SemanticsNode {
        assertTrue(spoken in screen.readAloud(), "Nobody hears '$spoken'")
        return assertNotNull(line(spoken))
    }

    fun signed() = screen.nodes().firstOrNull { it.description.startsWith("Signed: Kit, ") }

    fun offers(words: String) = screen.nodes().any { it.clickable && it.label == words }

    /** The one the pen stands over. */
    fun open() =
        screen
            .nodes()
            .single { it.config.getOrNull(SemanticsProperties.Selected) == true && it.description.isNotEmpty() }
            .description

    fun write(vararg sentences: String) {
        for (words in sentences) {
            lie(WRITTEN)
            screen.pick(words)
            desk.settle()
        }
        lie(WRITTEN)
    }

    /** Where he puts his thumb down. */
    fun signature() = assertNotNull(line("Sign") ?: line("Yes, sign")).boundsInRoot.center

    fun reach() {
        assertNotNull(line("Sign")).activate()
        lie(WRITTEN)
    }

    /** The clock of a hold begins with the first frame that is drawn under the finger. */
    fun hold(ms: Long) = screen.touch(listOf(signature()), FRAME + ms)

    fun lie(ms: Long) = screen.advance(ms)

    override fun submit(target: Target) {
        taken += target
        desk.play(target)
    }

    override fun choose(optionIndex: Int) = error("No list was open")

    override fun dismiss() = error("Nobody left")
}

internal fun office(
    disk: HearingStorage = HearingStorage(),
    asked: Boolean = true,
    play: Office.() -> Unit,
) = StatementSession(disk = disk, asked = asked).use { session ->
    val office = Office(session)
    val request = session.state.interaction?.let { SurfaceRequest("statement", it) }
    spokenScreen({
        hearingDesk { if (!office.covered && request != null) office.plugin.Surface(request, office) }
    }) {
        office.screen = this
        nodes()
        office.play()
    }
}

private object NoPage : SurfacePlugin {
    override val kind = "card"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) = Unit
}

/** What is said and how long it takes at this desk. */
internal object AtTheDesk {
    const val ONE = 1
    const val FRAME = 16L
    const val WRITTEN = 260L
    const val STILL = 1_200L
    const val SHORT = 200L
    const val LONG = 1_600L
    const val MONDAY = "On Monday I had the key."
    const val TUESDAY = "On Tuesday I had the key."
    const val OPENED = "I opened the box."
    const val WHICH_DAY = "Which day was it?"
    val LEAVE = HearingWords.ENGLISH.lexicon.text("statement.none")
}
