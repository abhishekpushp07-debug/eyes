package studio.surfaces

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.media.video.api.ClipRole
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.script.model.story.WallTable
import studio.surfaces.film.FilmPlugin
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A real session asks twice about the wall in the north, and once about one that differs in nothing but its name. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes of an invented wall.
internal class WallQuestionTest {
    private val north = WallSample.wrong().wall
    private val engine = FakeVideoEngine(SystemClock::uptimeMillis, 1)
    private val shown = mutableSetOf<String>()
    private var open by mutableStateOf(true)
    private val gap = north.span.starts.let { SpanTarget(it + 15, it + 18, "north") }

    @Test
    fun aClockThatWasSetRightStaysRightAtTheNextQuestionAboutThisWallAndNoOther() =
        asked { answer ->
            assertEquals(NOTHING, clock())
            repeat(4) { act("1 min 00 s back") }
            tap(lane("Stairs").boundsInRoot.center)
            assertEquals("4 min 00 s back" to "Stairs", clock() to front())
            answer(0)
            assertTrue(nodes().any { "Where does he go" in it.said })
            assertEquals("4 min 00 s back" to "Yard", clock() to front(), "his work stays, his view begins anew")
            act("As it is")
            assertEquals(NOTHING, clock(), "and as it is means as the camera had it")
            repeat(3) { act("1 min 00 s back") }
            answer(1)
            assertTrue(nodes().any { "And in the south" in it.said })
            assertEquals(NOTHING, clock())
        }

    @Test
    fun aVisitToTheConversationStopsTheWallAndLeavesItAsItWas() =
        asked {
            repeat(4) { act("1 min 00 s back") }
            tap(lane("Stairs").boundsInRoot.center)
            press("Play")
            turn(60)
            open = false
            turn(60)
            open = true
            turn(60)
            assertEquals("4 min 00 s back" to "Stairs", clock() to front())
            assertTrue(nodes().any { it.said == "Play" }, "it stands")
        }

    @Test
    fun itsPicturesAreAskedForAndWhereAFilmIsItMoves() =
        asked {
            val wanted = north.feeds.flatMap { listOf(it.camera.quiet.value, "${it.id}-strip") }
            assertTrue(shown.containsAll(wanted), "$shown")
            assertNull(engine.at(ClipRole.MAIN))
            press("The next movement")
            turn(30)
            assertEquals(0, engine.at(ClipRole.MAIN)?.frame())
        }

    private fun FilmPhone.lane(name: String) =
        nodes().single { it.config.getOrNull(SemanticsProperties.Selected) != null && name in it.said }

    private fun FilmPhone.clock() = lane("Gate").config.getOrNull(SemanticsProperties.StateDescription).orEmpty()

    private fun FilmPhone.front() =
        listOf("Yard", "Stairs", "Corridor", "Gate").single { lane(it).config[SemanticsProperties.Selected] }

    private fun FilmPhone.act(name: String) {
        val actions = lane("Gate").config[SemanticsActions.CustomActions]
        val move = assertNotNull(actions.singleOrNull { it.label == name }, "no $name in ${actions.map { it.label }}")
        assertTrue(move.action())
        turn()
    }

    private fun FilmPhone.press(label: String) = tap(nodes().single { it.said == label }.boundsInRoot.center)

    private fun asked(play: FilmPhone.((Int) -> Unit) -> Unit) =
        AskedTitle.session(WallSample.films, asks, walls).use { time ->
            val session = time.director
            val plugin = FilmPlugin(session, engine, nobody) { name -> null.also { shown += name } }
            filmPhone(content = {
                val frame by session.state.collectAsState()
                frame.interaction?.takeIf { open }?.let { plugin.Surface(SurfaceRequest("film", it), quiet) }
            }) {
                play { question ->
                    val target = gap.copy(lane = if (question < 2) "north" else "south")
                    session.intent(Intent.Play(Input.Submit(question, target)))
                    time.advanceUntilIdle()
                    turn(3)
                }
            }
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
            ) = error(LIST)
        }

    private val asks =
        listOf("north" to "What did nobody see?", "north" to "Where does he go?", "south" to "And in the south?")
            .map { (wall, prompt) ->
                val right = OptionDef("This", result = ChoiceResult.RIGHT, targets = listOf(gap.copy(lane = wall)))
                Asked("wall($wall)", prompt, right)
            }
    private val walls = mapOf("walls" to WallTable.TABLE.encode(WallTable(listOf(north, north.copy(id = "south")))))

    private companion object {
        const val NOTHING = ""
    }
}

private const val LIST = "the list was asked for"
