package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.SessionClock
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.sample
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.FlagId
import studio.kernel.StoryClock
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A round goes the same way every night and never to the minute, so on a book of several nights every hour has a twin. */
@Suppress("MagicNumber")
internal class GapNightsTest {
    private val fixture = sample()
    private val header = fixture.second.header
    private val answer = "22:10" to "23:05"
    private val threeNights = listOf("22:00", "23:00", "22:10", "23:05", "22:05", "23:10")

    @Test
    fun ofThreeNightsOnlyTheOneThatWasAskedAboutIsTaken() =
        play(ask(threeNights, answer)) {
            val before = director.state.value.view.raw
            misses("22:00" to "23:00")
            misses("22:05" to "23:10")
            assertEquals(before, director.state.value.view.raw, "the story has heard of none")
            takes(answer)
            assertNull(Ledgers.gaps(director, director.state.value), "it is answered")
        }

    /** What was wrong once is gone from the question. The night beside it is still no answer, and the right one still is. */
    @Test
    fun afterAWrongAnswerTheOtherNightIsAMissAndTheRightOneIsTaken() {
        val right = "03:10" to "05:00"
        val rows = listOf("22:00", "23:00", "03:00", "22:10", "23:05", "03:10", "05:00")
        play(ask(rows, answer, right, wrong = 0)) {
            takes(answer)
            assertEquals(
                listOf("WAY0"),
                director.state.value.view.raw
                    .ways(),
            )
            misses("22:00" to "23:00")
            takes(right)
            assertEquals(
                listOf("WAY0", "WAY1"),
                director.state.value.view.raw
                    .ways(),
            )
            assertNull(Ledgers.gaps(director, director.state.value), "it is answered")
        }
    }

    /** Somebody walked between the same two hours of the next night. Each half of it fits the answer and is none. */
    @Test
    fun theSameHoursWithALineBetweenThemAreNoAnswer() =
        play(ask(listOf("22:00", "23:00", "22:00", "22:30", "23:00"), "22:00" to "23:00")) {
            misses("22:00" to "22:30")
            misses("22:30" to "23:00")
            misses("23:00" to "22:00")
            takes("22:00" to "23:00")
            assertEquals(
                listOf("WAY0"),
                director.state.value.view.raw
                    .ways(),
            )
        }

    /** Two who sign in one minute sign on one night, and each midnight that a book runs past counts. */
    @Test
    fun onlyAnHourThatGoesBackIsAnotherNight() {
        val hours = listOf("22:00", "22:00", "23:00", "23:00", "00:00", "00:00", "22:00", "04:00", "03:00")
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 1, 2, 3), Ledgers.nights(hours.map(::clock)))
        assertEquals(emptyList(), Ledgers.nights(emptyList()))
    }

    /** Both books are called the same. The one of the evening before has two nights, and today's has one. */
    @Test
    fun aRegisterOfTheSameNameOfAnotherEveningIsAnotherPaper() {
        val before = header.episode - 1
        val today = ask(answer.toList(), answer)
        val old = "log.${header.season.value}.$before.desk" to page(listOf("22:00", "23:00") + answer.toList())
        val pack = EpisodePack(header, today.ops, today.interactions, direction = today.direction + old)
        play(pack) { assertEquals(1, Ledgers.gaps(director, director.state.value)?.between?.size) }
        play(pack, episode = before) {
            assertEquals(3, Ledgers.gaps(director, director.state.value)?.between?.size)
            misses("22:00" to "23:00")
            takes(answer)
        }
    }

    /** When it was accepted a near hour was enough. A save says so with the option, one of an early format only with the hour. */
    @Test
    fun aSaveWhoseAnswerLiesOnTheWrongNightOpensAsItWas() {
        val pack = ask(threeNights, answer)
        for (option in listOf(0, null)) {
            assertEquals(listOf("WAY0"), replayed(pack, "22:00" to "23:00", option), "option $option")
        }
    }

    /** Of two answers that fit the first one counted, and the rest of his evening stands on it. */
    @Test
    fun aSaveOfAnEarlyFormatKeepsTheAnswerThatItHad() {
        val pack = ask(listOf("22:00", "23:00", "00:00", "01:00"), "22:00" to "01:00", "23:00" to "00:00")
        assertEquals(listOf("WAY0"), replayed(pack, "23:00" to "00:00", option = null))
    }

    private fun replayed(
        pack: EpisodePack,
        pair: Pair<String, String>,
        option: Int?,
    ): List<String> {
        val journal = Journal(persistentListOf(Input.Submit(0, stretch(pair), option = option)))
        val end = Replayer.replay(pack, World.start(fixture.first, pack), journal)
        assertIs<ReplayResult.Finished>(end)
        return end.step.world.ways()
    }

    private fun World.ways(): List<String> = flags.map(FlagId::value).filter { it.startsWith("WAY") }.sorted()

    private fun SessionClock.misses(pair: Pair<String, String>) {
        var missed = 0
        assertTrue(Ledgers.name(director, director.state.value, stretch(pair)) { missed++ }, "$pair")
        advanceUntilIdle()
        assertEquals(1, missed, "$pair")
        assertNotNull(Ledgers.gaps(director, director.state.value), "the question still stands")
    }

    private fun SessionClock.takes(pair: Pair<String, String>) {
        assertTrue(Ledgers.name(director, director.state.value, stretch(pair)) { error("$pair is an answer") }, "$pair")
        advanceUntilIdle()
    }

    private fun stretch(pair: Pair<String, String>) = Target.Time(clock(pair.first), clock(pair.second))

    private fun clock(raw: String): StoryClock = checkNotNull(StoryClock.parse(raw).getOrNull())

    private fun ask(
        rows: List<String>,
        vararg answers: Pair<String, String>,
        wrong: Int? = null,
    ): EpisodePack {
        val options =
            answers.mapIndexed { index, pair ->
                val result = if (index == wrong) ChoiceResult.WRONG else ChoiceResult.RIGHT
                val flags = listOf(FlagId("WAY$index"))
                OptionDef("Label $index", null, result, targets = listOf(stretch(pair)), flags = flags)
            }
        val resolve = if (wrong == null) Resolution.COMMIT else Resolution.RETRY
        val question = InteractionDef(Presentation.TOOL, "clock", resolve, "When?", null, options)
        val binding = JsonObject(mapOf("artifact" to JsonPrimitive("log(night-book)")))
        val direction = mapOf("choice.0" to binding, "log.desk" to page(rows))
        return EpisodePack(header, listOf(Op.Ask(0), Op.Lock("End", true)), listOf(question), direction = direction)
    }

    private fun page(rows: List<String>): JsonObject {
        val lines = rows.map { JsonObject(mapOf("time" to JsonPrimitive(it), "text" to JsonPrimitive("Quiet"))) }
        return JsonObject(mapOf("id" to JsonPrimitive("desk"), "rows" to JsonArray(lines)))
    }

    private fun play(
        pack: EpisodePack,
        episode: Int = header.episode,
        look: SessionClock.() -> Unit,
    ) {
        val details = FileDetails("box", "Night book", header.date)
        val book = FileContent.Log("desk", FileOrigin(header.season, episode))
        val paper = FileDef(AssetId("night-book"), details, book, FileVisibility.Always)
        val files = FileDirectory(listOf(FileFolder("box", "Box")), listOf(paper))
        (fixture.first.copy(files = files) to pack).sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.look()
        }
    }
}
