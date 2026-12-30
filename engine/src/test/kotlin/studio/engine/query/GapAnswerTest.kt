package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.sample
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.sessionClock
import studio.kernel.AssetId
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A night book. The empty stretch lies between two lines that stand under each other. */
@Suppress("MagicNumber")
internal class GapAnswerTest {
    private val fixture = sample()
    private val header = fixture.second.header
    private val book = AssetId("night-book")
    private val night = listOf("22:00", "23:00", "00:00", "01:00", "01:00", "04:00")
    private val between = listOf("22:00" to "23:00", "23:00" to "00:00", "00:00" to "01:00", "01:00" to "04:00")
    private val none = { _: SessionState -> error("It is not counted either") }

    @Test
    fun everyTwoLinesUnderEachOtherAndOverMidnightToo() =
        play(ask(between)) { frame ->
            val gaps = assertNotNull(Ledgers.gaps(director, frame))
            assertEquals(book, gaps.paper)
            assertEquals<List<Target.Time>>(between.map(::stretch), gaps.between, "nothing between two lines of 01:00")
        }

    @Test
    fun eachOfThemIsItsOwnAnswer() {
        for ((option, pair) in between.withIndex()) {
            play(ask(between)) { frame ->
                assertTrue(Ledgers.name(director, frame, stretch(pair), none))
                advanceUntilIdle()
                val now = director.state.value
                val flags =
                    now.view.raw.flags
                        .filter { it.value.startsWith("WAY") }
                assertEquals(listOf(FlagId("WAY$option")), flags)
                assertNull(Ledgers.gaps(director, now), "it is answered")
            }
        }
    }

    /** Two hours around the right one would be the right one for the machine, because half of it fits. */
    @Test
    fun linesThatAreNotNeighboursAreRefused() =
        play(ask(between)) { frame ->
            for (pair in listOf("22:00" to "00:00", "23:00" to "01:00", "00:00" to "04:00", "23:00" to "22:00")) {
                assertFalse(Ledgers.name(director, frame, stretch(pair), none), "$pair")
            }
            for (pair in listOf("01:00" to "01:00", "02:00" to "03:00", "04:00" to "22:00")) {
                assertFalse(Ledgers.name(director, frame, stretch(pair), none), "$pair")
            }
            assertNotNull(Ledgers.gaps(director, director.state.value), "the question still stands")
        }

    @Test
    fun aStretchThatIsNoAnswerIsAMissAndTheQuestionStands() =
        play(ask(between.take(1))) { frame ->
            var missed = 0
            assertTrue(Ledgers.name(director, frame, stretch("01:00" to "04:00")) { missed++ })
            advanceUntilIdle()
            assertEquals(1, missed)
            assertNotNull(Ledgers.gaps(director, director.state.value))
        }

    /** The list of answers at the foot of the screen reads the same page. */
    @Test
    fun theListNamesTheHourOverMidnightAndNoHourThatIsNotThere() {
        play(ask(between + ("02:00" to "03:00") + ("04:00" to "22:00"))) { frame ->
            assertEquals(between.indices.toList(), director.localToolOptions(frame, 9, 0).map { it.index })
        }
        play(ask(listOf("23:00" to "01:00"))) { frame ->
            assertEquals(listOf(0), director.localToolOptions(frame, 9, 0).map { it.index }, "a longer one by name")
        }
    }

    /** Hours of two days, as on the label of a thing that went from hand to hand. */
    @Test
    fun aPaperMayBeLongerThanADay() {
        val label = listOf("09:00", "10:00", "08:00", "09:05")
        val pairs = label.zipWithNext()
        play(ask(pairs, rows = label)) { frame ->
            assertEquals<List<Target.Time>?>(pairs.map(::stretch), Ledgers.gaps(director, frame)?.between)
            assertEquals(pairs.indices.toList(), director.localToolOptions(frame, 9, 0).map { it.index })
        }
    }

    /** Hours are compared by how much of them fits, and the night does not stand beside them. */
    @Test
    fun onAPaperOfTwoNightsTheWrongNightIsAMiss() =
        play(ask(listOf("22:10" to "23:05"), rows = listOf("22:00", "23:00", "22:10", "23:05"))) { frame ->
            var missed = 0
            assertTrue(Ledgers.name(director, frame, stretch("22:00" to "23:00")) { missed++ })
            advanceUntilIdle()
            assertEquals(1, missed, "he has pointed at the night before")
            val still = director.state.value
            assertNotNull(Ledgers.gaps(director, still), "the question still stands")
            assertTrue(Ledgers.name(director, still, stretch("22:10" to "23:05"), none))
            advanceUntilIdle()
            assertNull(Ledgers.gaps(director, director.state.value), "it is answered")
        }

