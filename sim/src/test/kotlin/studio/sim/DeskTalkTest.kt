package studio.sim

import org.junit.Test
import studio.engine.world.Carry
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class DeskTalkTest {
    private val desk = assertNotNull(SimStudio(Fixtures.repoRoot()).desk("mini", 1).getOrNull()).run

    @Test
    fun aChatShowsWhoSaidWhatAndTheQuestionThatIsOpen() {
        val talk = at("? CLOCK")
        assertEquals("Nell", talk.place)
        assertEquals("CLOCK · When did the slot print the slip?", talk.question)
        val said = talk.rows.filter { it.side != DeskSide.NOTE }.takeLast(3)
        assertEquals(
            listOf(
                DeskSide.YOU to "Did you see them?",
                DeskSide.THEM to "I saw a sleeve.",
                DeskSide.THEM to "Blue · like yours.",
            ),
            said.map { it.side to it.text },
        )
        assertTrue(said.all { it.time == "23:50" && it.name == null }, "Two people need no names")
        val notes = talk.rows.filter { it.side == DeskSide.NOTE }.map { it.text }
        assertTrue(
            notes.containsAll(listOf("Nell · online", "The dots come back.", "Nell · typing start", "Gate clock")),
            "$notes",
        )
    }

    @Test
    fun anotherPlaceStartsWithItsOwnRows() {
        val talk = at("? Show the link")
        assertEquals("+44 001", talk.place)
        assertEquals(listOf("Send me proof that this was a service return."), talk.rows.map { it.text })
    }

    /** Nothing waits inside the group of `mini`, so the episode is cut there and the player has a line to send. */
    @Test
    fun aGroupNamesTheOneWhoWrites() {
        val whole = LocalPacks.mini.first()
        val line = desk.script.indexOfFirst { it.startsWith("23:52 Kit") }.inc()
        val end =
            whole.sources.refs
                .indexOfLast { it.line == line }
                .inc()
        val player =
            LocalSimulation.mini.title.cast.contacts
                .first { it.kind == ContactKind.ME }
                .id
        val ops = whole.pack.ops.take(end) + Op.Say(player, Body.Text("Why?")) + Op.Lock("End", true)
        val refs = whole.sources.refs.take(end) + List(2) { SourceRef("cut.story", it.inc()) }
        val pack = EpisodePack(whole.pack.header, ops, whole.pack.interactions, pins = whole.pack.pins)
        val cut = DeskRun(LocalSimulation.mini.title, LoweredEpisode(pack, OpSourceMap(refs)), Carry(), desk.script)
        assertEquals(DeskRoad.THERE, cut.to(refs[end]))
        assertEquals("Night Desk", cut.talk.place)
        val said = cut.talk.rows.filter { it.side == DeskSide.THEM }
        assertEquals(
            listOf(Triple("Kit", "Nobody touch the return cart.", "23:52")),
            said.map {
                Triple(it.name, it.text, it.time)
            },
        )
    }

    /** What the phone shows once the line that begins so has played. */
    private fun at(start: String): DeskTalk {
        val line = desk.script.indexOfFirst { it.startsWith(start) }
        assertEquals(
            DeskRoad.THERE,
            desk.to(
                desk.frame.lines.now
                    .copy(line = line.inc()),
            ),
        )
        return desk.talk
    }
}
