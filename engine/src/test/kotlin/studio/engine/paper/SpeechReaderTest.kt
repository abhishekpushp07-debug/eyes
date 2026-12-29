package studio.engine.paper

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.sitting.Room
import studio.engine.sitting.ash
import studio.engine.sitting.at
import studio.engine.sitting.line
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.Speech
import studio.script.model.story.Speeches
import studio.script.model.story.Statement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/** Four points and three breaths. Whoever speaks leaves something out. */
internal class SpeechReaderTest {
    private val paper = Statement.Paper(AssetId("closing"), "Closing words", ash, listOf("First sitting"))

    private fun told(
        words: String,
        time: String,
    ) = Op.Narrate(listOf(words), at(time))

    private fun point(
        label: String,
        vararg heard: String,
    ) = OptionDef(label, outcome = heard.map { told(it, "10:02") })

    private fun breath(vararg points: OptionDef) =
        InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Go on?", null, points.toList())

    private val wet = point(WET, "You: \"The book was wet.\" The chair looks up.", "Kit: \"Hm.\" You: \"Look at it.\"")
    private val key = point(KEY, "Nell shuts her eyes.")
    private val hatch = point(HATCH)
    private val price = point(PRICE)
    private val nothing = point("Say nothing", "It is so quiet that the lamp can be heard.")

    /** Each breath, then a line of the room. With [cut] the last breath never comes. */
    private fun room(
        vararg breaths: InteractionDef = Array(BREATHS) { breath(wet, key, hatch, price, nothing) },
        cut: Boolean = false,
        speech: (Speech) -> Speech = { it },
    ): Room {
        val spoken = breaths.indices.flatMap { listOf(Op.Ask(it), told("The chair writes ($it).", "10:03")) }
        val road = listOf(told("The chair nods.", "10:01")) + spoken
        val jump = if (cut) listOf(Op.Jump(road.size + ONE)) else emptyList()
        val ops =
            road.dropLast(TWO) + jump + road.takeLast(TWO) + told("All rise.", "10:04") + Op.Lock("End", true)
        val asks = ops.indices.filter { ops[it] is Op.Ask }
        val clock = { quiet: Int ->
            buildJsonObject {
                put("deadline", SECONDS)
                put("onTimeout", quiet)
            }
        }
        val notes = asks.zip(breaths).associate { (pc, ask) -> "choice.$pc" to clock(ask.options.indexOf(nothing)) }
        val written = speech(Speech("Closing words", asks.map(::line), paper))
        return Room(
            ops,
            breaths.toList(),
            notes + (Speeches.TABLE.name to Speeches.TABLE.encode(mapOf("closing" to written))),
        )
    }

    private fun Room.say(
        ask: Int,
        label: String,
    ) = play(Input.Choose(ask, pack.interactions[ask].options.indexOfFirst { it.label == label }))

    private fun Room.card(revealed: Int = world.seq): SpeechReader.Card? = SpeechReader().view(frame(revealed))

    private fun SpeechReader.Card.offered() = points.filter { it.option != null }.map { it.words }

    private fun Room.paper(revealed: Int = world.seq): WrittenPaper? = frame(revealed).speeches().singleOrNull()?.second

    private val all = listOf(WET, KEY, HATCH, PRICE)

    @Test
    fun whatIsSaidLeavesTheCardAndASilenceStandsWhereItWas() {
        val room = room()
        val before = assertNotNull(room.card())
        assertEquals(listOf(FIRST, BREATHS, SILENT), listOf(before.ask, before.breaths, before.silence))
        assertEquals(all, before.offered())
        room.say(FIRST, KEY)
        assertEquals(listOf(WET, HATCH, PRICE), assertNotNull(room.card()).offered())
        room.play(Input.Timeout(SECOND))
        val third = assertNotNull(room.card())
        assertEquals(listOf(KEY, null), third.said.toList())
        assertEquals(listOf(WET, HATCH, PRICE), third.offered())
        room.say(THIRD, WET)
        assertNull(room.card(), "nobody shows him what he left out")
    }

    @Test
    fun aPointIsTheOptionOfThisBreathWhereverTheWriterPutsIt() {
        val room = room(breath(nothing, wet, key, hatch), breath(hatch, key, nothing, wet), breath(nothing, wet))
        val options = { room.card()?.points?.associate { it.words to it.option } }
        assertEquals(mapOf(WET to ONE, KEY to TWO, HATCH to BREATHS), options())
        room.say(FIRST, WET)
        assertEquals(mapOf(KEY to ONE, HATCH to FIRST), options())
        assertEquals(TWO, room.card()?.silence)
    }

