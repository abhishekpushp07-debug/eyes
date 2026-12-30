package studio.engine.paper

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.sitting.Room
import studio.engine.sitting.ash
import studio.engine.sitting.desk
import studio.engine.sitting.enter
import studio.engine.sitting.line
import studio.engine.sitting.nell
import studio.engine.sitting.says
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.Speech
import studio.script.model.story.Speeches
import studio.script.model.story.Statement
import kotlin.test.Test
import kotlin.test.assertEquals

/** A speech of two breaths in which the room may send a point back, and a phone that is put away after every word. */
internal class SpeechReopenedTest {
    private fun point(
        label: String,
        result: ChoiceResult,
    ) = OptionDef(label, result = result, outcome = listOf(says(ash, "$label."), says(nell, "$label? Hm.")))

    private val points = listOf(WET, KEY, HATCH, PRICE)

    private fun breath(sentBack: String) =
        InteractionDef(
            Presentation.CARD,
            null,
            Resolution.RETRY,
            "Go on?",
            null,
            points.map { point(it, if (it == sentBack) ChoiceResult.WRONG else ChoiceResult.RIGHT) } +
                OptionDef("Say nothing", result = ChoiceResult.RIGHT),
        )

    private val ops =
        listOf(
            enter(desk),
            says(nell, "Begin."),
            Op.Ask(FIRST),
            says(nell, "And then?"),
            Op.Ask(SECOND),
            says(nell, "Well."),
            Op.Ask(SECOND.inc()),
            Op.Lock("End", true),
        )
    private val asked = listOf(FIRST, SECOND).map { ops.indexOf(Op.Ask(it)) }
    private val room =
        Room(
            ops,
            listOf(breath(sentBack = KEY), breath(sentBack = HATCH), breath(sentBack = KEY)),
            asked.associate { "choice.$it" to buildJsonObject { put("onTimeout", SILENCE) } } +
                (
                    Speeches.TABLE.name to
                        Speeches.TABLE.encode(
                            mapOf(
                                "closing" to
                                    Speech(
                                        "Closing words",
                                        asked.map(::line),
                                        Statement.Paper(AssetId("closing"), "Closing words", ash),
                                    ),
                            ),
                        )
                ),
        )

    /** Something else asked in the middle of it may be answered when the speech is long over. The paper lies there all the time. */
    @Test
    fun aPaperOnceThereIsNotTakenAwayByALateAnswer() {
        val found = OptionDef("Found", outcome = listOf(says(nell, "So that is where it was.")))
        val breath = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Go on?", null, listOf(OptionDef(KEY)))
        val aside = InteractionDef(Presentation.CARD, null, Resolution.OPTIONAL, "Where?", null, listOf(found))
        val ops =
            listOf(enter(desk), says(nell, "Begin."), Op.Ask(FIRST), Op.Ask(ASIDE), Op.Ask(SECOND)) +
                listOf(says(nell, "Well."), Op.Ask(LATER), Op.Lock("End", true))
        val sheet = Statement.Paper(AssetId("closing"), "Closing words", ash)
        val speech = Speech("Closing words", listOf(FIRST, SECOND).map { line(ops.indexOf(Op.Ask(it))) }, sheet)
        val table = Speeches.TABLE.name to Speeches.TABLE.encode(mapOf("closing" to speech))
        val evening = Room(ops, listOf(breath, breath, aside, breath), mapOf(table))
        for (ask in listOf(FIRST, SECOND)) evening.play(Input.Choose(ask, FIRST))
        val over = evening.world.seq
        evening.play(Input.Choose(ASIDE, FIRST))
        val sheets = (over..evening.world.seq).map { evening.frame(it).speeches().size }
        assertEquals(List(sheets.size) { ONCE }, sheets)
    }

    private fun say(
        ask: Int,
        point: String,
    ) = Input.Choose(ask, points.indexOf(point))

    private val packs = SamplePacks { _, _ -> room.title to room.pack.withHashes() }

    /** Everything he can see of the speech, and every word that has been said in the chat. */
    private fun TitleSession.facts(): List<Any?> {
        val frame = state.value
        val card = SpeechReader().view(frame)
        val rows = frame.view.items(OpContext.InThread(desk)).filterIsInstance<Item.Bubble>()
        return listOf(
            frame.interaction?.index,
            card?.ask,
            card?.said?.toList(),
            card?.points?.map { it.words to it.option },
            WrittenPapers(this).now(frame).map { paper -> paper.lines.map { it.text to it.at } },
            rows.map { (it.body as? Body.Text)?.text },
        )
    }

    private fun SaveRig.tell(
        session: TitleSession,
        vararg intents: Intent,
    ) {
        for (intent in intents) session.intent(intent)
        time.advanceUntilIdle()
    }

    @Test
    fun aPhonePutAwayAfterEveryWordLosesNoneAndSaysNoneTwice() =
        SaveRig(AtomicStore(MemoryFileSpace()), source = packs).use { rig ->
            var session = rig.open()
            rig.tell(session, Intent.Unlock(), Intent.SetPace(Pace.INSTANT), Intent.Focus(OpContext.InThread(desk)))
            for (input in listOf(
                say(FIRST, KEY),
                Input.Choose(FIRST, SILENCE),
                say(SECOND, HATCH),
                say(SECOND, WET),
            )) {
                rig.tell(session, Intent.Play(input))
                val left = session.facts()
                rig.close(session)
                session = rig.open()
                assertEquals(left, session.facts(), "after $input")
                rig.tell(session, Intent.Unlock(), Intent.Resume, Intent.Focus(OpContext.InThread(desk)))
                assertEquals(left, session.facts(), "after $input, with the phone in his hand")
            }
            val said = WrittenPapers(session).now(session.state.value).single().lines
            assertEquals(listOf("$KEY.", "", "$HATCH.", "$WET."), said.map { it.text })
            rig.close(session)
        }

    private companion object {
        const val WET = "The wet book"
        const val KEY = "The second key"
        const val HATCH = "The hatch"
        const val PRICE = "The price"
        const val FIRST = 0
        const val SECOND = 1
        const val SILENCE = 4
        const val ASIDE = 2
        const val LATER = 3
        const val ONCE = 1
    }
}