    /** One night has every hour once, so whoever points into the right stretch has found it. */
    @Test
    fun onAPaperOfOneNightAPartOfTheRightStretchIsRight() =
        play(ask(listOf("22:00" to "00:00"))) { frame ->
            assertTrue(Ledgers.name(director, frame, stretch("22:00" to "23:00"), none))
            advanceUntilIdle()
            assertNull(Ledgers.gaps(director, director.state.value), "it is answered")
        }

    @Test
    fun twoNightsWithNearlyTheSameHoursAreTwoAnswers() {
        val label = listOf("20:00", "08:00", "21:00", "09:30")
        val pairs = label.zipWithNext()
        for ((option, pair) in pairs.withIndex()) {
            play(ask(pairs, rows = label)) { frame ->
                assertTrue(Ledgers.name(director, frame, stretch(pair), none))
                advanceUntilIdle()
                val ways =
                    director.state.value.view.raw.flags
                        .filter { it.value.startsWith("WAY") }
                assertEquals(listOf(FlagId("WAY$option")), ways, "$pair")
            }
        }
    }

    @Test
    fun thePaperMayBeOfAnEarlierEpisode() {
        val before = header.episode - 1
        val today = ask(between)
        val kept = today.direction.mapKeys { (key) -> key.replace("log.", "log.${header.season.value}.$before.") }
        val pack = EpisodePack(header, today.ops, today.interactions, direction = kept)
        play(pack, episode = before) { frame ->
            assertEquals<List<Target.Time>?>(between.map(::stretch), Ledgers.gaps(director, frame)?.between)
            assertTrue(Ledgers.name(director, frame, stretch(between.last()), none))
            advanceUntilIdle()
            assertNull(Ledgers.gaps(director, director.state.value), "it is answered")
        }
    }

    @Test
    fun withoutThePaperOrTheQuestionThereIsNothingToPress() {
        val later = FileVisibility.Granted(PinId("later"), header.season)
        play(ask(between), later) { assertNull(Ledgers.gaps(director, it), "he has not got it yet") }
        play(ask(between, artifact = "log(day-book)")) { assertNull(Ledgers.gaps(director, it)) }
        play(ask(emptyList(), line = LogRowTarget(book, 2))) { assertNull(Ledgers.gaps(director, it), "a line") }
        play(ask(between, tool = "search")) { assertNull(Ledgers.gaps(director, it)) }
        play(ask(between), episode = 9) { assertNull(Ledgers.gaps(director, it), "a book of another episode") }
        play(ask(between, rows = listOf("22:00"))) { assertEquals(0, Ledgers.gaps(director, it)?.between?.size) }
    }

    private fun stretch(pair: Pair<String, String>) = Target.Time(clock(pair.first), clock(pair.second))

    private fun clock(raw: String): StoryClock = checkNotNull(StoryClock.parse(raw).getOrNull())

    private fun ask(
        answers: List<Pair<String, String>>,
        rows: List<String> = night,
        tool: String = "clock",
        artifact: String = "log(${book.value})",
        line: Target? = null,
    ): EpisodePack {
        val options =
            (answers.map(::stretch) + listOfNotNull(line)).mapIndexed { index, target ->
                OptionDef("Label $index", targets = listOf(target), flags = listOf(FlagId("WAY$index")))
            }
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "When?", null, options)
        val binding =
            buildJsonObject {
                put("artifact", artifact)
                put("optionPolicy", "always")
            }
        return EpisodePack(
            header,
            listOf(Op.Ask(0), Op.Lock("End", true)),
            listOf(question),
            direction = mapOf("choice.0" to binding, "log.desk" to page(rows)),
        )
    }

    private fun page(rows: List<String>): JsonObject {
        val lines =
            rows.map { hour ->
                buildJsonObject {
                    put("time", hour)
                    put("text", "Quiet")
                }
            }
        return JsonObject(mapOf("id" to JsonPrimitive("desk"), "rows" to JsonArray(lines)))
    }

    private fun play(
        pack: EpisodePack,
        visibility: FileVisibility = FileVisibility.Always,
        episode: Int = header.episode,
        look: SessionClock.(SessionState) -> Unit,
    ) {
        val origin = FileOrigin(header.season, episode)
        val details = FileDetails("box", "Night book", header.date)
        val paper = FileDef(book, details, FileContent.Log("desk", origin), visibility)
        val files = FileDirectory(listOf(FileFolder("box", "Box")), listOf(paper))
        (fixture.first.copy(files = files) to pack).sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.look(time.director.state.value)
        }
    }
}