    /** The answer is his at once, the next breath only when the room has finished. */
    @Test
    fun betweenTwoBreathsTheFloorIsTheRooms() {
        val room = room()
        val shown = room.world.seq
        room.say(FIRST, KEY)
        val card = assertNotNull(room.card(shown))
        assertEquals(null to null, card.ask to card.silence)
        assertEquals(listOf(KEY), card.said.toList())
        assertEquals(listOf(WET, HATCH, PRICE), card.points.map { it.words }, "he can think ahead")
        assertEquals(emptyList(), card.offered())
        assertEquals(SECOND, room.card()?.ask)
    }

    @Test
    fun theCardKnowsNoPointBeforeItWasOffered() {
        val late = room(breath(wet, nothing), breath(wet, key, nothing), breath(price, nothing))
        assertEquals(listOf(WET), assertNotNull(late.card()).points.map { it.words })
        val shown = late.world.seq
        late.play(Input.Timeout(FIRST))
        assertEquals(listOf(WET), assertNotNull(late.card(shown)).points.map { it.words })
        assertEquals(listOf(WET, KEY), assertNotNull(late.card()).offered())
        late.play(Input.Timeout(SECOND))
        val last = assertNotNull(late.card())
        assertEquals(listOf(WET, KEY, PRICE), last.points.map { it.words })
        assertEquals(listOf(PRICE), last.offered(), "the first two can no longer be said")
    }

    /** The story may take the floor from him before his last breath. He learns it from the story and not from the card. */
    @Test
    fun aBreathThatNeverComesClosesTheCardWithTheLineAfterIt() {
        val room = room(cut = true)
        room.say(FIRST, KEY)
        val shown = room.world.seq
        room.say(SECOND, WET)
        val left =
            (shown..room.world.seq).associate {
                room.lastLine(it) to
                    room.card(it)?.points?.map { point -> point.words }
            }
        assertEquals(
            mapOf(
                "The chair writes (0)." to listOf(HATCH, PRICE),
                LAST to listOf(HATCH, PRICE),
                "All rise." to null,
            ),
            left.filterKeys { "Kit" !in it && "You" !in it },
        )
    }

    private fun Room.lastLine(seq: Int) =
        world.timelines.values
            .flatten()
            .filterIsInstance<Item.Narration>()
            .last { it.seq <= seq }
            .beats
            .last()

    @Test
    fun theSpeechIsAPaperWithHisOwnWordsWhenTheRoomHasAnswered() {
        val room = room()
        room.say(FIRST, WET)
        room.play(Input.Timeout(SECOND))
        assertNull(room.paper(), "he is still speaking")
        val shown = room.world.seq
        room.say(THIRD, KEY)
        assertNull(room.paper(shown), "the room has not answered yet")
        val paper = assertNotNull(room.paper())
        assertEquals(WrittenPaper.Kind.SPEECH to "Closing words", paper.kind to paper.title)
        assertEquals(
            listOf(null to "First sitting", ash to "The book was wet. Look at it.", ash to "", ash to KEY),
            paper.lines.map { it.by to it.text },
        )
        assertNull(room { it.copy(paper = null) }.also { it.sayAll() }.paper(), "the writer gave it no title")
    }

    private fun Room.sayAll() = listOf(WET, KEY, HATCH).forEachIndexed { ask, label -> say(ask, label) }

    /** Without the card the same questions come as they always did, and nobody stops him from saying a thing twice. */
    @Test
    fun atLevelZeroTheSameJournalIsTheSameSpeech() {
        val room = room()
        room.say(FIRST, KEY)
        room.say(SECOND, KEY)
        assertEquals(listOf(KEY, KEY), assertNotNull(room.card()).said.toList())
        room.say(THIRD, WET)
        val lines = assertNotNull(room.paper()).lines.map { it.text }
        room.rebuild()
        assertEquals(lines, room.paper()?.lines?.map { it.text })
    }

    @Test
    fun theSameFrameGivesTheSameCard() {
        val reader = SpeechReader()
        val frame = room().frame()
        assertSame(
            assertNotNull(reader.view(frame)),
            reader.view(frame.copy(director = frame.director.copy(locked = true))),
        )
    }

    private companion object {
        const val WET = "The wet book"
        const val KEY = "The second key"
        const val HATCH = "The hatch"
        const val PRICE = "The price"
        const val BREATHS = 3
        const val FIRST = 0
        const val SECOND = 1
        const val THIRD = 2
        const val SILENT = 4
        const val ONE = 1
        const val TWO = 2
        const val SECONDS = 9
        const val LAST = "The chair writes (1)."
    }
}
