package studio.surfaces

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.story.WallTable
import studio.surfaces.film.FilmPlugin
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Which of the cameras: a touch brings it to the front, and what stands there is the answer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Seconds of an invented wall.
internal class CameraAnswerTest {
    private val wall = WallSample.clock(4).wall
    private val given = mutableListOf<Target>()

    private fun camera(id: String) = Target.Hotspot(AssetId(wall.id), id)

    @Test
    fun theCameraInFrontIsTheAnswer() =
        asked(camera("stairs")) {
            touch("Stairs")
            touch(GIVE)
            assertEquals(emptyList(), given, "Every answer is asked back")
            touch("Gate")
            touch("Stairs")
            touch(GIVE)
            touch("Confirm")
            assertEquals<List<Target>>(listOf(camera("stairs")), given)
        }

    @Test
    fun whoIsAskedForAWayHasNoneInOneCamera() =
        asked(Target.Sequence(listOf(camera("yard"), camera("stairs")))) {
            touch("Stairs")
            assertTrue(nodes().none { it.said == GIVE }, "He has not followed anybody yet")
        }

    private fun FilmPhone.touch(name: String) {
        val at =
            nodes().filter { name in it.said && SemanticsProperties.Selected in it.config }.ifEmpty {
                nodes().filter {
                    it.said ==
                        name
                }
            }
        tap(at.single().boundsInRoot.center)
        turn(30)
    }

    private fun asked(
        right: Target,
        play: FilmPhone.() -> Unit,
    ) {
        val option = OptionDef("This", result = ChoiceResult.RIGHT, targets = listOf(right))
        val tables = mapOf("walls" to WallTable.TABLE.encode(WallTable(listOf(wall))))
        AskedTitle.session(WallSample.films, listOf(Asked("wall(north)", "Which?", option)), tables).use { time ->
            val session = time.director
            val plugin = FilmPlugin(session, FakeVideoEngine(SystemClock::uptimeMillis, 1), nobody) { null }
            val host =
                object : SurfaceHost<Target> {
                    override fun submit(target: Target) {
                        given += target
                        session.intent(Intent.Play(Input.Submit(0, target)))
                        time.advanceUntilIdle()
                    }

                    override fun choose(optionIndex: Int) = error("There is no list")

                    override fun dismiss() = Unit
                }
            filmPhone(content = {
                val frame by session.state.collectAsState()
                frame.interaction?.let { plugin.Surface(SurfaceRequest("film", it), host) }
            }, play = play)
            assertEquals(given.isEmpty(), session.state.value.interaction != null, "The story has his answer")
        }
    }

    private val nobody =
        object : SurfacePlugin {
            override val kind = "card"

            @Composable
            override fun Surface(
                request: SurfaceRequest,
                host: SurfaceHost<Target>,
            ) = error("The list was asked for")
        }

    private companion object {
        const val GIVE = "This is my answer"
    }
}
