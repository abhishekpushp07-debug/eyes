package studio.app.walk

import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Ten evenings, a tenth more, a million bytes.
internal class WalkCostTest : WalkCase() {
    @Config(application = WatchedApp::class)
    @Test
    fun `nobody waits for the disc with a finger on the glass`() =
        stage {
            it.play(it.season())
            val app = RuntimeEnvironment.getApplication() as WatchedApp
            assertTrue(app.touched > 0, "Nothing was ever saved")
            assertEquals(emptySet(), app.strayed.toSet())
        }

    @Test fun `ten evenings later the phone holds no more than after two`() =
        stage { stage ->
            val evening = stage.season().take(1)
            val left = Leftovers()
            val heaps =
                List(10) {
                    stage.startAgain()
                    stage.play(
                        evening,
                        atStop =
                            listOf(
                                AtStop { _, answer ->
                                    if (answer ==
                                        0
                                    ) {
                                        left.add(stage.player.session)
                                    }
                                },
                            ),
                    )
                    left.heap()
                }
            // The library may still remember the one that was just closed.
            assertTrue(left.alive() <= 1, "${left.alive()} evenings are still held after their end")
            assertTrue(
                heaps.last() <= heaps[1] * 1.1,
                "The memory has grown: ${heaps.map { it / 1_000_000 }} MB",
            )
        }
}
