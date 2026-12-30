package studio.surfaces.grounds

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Cases
import studio.engine.vm.Input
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
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.TitlePictures
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** He kept a message, then its writer changed it, and he kept it again. The case turns on what it said first. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CaseKeptTest {
    private val lexicon = Words.of("en")

    @Test
    fun bothWordingsLieInHisHandAndTheOneHeTookFirstHolds() =
        ToolSession(::changed).use { phone ->
            val room = phone.pack.ops.firstNotNullOf { (it as? Op.Enter)?.context as? OpContext.InThread }
            for (row in listOf(FIRST, FIRST.inc())) phone.play(Input.SavePin(room.id, row))
            val listener = assertNotNull(Cases.board(phone.state)).listener
            val table = TablePhone(TitlePictures(phone.title, null), {}) { _, _ -> }
            val host = SpokenTarget()
            val plugin = CasePlugin(phone.session, phone.pack, table, host)
            val asked = assertNotNull(phone.state.interaction)
            spokenScreen({
                phone.session.state.collectAsState()
                CompositionLocalProvider(LocalStudioLexicon provides lexicon) {
                    plugin.Surface(SurfaceRequest(plugin.kind, asked), host)
                }
            }) {
                pick(lexicon.text(P72Words.LAY))
                assertEquals(listOf(OLD, NEW), papers())
                nodes().first { it.clickable && OLD in it.label }.activate()
                pick(lexicon.text(P72Words.SAY, "name" to listener))
                repeat(2) {
                    advance(THINKS)
                    phone.time.advanceUntilIdle()
                }
                assertNull(phone.state.interaction, "his paper holds")
            }
        }

    private fun SpokenScreen.papers() =
        nodes().filter { it.clickable }.mapNotNull { node -> listOf(OLD, NEW).find { it in node.label } }

    private fun changed(source: EpisodePack): EpisodePack {
        val room = source.ops.filterIsInstance<Op.Enter>().first { it.context is OpContext.InThread }
        val said = Op.Say(source.ops.firstNotNullOf { (it as? Op.Say)?.from }, Body.Text(OLD))
        val change = Op.Sys(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to NEW)))
        val wanted = Target.Message((room.context as OpContext.InThread).id, OLD)
        val option = OptionDef("It", targets = listOf(Grounds(listOf(SetOf(setOf(wanted))))))
        val case = InteractionDef(Presentation.TOOL, Cases.KIND, Resolution.RETRY, "It was so.", null, listOf(option))
        val lines = listOf(FIRST.inc(), FIRST).map { StoryLine(source.header.season, source.header.episode, it) }
        val edits = EditTable.TABLE.name to EditTable.TABLE.encode(EditTable(listOf(Edit(lines.first(), lines.last()))))
        val ops = listOf(room, said, change, Op.Ask(0), Op.Lock("End", true))
        val asked = "choice.${ops.indexOfFirst { it is Op.Ask }}" to JsonObject(emptyMap())
        return EpisodePack(source.header, ops, listOf(case), direction = mapOf(edits, asked)).withHashes()
    }

    private companion object {
        const val FIRST = 1
        const val OLD = "Bring the lamp."
        const val NEW = "Bring the rope."
        const val THINKS = 800L
    }
}
