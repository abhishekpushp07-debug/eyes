package studio.surfaces.grounds

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Cases
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.StoryLine
import studio.script.model.words.P72Words
import studio.surfaces.SpokenScreen
import studio.surfaces.SpokenTarget
import studio.surfaces.ToolSession
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.plugin.ArgumentOffers
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.TitlePictures
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The case stays open while the story goes on, and the writer of a message changes it while it lies on his table. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CaseChangedTest {
    private val lexicon = Words.of("en")

    /** He comes back to the table without leaving the evening. The paper that he laid lies there and says what it says now. */
    @Test
    fun aMessageThatIsChangedLiesThereWithItsNewWords() = assertEquals(listOf(OLD, NEW), onTheTable(again = false))

    /** The same when the settings took the phone away, and the table comes back from the save. */
    @Test
    fun aMessageThatIsChangedComesBackFromTheSaveWithItsNewWords() =
        assertEquals(listOf(OLD, NEW), onTheTable(again = true))

    /** What lies there before the change and after it. */
    private fun onTheTable(again: Boolean): List<String?> {
        val me = ToolSession().use { it.step.world.player }
        val seen = mutableListOf<String?>()
        ToolSession({ changed(it, me) }).use { phone ->
            val room = phone.pack.ops.firstNotNullOf { (it as? Op.Enter)?.context as? OpContext.InThread }
            val table = TablePhone(TitlePictures(phone.title, null), {}) { _, _ -> }
            val host = SpokenTarget()
            val fresh = { CasePlugin(phone.session, phone.pack, table, host) }
            val plugin = mutableStateOf(fresh())
            val rows = Rows()
            spokenScreen({
                val frame =
                    phone.session.state
                        .collectAsState()
                        .value
                CompositionLocalProvider(LocalStudioLexicon provides lexicon, LocalArgumentLinks provides rows) {
                    frame.interaction?.let { plugin.value.Surface(SurfaceRequest(plugin.value.kind, it), host) }
                }
            }) {
                pick(lexicon.text(P72Words.LAY))
                nodes()
                assertTrue(
                    assertNotNull(rows.bring)(Target.Message(room.id, OLD, FIRST)),
                    "he fetches it from the chat",
                )
                seen += paper()
                phone.play(Input.Send)
                assertNotNull(Cases.board(phone.state), "the case is still open")
                if (again) plugin.value = fresh()
                seen += paper()
            }
        }
        return seen
    }

    private fun SpokenScreen.paper(): String? =
        nodes().firstNotNullOfOrNull { node -> listOf(OLD, NEW).find { it in node.label || it in node.description } }

    /** Stands for the messages of the phone. */
    private class Rows : ArgumentOffers {
        var bring: ((Target) -> Boolean)? = null

        override fun offer(target: Target) = null

        override fun find(
            frame: SessionState,
            attach: (Target) -> Boolean,
        ): AutoCloseable {
            bring = attach
            return AutoCloseable { if (bring === attach) bring = null }
        }
    }

    /** Behind his own next line the message is changed. The case waits for papers that nobody has. */
    private fun changed(
        source: EpisodePack,
        me: ContactId,
    ): EpisodePack {
        val room = source.ops.filterIsInstance<Op.Enter>().first { it.context is OpContext.InThread }
        val they = source.ops.firstNotNullOf { op -> (op as? Op.Say)?.from?.takeIf { it != me } }
        val change = Op.Sys(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to NEW)))
        val wanted = Target.Message((room.context as OpContext.InThread).id, "Never said.")
        val option = OptionDef("It", targets = listOf(Grounds(listOf(SetOf(setOf(wanted))))))
        val case =
            InteractionDef(Presentation.TOOL, Cases.KIND, Resolution.OPTIONAL, "It was so.", null, listOf(option))
        val ops =
            listOf(room, Op.Say(they, Body.Text(OLD)), Op.Ask(0), Op.Say(me, Body.Text("Wait."))) + change +
                listOf(Op.Say(they, Body.Text("Well?")), Op.Say(me, Body.Text("Now."))) + Op.Lock("End", true)
        val lines =
            listOf(ops.indexOf(change), FIRST).map { StoryLine(source.header.season, source.header.episode, it) }
        val edits = EditTable.TABLE.name to EditTable.TABLE.encode(EditTable(listOf(Edit(lines.first(), lines.last()))))
        val asked = "choice.${ops.indexOf(Op.Ask(0))}" to JsonObject(emptyMap())
        return EpisodePack(source.header, ops, listOf(case), direction = mapOf(edits, asked)).withHashes()
    }

    private companion object {
        const val FIRST = 1
        const val OLD = "Bring the lamp."
        const val NEW = "Bring the rope."
    }
}
