package studio.surfaces

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.InteractionView
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Moment
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.story.FilmTable
import studio.surfaces.film.FilmMemory
import studio.surfaces.film.FilmPages
import studio.surfaces.film.FilmPlugin
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/** One film, the message that brought it and the question about it. Both pages have one player and one memory. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a made-up film.
internal class FilmPagesTest {
    private val engine = FakeVideoEngine(SystemClock::uptimeMillis, 0)
    private val memory = FilmMemory()
    private val thread = ThreadId("nia")
    private var open by mutableStateOf(false)
    private var asked by mutableStateOf(true)
    private var tool by mutableStateOf(false)
    private var phone by mutableIntStateOf(0)
    private val main get() = engine.at(ClipRole.MAIN)

    private fun FilmPhone.says(words: String) = nodes().any { words in it.said || words in it.label }

    private fun visit(play: FilmPhone.(FilmPages, Int) -> Unit) =
        AskedTitle.session(FilmTable(listOf(Yard.film)), listOf(VAN)).use { time ->
            val session = time.director
            val now = session.state.value
            val row =
                now.view
                    .items(OpContext.InThread(thread))
                    .last()
                    .seq
            val pages = List(2) { FilmPages(session, engine, memory) { Yard.pictures.of(AssetId(it)) } }
            val question = checkNotNull(now.interaction)
            filmPhone(content = { Phone(pages[phone], row, question) }) { play(pages.first(), row) }
        }

    /** The conversation, and the tool under its page as the phone would open it. */
    @Composable
    private fun Phone(
        pages: FilmPages,
        row: Int,
        question: InteractionView,
    ) {
        Box {
            Column {
                pages.Row(thread, row, Modifier.width(240.dp))
                if (tool) FilmPlugin(pages, nobody).Surface(SurfaceRequest("film", question), quiet)
            }
            if (open) pages.Page(thread, row, asked, Modifier)
        }
    }

    @Test
    fun theRowSaysItsLengthAndOpensNothing() =
        visit { pages, row ->
            assertTrue(says("0:10"))
            assertEquals(16f / 9, pages.shape(thread, row))
            turn(60)
            assertNull("a film nobody asked for", main)
        }

    @Test
    fun anotherMessageHasNoFilm() =
        visit { pages, row ->
            assertNull(pages.shape(thread, row + 1))
            assertNull(pages.shape(ThreadId("nobody"), row))
        }

    @Test
    fun whatHeTouchedRunsAndStandsWhereHeLeftIt() =
        visit { _, _ ->
            open = true
            turn(60)
            assertEquals(PlaybackState.Playing, main?.state?.value)
            assertTrue("what is heard stands there in words", says("The gate is open."))
            open = false
            turn(2)
            assertNull(main)
            open = true
            turn(60)
            val frame = checkNotNull(main).frame()
            assertTrue("$frame", frame in 20..30)
            assertEquals(PlaybackState.Paused(frame), main?.state?.value)
        }

    @Test
    fun whatNobodyTouchedStands() =
        visit { _, _ ->
            asked = false
            open = true
            turn(60)
            assertEquals(0, checkNotNull(main).frame())
            assertFalse(main?.state?.value == PlaybackState.Playing)
        }

    /** A question can come while he is watching. There is one player, and his film is not taken out of his hands. */
    @Test
    fun theQuestionWaitsUnderTheFilmAndFindsItsPlace() =
        visit { _, _ ->
            open = true
            turn(10)
            val his = main
            tool = true
            turn(30)
            assertEquals(his, main)
            assertEquals(PlaybackState.Playing, his?.state?.value)
            assertFalse(says(QUESTION))
            open = false
            turn(5)
            assertTrue(says(QUESTION))
            val frame = checkNotNull(main).frame()
            assertTrue("$frame", frame in 13..20)
            checkNotNull(main).seekTo(77)
            turn(2)
            tool = false
            turn(2)
            open = true
            turn(5)
            assertEquals(77, checkNotNull(main).frame())
        }

    /** The phone may be ended while his film lies over the question about it. */
    @Test
    fun aFilmOverItsQuestionIsTheOneThatIsAskedWhereItStands() =
        visit { _, _ ->
            tool = true
            turn(5)
            open = true
            turn(30)
            val frame = checkNotNull(main).frame()
            assertTrue("$frame", frame > 5)
            assertEquals(frame, memory.places[memory.places.spotOf(Yard.film.id)].frame)
        }

    /** The settings bring a new phone. Whoever keeps the memory keeps his place. */
    @Test
    fun aNewPhoneWithTheSameMemoryFindsThePlace() =
        visit { _, _ ->
            open = true
            turn(5)
            checkNotNull(main).pause()
            checkNotNull(main).seekTo(120)
            turn(2)
            open = false
            turn(2)
            phone = 1
            open = true
            turn(5)
            assertEquals(120, checkNotNull(main).frame())
        }

    @Test
    fun aFilmWithoutItsFileRunsInStillsAndWords() =
        visit { _, _ ->
            open = true
            turn(3)
            checkNotNull(main).fail("NO_FILE")
            turn(120)
            assertTrue(says("The film did not run. These are pictures from it"))
            assertTrue(says("The gate is open."))
        }

    @Test
    fun aFilmWithImpossibleNumbersIsNoFilm() {
        for (size in listOf(Yard.film.size.copy(fps = 0), Yard.film.size.copy(width = 0))) {
            AskedTitle.session(FilmTable(listOf(Yard.film.copy(size = size))), listOf(VAN)).use { time ->
                val pages = FilmPages(time.director, engine, memory) { null }
                val rows =
                    time.director.state.value.view
                        .items(OpContext.InThread(thread))
                assertNull("$size", pages.shape(thread, rows.last().seq))
            }
        }
    }

    private val nobody =
        object : SurfacePlugin {
            override val kind = "card"

            @Composable
            override fun Surface(
                request: SurfaceRequest,
                host: SurfaceHost<Target>,
            ) = error("the film can be shown")
        }

    private val quiet =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) = Unit

            override fun choose(optionIndex: Int) = Unit

            override fun dismiss() = Unit
        }

    private companion object {
        const val QUESTION = "When does the van come?"
        val VAN =
            Asked(
                "film(yard)",
                QUESTION,
                OptionDef("Now", result = ChoiceResult.RIGHT, targets = listOf(Moment(Yard.film.id, 70, 10))),
                OptionDef("Later", result = ChoiceResult.WRONG, targets = listOf(Moment(Yard.film.id, 200, 10))),
            )
    }
}
