package studio.surfaces

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmTable
import studio.script.model.story.WallTable
import studio.surfaces.film.FilmMemory
import studio.surfaces.film.FilmPages
import studio.surfaces.film.FilmPlugin
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What he has marked for a question, in a film and on a wall, when the settings or Android take the phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a made-up film and minutes of an invented wall.
internal class QuestionKeptTest {
    private val engine = FakeVideoEngine(SystemClock::uptimeMillis, 0)
    private var phone by mutableStateOf<PhoneInHand?>(PhoneInHand())
    private var memory: FilmMemory? = null

    @Test
    fun halfAStretchInAFilmWaitsForItsOtherEnd() {
        val ask = Asked("film(yard)", "How long?", right(Stretch(Yard.film.id, 70, 90)))
        asked(FilmTable(listOf(Yard.film)), listOf(ask)) { _, _ ->
            assertTrue(checkNotNull(strip().config[SemanticsActions.SetProgress].action)(77f))
            turn(2)
            press("From here")
            assertTrue(checkNotNull(strip().config[SemanticsActions.SetProgress].action)(90f))
            turn(2)
            val marked = state("From here")
            assertTrue(marked.isNotEmpty())
            for (ended in listOf(false, true, true)) {
                comesAgain(ended)
                val at = strip().config[SemanticsProperties.ProgressBarRangeInfo].current
                assertEquals(90f to marked, at to state("From here"), "ended: $ended")
            }
        }
    }

    /** Each time he sets the clock a little further. What stands there is the last of it and not the first. */
    @Test
    fun aWallKeepsItsClocksItsLineItsHoleAndTheCameraInFront() =
        asked(WallSample.films, walls, table) { _, _ ->
            tap(lane("Stairs").boundsInRoot.center)
            press("The next movement")
            for ((minutes, ended) in listOf(1 to false, 2 to true, 3 to true)) {
                minuteBack()
                val line = line()
                comesAgain(ended)
                assertEquals("$minutes min 00 s back" to "Stairs", clock() to front(), "ended: $ended")
                assertEquals(line, line(), "ended: $ended")
            }
            minuteBack()
            hole().activate()
            turn()
            for (ended in listOf(false, true)) {
                comesAgain(ended)
                assertEquals(true, hole().config[SemanticsProperties.Selected], "ended: $ended")
            }
        }

    /** The app was ended before the next question came. It is about the same wall, and the last one is about another. */
    @Test
    fun aClockThatWasSetRightStaysRightAtTheNextQuestionAboutThisWallAndNoOther() =
        asked(WallSample.films, walls, table) { session, settle ->
            repeat(4) { minuteBack() }
            tap(lane("Stairs").boundsInRoot.center)
            for ((question, clock) in listOf(4 to "Yard", 0 to "Yard").withIndex()) {
                comesAgain(ended = true) {
                    session.intent(Intent.Play(Input.Submit(question, gap.copy(lane = "north"))))
                    settle()
                }
                val set = if (clock.first == 0) "" else "${clock.first} min 00 s back"
                assertEquals(set to clock.second, clock() to front(), "after question $question")
            }
        }

    private fun FilmPhone.comesAgain(
        ended: Boolean,
        meanwhile: () -> Unit = {},
    ) {
        val next = checkNotNull(phone).next(ended)
        phone = null
        turn(2)
        meanwhile()
        phone = next
        turn(10)
    }

    private fun FilmPhone.strip() = nodes().single { SemanticsActions.SetProgress in it.config }

    private fun FilmPhone.press(label: String) = tap(nodes().single { it.said == label }.boundsInRoot.center)

    private fun FilmPhone.state(label: String) =
        nodes()
            .single { it.said == label }
            .config
            .getOrNull(SemanticsProperties.StateDescription)
            .orEmpty()

    private fun FilmPhone.lane(name: String) =
        nodes().single { it.config.getOrNull(SemanticsProperties.Selected) != null && name in it.said }

    private fun FilmPhone.clock() = lane("Gate").config.getOrNull(SemanticsProperties.StateDescription).orEmpty()

    private fun FilmPhone.front() =
        listOf("Yard", "Stairs", "Corridor", "Gate").single { lane(it).config[SemanticsProperties.Selected] }

    private fun FilmPhone.minuteBack() {
        val moves = lane("Gate").config[SemanticsActions.CustomActions]
        assertTrue(moves.single { it.label == "1 min 00 s back" }.action())
        turn()
    }

    private fun FilmPhone.hole() = nodes().single { "no camera has a picture" in it.said && it.clickable }

    /** Where the one line of the wall stands is only drawn. So it is read from what the wall says of itself. */
    private fun line() = checkNotNull(memory).save().last().toString()

    private fun asked(
        films: FilmTable,
        asks: List<Asked>,
        tables: Map<String, JsonObject> = emptyMap(),
        play: FilmPhone.(TitleSession, () -> Unit) -> Unit,
    ) = AskedTitle.session(films, asks, tables).use { time ->
        filmPhone(content = { phone?.Around { Question(time.director) } }) {
            play(time.director, time::advanceUntilIdle)
        }
    }

    /** Everything of it is as old as the phone. */
    @Composable
    private fun Question(session: TitleSession) {
        val pages =
            remember {
                val fresh = FilmMemory().also { memory = it }
                FilmPages(session, engine, fresh) { null }
            }
        val tool = remember { FilmPlugin(pages, nobody) }
        pages.Kept()
        val frame by session.state.collectAsState()
        frame.interaction?.let { tool.Surface(SurfaceRequest("film", it), quiet) }
    }

    private val quiet =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) = Unit

            override fun choose(optionIndex: Int) = Unit

            override fun dismiss() = Unit
        }

    private val nobody =
        object : SurfacePlugin {
            override val kind = "card"

            @Composable
            override fun Surface(
                request: SurfaceRequest,
                host: SurfaceHost<Target>,
            ) = error("the list was asked for")
        }

    private companion object {
        val north = WallSample.wrong().wall
        val gap = north.span.starts.let { SpanTarget(it + 15, it + 18, "north") }
        val walls =
            listOf(
                "north",
                "north",
                "south",
            ).map { Asked("wall($it)", "And here?", right(gap.copy(lane = it))) }
        val table = mapOf("walls" to WallTable.TABLE.encode(WallTable(listOf(north, north.copy(id = "south")))))

        fun right(answer: Target) = OptionDef("This", result = ChoiceResult.RIGHT, targets = listOf(answer))
    }
}
