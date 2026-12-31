package studio.engine.phone

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CompletableDeferred
import org.junit.Test
import studio.engine.director.Pace
import studio.engine.paper.Composition
import studio.engine.query.InteractionView
import studio.engine.session.Intent
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.story.Order
import studio.script.model.story.Statement
import studio.script.model.story.StoryLine
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // One stands for any place, playback or option.
class ExamTouchTest {
    private val chat = ThreadId("someone")

    private fun asks(present: Presentation) =
        InteractionView(1, present, null, "", persistentListOf(), null, null, false, 0, persistentSetOf())

    private val touching =
        listOf(
            Intent.Watch(1, "post"),
            Intent.Read(chat, 1, 1),
            Intent.DismissNotice(1, 1),
            Intent.Play(Input.Send),
            Intent.Play(Input.Act(Target.Pick(1))),
        )

    private val free =
        listOf(
            Intent.Focus(null),
            Intent.Route("home", null, 1),
            Intent.View(ViewState()),
            Intent.Scroll(chat, null, 1, 1),
            Intent.CoachSeen(1, 1, "search"),
            Intent.Look(1, Target.Thread(chat)),
            Intent.KeepOrder(1, Order(emptyList())),
            Intent.NamePin(PinId("P01"), "His alibi"),
            Intent.KeepLength(PinId("tape:room:a:b"), true),
            Intent.Lay(1, 1, persistentListOf()),
            Intent.EditPage(1, ViewState.Draft(1, persistentListOf(), null)),
            Intent.Write(
                1,
                1,
                Composition.of(Statement(StoryLine(SeasonId("s1"), 1, 1), Statement.Kind.REPLY, emptyList())),
            ),
            Intent.Covered(true),
            Intent.ReadOn(slowly = false),
            Intent.Unlock(),
            Intent.SetPace(Pace.NORMAL),
            Intent.StartEpisode(1),
            Intent.DismissRecap(1),
            Intent.RestartEpisode,
            Intent.ResetTitle(false),
            Intent.ExportSave(CompletableDeferred()),
            Intent.ImportSave(byteArrayOf()),
            Intent.Hurry,
            Intent.Pause,
            Intent.Resume,
            Intent.ClearGate,
            Intent.AcknowledgeNotice,
            Intent.RetryStep,
            Intent.Close,
            Intent.Play(Input.Choose(1, 0)),
            Intent.Play(Input.Present(1, PinId("photo"))),
            Intent.Play(Input.Submit(1, Target.Text("1234"))),
            Intent.Play(Input.Fill(1, emptyList())),
            Intent.Play(Input.PinIt(PinId("photo"))),
            Intent.Play(Input.SavePin(chat, 1)),
            Intent.Play(Input.DropPin(chat, 1)),
            Intent.Play(Input.Dismiss(1)),
            Intent.Play(Input.Hint(1)),
            Intent.Play(Input.Timeout(1)),
        )

    @Test
    fun `only what the owner could notice touches his phone`() {
        for (waiting in Presentation.entries.filter { it != Presentation.REPLY }.map(::asks) + null) {
            for (intent in touching) assertTrue(intent.touches(waiting), "$intent")
            for (intent in free) assertFalse(intent.touches(waiting), "$intent")
        }
    }

    @Test
    fun `a card is the player's own and a reply speaks for somebody else`() {
        assertTrue(Intent.Play(Input.Choose(1, 0)).touches(asks(Presentation.REPLY)))
        assertFalse(Intent.Play(Input.Choose(2, 0)).touches(asks(Presentation.REPLY)))
    }

    @Test
    fun `every intent and input of the engine stands in one of the two lists`() {
        val listed = (touching + free).map { (it as? Intent.Play)?.input?.javaClass ?: it.javaClass }
        assertEquals(listed.size, listed.toSet().size)
        val known = leaves(Intent::class.java) + leaves(Input::class.java) - Intent.Play::class.java
        assertEquals(known.names(), listed.names())
    }

    private fun leaves(type: Class<*>): Set<Class<*>> =
        type.permittedSubclasses?.flatMap(::leaves)?.toSet() ?: setOf(type)

    private fun Iterable<Class<*>>.names() = map { it.name }.sorted()
}
