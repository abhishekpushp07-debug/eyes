package studio.surfaces

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.filmQuestion
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakePlayback
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Moment
import studio.script.model.ir.OptionDef
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmTable
import studio.script.model.story.FilmThing
import studio.script.model.story.ThingPlace
import studio.surfaces.film.FilmPlugin
import studio.surfaces.film.KeptLook
import studio.surfaces.film.kept
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/** A real session asks about a film that a message has shown, and the page is what a phone would open for it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a made-up film.
internal class FilmPluginTest {
    private val given = mutableListOf<Target>()
    private var misses = 0
    private var settle: () -> Unit = {}
    private var open by mutableStateOf(true)
    private val opened = mutableListOf<ClipPlayback>()
    private val shown = mutableSetOf<String>()
    private val engine = FakeVideoEngine(SystemClock::uptimeMillis, 0)

    private val host =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) {
                given += target
            }

            override fun choose(optionIndex: Int) = error("nobody chose")

            override fun dismiss() = error("nobody left")
        }

    private val list =
        object : SurfacePlugin {
            override val kind = "card"

            @Composable
            override fun Surface(
                request: SurfaceRequest,
                host: SurfaceHost<Target>,
            ) = Text(LIST)
        }

    /** Remembers what was opened. */
    private inner class Watched : VideoEngine by engine {
        override fun open(
            clip: ClipRef,
            role: ClipRole,
        ) = engine.open(clip, role).also(opened::add)
    }

    private val van =
        Asked(
            "film(yard)",
            "When does the van come?",
            OptionDef(
                "As it stands there",
                result = ChoiceResult.RIGHT,
                targets = listOf(Moment(Yard.film.id, 70, 10)),
            ),
            OptionDef("Later", result = ChoiceResult.WRONG, targets = listOf(Moment(Yard.film.id, 200, 10))),
        )

    private fun asked(
        vararg asks: Asked = arrayOf(van),
        table: FilmTable = FilmTable(listOf(Yard.film)),
        play: FilmPhone.(TitleSession) -> Unit,
    ) = AskedTitle.session(table, asks.toList()).use { time ->
        val session = time.director
        settle = time::advanceUntilIdle
        val plugin =
            FilmPlugin(session, Watched(), list) { name -> Yard.pictures.of(AssetId(name)).also { shown += name } }
        filmPhone(content = {
            val frame by session.state.collectAsState()
            val question = remember { mutableStateOf(checkNotNull(frame.interaction)) }
            frame.interaction?.let { question.value = it }
            CompositionLocalProvider(LocalAnswerMiss provides { misses++ }) {
                if (open) plugin.Surface(SurfaceRequest(plugin.kind, question.value), host)
            }
        }) { play(session) }
    }

    private fun FilmPhone.answer(
        session: TitleSession,
        question: Int,
        target: Target,
    ) {
        session.intent(Intent.Play(Input.Submit(question, target)))
        settle()
        turn(3)
    }

    private fun FilmPhone.hold(label: String) {
        val at = nodes().single { it.said == label }.boundsInRoot.center
        touch(MotionEvent.ACTION_DOWN, at.x, at.y)
        turn(60)
        touch(MotionEvent.ACTION_UP, at.x, at.y)
        turn()
    }

    private fun FilmPhone.says(words: String) = nodes().any { words in it.said }

    @Test
    fun aWrongMomentLeavesThePageAsItIsAndTheRightOneIsHandedOn() =
        asked {
            assertTrue(says("When does the van come?"))
            opened.single().seekTo(100)
            turn(3)
            hold(MOMENT)
            assertEquals(1 to emptyList<Target>(), misses to given)
            assertEquals(100, opened.single().frame())
            opened.single().seekTo(63)
            turn(3)
            hold(MOMENT)
            assertEquals(1 to listOf<Target>(Moment(Yard.film.id, 63)), misses to given)
        }

    @Test
    fun thePageStaysWhileTheAnswerIsOnItsWay() =
        asked { session ->
            answer(session, 0, Moment(Yard.film.id, 63))
            assertNull(session.filmQuestion(session.state.value))
            assertTrue(says("When does the van come?") && says(MOMENT))
            assertEquals(1, opened.size)
        }

    @Test
    fun aVisitToTheConversationClosesTheFilmAndBringsItBackWhereItWas() =
        asked {
            opened.single().seekTo(77)
            opened.single().play()
            turn(30)
            open = false
            turn(3)
            assertNull(nodes().firstOrNull { it.said == MOMENT })
            open = true
            turn(3)
            assertEquals(2, opened.size)
            val frame = opened.last().frame()
            assertTrue("$frame", frame in 87..90)
            assertEquals(PlaybackState.Paused(frame), opened.last().state.value)
            assertNotNull(nodes().single { it.said == MOMENT })
        }

    @Test
    fun twoTakesAreOpenedTogetherAndClosedTogether() =
        asked(van.about("film(yard,yard-two)"), table = FilmTable(listOf(Yard.film, Yard.second))) {
            assertEquals(2, opened.size)
            assertTrue("$shown", shown.containsAll(listOf("yard-strip", "yard-two-strip")))
            opened.first().seekTo(63)
            turn(3)
            assertEquals(listOf(63, 126), opened.map { it.frame() })
            hold(MOMENT)
            assertEquals(listOf<Target>(Moment(Yard.film.id, 63)), given)
            open = false
            turn(3)
            assertEquals(listOf(null, null), listOf(ClipRole.MAIN, ClipRole.SECOND).map(engine::at))
        }

    @Test
    fun aSecondQuestionAboutTheSameFilmBeginsWithoutTheMarksOfTheFirst() {
        val cart = OptionDef("The cart", result = ChoiceResult.RIGHT, targets = listOf(RegionAt(film.id, 60, "cart")))
        val asks = listOf("What stands there?", "What is moved?").map { Asked("film(yard)", it, cart) }
        asked(*asks.toTypedArray(), table = FilmTable(listOf(film))) { session ->
            opened.single().seekTo(60)
            turn(3)
            val picture = nodes().first { it.clickable }.boundsInRoot
            tap(picture.center)
            assertTrue(says(GIVE))
            answer(session, 0, cart.targets.single())
            assertTrue(says("What is moved?"))
            assertEquals("the film stays where it is", listOf(60), opened.map { it.frame() })
            assertFalse("he has not touched anything yet", says(GIVE))
        }
    }

    @Test
    fun aQuestionAboutAnotherFilmClosesThisOneAndShowsThat() {
        val start = OptionDef("At once", result = ChoiceResult.RIGHT, targets = listOf(Moment(Yard.second.id, 0)))
        val later = Asked("film(yard-two)", "And here?", start)
        asked(van, later, table = FilmTable(listOf(Yard.film, Yard.second))) { session ->
            opened.single().seekTo(63)
            turn(3)
            answer(session, 0, Moment(Yard.film.id, 63))
            assertTrue(says("And here?"))
            assertEquals(2, opened.size)
            assertEquals(opened.last(), engine.at(ClipRole.MAIN))
            hold(MOMENT)
            assertEquals(Yard.second.id, (given.single() as Moment).clip)
        }
    }

    @Test
    fun allItsStillsAreAskedForTheSharpOnesToo() =
        asked { assertEquals(setOf("yard-poster", "yard-strip", "yard-close"), shown) }

    @Test
    fun whatWasKeptIsDrawnOnlyFromWhatHasCome() =
        asked { session ->
            val now = session.state.value
            val yard = Yard.film.id
            assertTrue(now.kept(Moment(yard, 239)) is KeptLook.Frame)
            assertTrue(now.kept(Stretch(yard, 60, 239)) is KeptLook.Part)
            val strange =
                listOf(
                    Moment(yard, 240),
                    Stretch(yard, 60, 240),
                    Moment(Yard.second.id, 5),
                    Stretch(Yard.second.id, 5, 9),
                    SpanTarget(StoryInstant(0), StoryInstant(5), "north"),
                    SpanTarget(StoryInstant(0), StoryInstant(5)),
                )
            assertEquals(strange.map { null }, strange.map(now::kept))
        }

    @Test
    fun aFilmThatCannotBeShownAsksWithItsList() {
        val broken = Yard.film.copy(size = Yard.film.size.copy(fps = 0))
        asked(table = FilmTable(listOf(broken))) { assertTrue(says(LIST)) }
        asked(van.about("film(nobody)")) { assertTrue(says(LIST)) }
        assertEquals(emptyList<Target>(), given)
    }

    /** The card has no list before his third miss, and on an empty page nobody can miss. So he answers in the stills. */
    @Test
    fun aFilmWhoseFileCannotBeReadIsAnsweredInItsStills() =
        asked {
            opened.single().seekTo(63)
            turn(3)
            (opened.single() as FakePlayback).fail("NO_FILE")
            turn(3)
            assertFalse(says(LIST))
            assertTrue(says("When does the van come?") && says(NOT_RUN))
            press("One frame on")
            hold(MOMENT)
            assertEquals(listOf<Target>(Moment(Yard.film.id, 64)), given)
            press("Try the film again")
            assertEquals(2, opened.size)
            assertEquals(64, opened.last().frame())
        }

    /** The second take shows nothing of its own then. Beside a film that runs he would take that for the answer. */
    @Test
    fun whenOneOfTwoTakesCannotBeReadBothGoOnInTheirStills() =
        asked(van.about("film(yard,yard-two)"), table = FilmTable(listOf(Yard.film, Yard.second))) {
            opened.first().seekTo(63)
            press("Play")
            (opened.last() as FakePlayback).fail("NO_FILE")
            turn(3)
            assertTrue(says(NOT_RUN))
            assertTrue("it runs on unseen", opened.first().state.value is PlaybackState.Paused)
            press("Pause")
            hold(MOMENT)
            val given = given.single() as Moment
            assertTrue("$given", given.clip == Yard.film.id && given.frame in 64..80)
        }

    private fun FilmPhone.press(label: String) {
        tap(nodes().first { it.clickable && label in listOf(it.said, it.label) }.boundsInRoot.center)
        turn(3)
    }

    private val film =
        Yard.film.copy(
            things =
                listOf(
                    FilmThing("cart", "The cart", listOf(0, 239).map { ThingPlace(it, listOf(0.3, 0.3, 0.4, 0.4)) }),
                ),
        )

    private fun Asked.about(artifact: String) = Asked(artifact, prompt, *options)

    private companion object {
        const val GIVE = "This is my answer"
        const val MOMENT = "This moment"
        const val LIST = "the options as a list"
        const val NOT_RUN = "The film did not run."
    }
}
