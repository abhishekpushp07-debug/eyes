package studio.app

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.ui.hub.HubState
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FlowApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class HubCatalogFailureFlowTest {
    @get:Rule
    val frames = ActivityFrames()

    @Test
    fun aRejectedTitleShowsOneRetryOnTheSameShelfAndCanRecover() {
        val app = RuntimeEnvironment.getApplication() as FlowApp
        app.rejectedTitle = MINI_ID
        Robolectric.buildActivity(StudioActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            framesUntil { activity.shows("Try again") }
            val initial =
                assertIs<HubState.Ready>(
                    activity.host
                        ?.library
                        ?.state
                        ?.value,
                )
            assertEquals(listOf(referenceId()), initial.titles.map { it.id })
            assertEquals(MINI_ID, initial.unavailable.single().id)
            assertEquals(ONCE, activity.nodes().count { it.hasText("Mini") })
            assertFalse(activity.shows(MINI_ID.value))
            assertEquals(ONCE, activity.nodes().count { it.hasText("Try again") })
            assertTrue(activity.shows("The story couldn’t open."))

            app.rejectedTitle = null
            activity.tap("Try again")
            val installedName =
                app.packs
                    .installed(MINI_ID)
                    .manifest.name
            framesUntil { activity.shows(installedName) && !activity.shows("Try again") }
            val repaired =
                assertIs<HubState.Ready>(
                    activity.host
                        ?.library
                        ?.state
                        ?.value,
                )
            assertEquals(setOf(MINI_ID, referenceId()), repaired.titles.map { it.id }.toSet())
            assertTrue(repaired.unavailable.isEmpty())
        }
    }

    private fun framesUntil(visible: () -> Boolean) {
        repeat(FRAMES) {
            frames.step()
            if (visible()) return
        }
        error("The catalog did not render the expected shelf")
    }

    private companion object {
        const val ONCE = 1
        const val FRAMES = 240
    }
}
