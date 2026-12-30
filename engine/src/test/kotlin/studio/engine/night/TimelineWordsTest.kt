package studio.engine.night

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import studio.engine.query.Timelines
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Edit
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable
import studio.script.model.words.P67Words
import kotlin.test.assertEquals

/** Which words count as the writer's, and on whose line they stand. */
internal class TimelineWordsTest {
    @Test
    fun aMessageStandsOnTheLineThatTheWriterHasGivenItsSender() {
        val porch = TimelineTable.Lane(LaneId("porch"), contact = ContactId(NEIGHBOUR.value))
        evening(nightTable.copy(lanes = nightTable.lanes + porch)) { night ->
            night.keep(HOME)
            assertEquals("porch 21:00 home", night.lines())
        }
    }

    @Test
    fun allThatOnePersonSaysHangsOnOneThread() =
        evening(nightTable) { night ->
            night.goOn()
            for (words in listOf(HOME, "runs fast")) night.keep(words)
            assertEquals(listOf("Guard", "Neighbour"), night.board().lanes.map { it.name })
        }

    @Test
    fun aClockIsNotToldByAPartOfTheSentence() {
        val clocks = nightTable.clocks.map { it.copy(told = Target.Message(NEIGHBOUR, "clock runs fast")) }
        evening(nightTable.copy(clocks = clocks)) { night ->
            night.goOn()
            assertEquals(emptyList(), night.board().clocks)
        }
    }

    @Test
    fun theSameWordsInAnotherChatAreNotTheFact() {
        val stop = nightTable.facts.last().copy(source = Target.Message(HIDDEN, HOME))
        evening(nightTable.copy(facts = nightTable.facts + stop)) { night ->
            night.keep(HOME)
            assertEquals("neighbour 21:00 home", night.lines())
        }
    }

    /** The phone draws a photo and never writes the word, so the line has its caption alone. */
    @Test
    fun aPhotoSpeaksThroughItsCaption() {
        val fact = nightTable.facts.last().copy(source = Target.Message(NEIGHBOUR, HOME))
        val pack = nightPack(nightTable.copy(facts = nightTable.facts + fact))
        val ops = pack.ops.map { if ((it as? Op.Say)?.body == Body.Text(HOME)) it.copy(body = PHOTO) else it }
        val drawn = with(pack) { EpisodePack(header, ops, interactions, pages, pins, places, assets, direction) }
        Night(drawn).use { night ->
            val rows =
                night.frame.view
                    .items(OpContext.InThread(NEIGHBOUR))
            night.play(Input.SavePin(NEIGHBOUR, rows.first { (it as? Item.Bubble)?.body is Body.Media }.seq))
            assertEquals("desk 21:15 home", night.lines())
        }
    }

    /** He keeps what he reads. Later words are said later, and they do not take the first ones from him. */
    @Test
    fun aChangedMessageIsHeldAsItWasWhenHeKeptIt() {
        val pack = nightPack()
        val first = pack.ops.indexOfFirst { (it as? Op.Say)?.body == Body.Text(HOME) }
        val at = checkNotNull((pack.ops[first] as Op.Say).at) + FIVE_MINUTES
        val edit = Op.Sys(SysEvent(Edit.EDITED, mapOf("who" to "Neighbour", Edit.WORDS to LATE)), at)
        val ops = pack.ops.take(first.inc()) + edit + pack.ops.drop(first.inc())
        val changed = with(pack) { EpisodePack(header, ops, interactions, pages, pins, places, assets, direction) }
        Night(changed).use { night ->
            night.keep(HOME)
            assertEquals("neighbour 21:00 home", night.lines())
            val rows =
                night.frame.view
                    .items(OpContext.InThread(NEIGHBOUR))
            night.play(Input.SavePin(NEIGHBOUR, rows.single { it is Item.Pill }.seq))
            assertEquals("neighbour 21:00 home | neighbour 21:05 $LATE", night.lines())
        }
    }

    /** The file has a word of ours for a missed call, and dashes. The line says it as the paper does, in his language. */
    @Test
    fun aCallIsSaidInTheWordsOfHisPhone() {
        val out = """{"time":"20:40","text":"out","cells":["40200","0:41","Mill"]}"""
        val missed = """{"time":"21:15","text":"missed","cells":["40114","–","–"]}"""
        register(""""form":"calls","columns":["Number","Length","Tower"],"rows":[$out,$missed]""") { entry ->
            assertEquals("Missed · 40114", entry.text)
            assertEquals("छूटी · 40114", entry.text(hindi))
        }
    }

    /** He still has the list of last evening, and a row he kept says the same today. */
    @Test
    fun aListOfAnEarlierEveningIsReadAsOnItsOwn() =
        register(
            """"form":"calls","columns":["Number","Length","Tower"],"rows":[
                {"time":"20:40","text":"out","cells":["40112","0:41","–"]},
                {"time":"21:15","text":"missed","cells":["40114","–","–"]}]""",
            evening = FIRST.inc(),
        ) { entry -> assertEquals("Missed · 40114", entry.text) }

    /** At a gate somebody goes out. That is the guard's own word and no call, so it stays as he wrote it. */
    @Test
    fun aRegisterThatIsNoListOfCallsKeepsItsWords() =
        register(""""rows":[{"time":"20:40","text":"in"},{"time":"21:15","text":"out"}]""") { entry ->
            assertEquals(listOf("out", "out"), listOf(entry.text, entry.text(hindi)))
        }

    private fun register(
        fields: String,
        evening: Int = FIRST,
        test: (Timelines.Entry) -> Unit,
    ) {
        val list = Json.parseToJsonElement("{$fields}").jsonObject
        val pack =
            nightPack().run {
                val kept =
                    if (evening ==
                        FIRST
                    ) {
                        direction
                    } else {
                        direction.mapKeys { it.key.replace("log.", "log.s.$FIRST.") }
                    }
                val calls = kept.keys.single { it.startsWith("log.") }
                val today = header.copy(episode = evening)
                EpisodePack(today, ops, interactions, pages, pins, places, assets, kept + (calls to list), infoPages)
            }
        Night(pack).use { night ->
            night.keepRow()
            test(night.board().entries.single())
        }
    }

    private fun evening(
        table: TimelineTable,
        test: (Night) -> Unit,
    ) = Night(nightPack(table)).use(test)

    private companion object {
        const val HOME = "home"
        val hindi = Lexicon(mapOf(P67Words.CALL_MISSED to "छूटी", P67Words.CALL_OUT to "की"))
        const val LATE = "home by ten"
        const val FIVE_MINUTES = 5L
        const val FIRST = 1
        val PHOTO = Body.Media("photo", caption = HOME)
    }
}
