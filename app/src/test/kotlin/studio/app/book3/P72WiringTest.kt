package studio.app.book3

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.FrameApp
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.labels
import studio.engine.session.PackSource
import studio.kernel.TitleId
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val FOLDER = TitleId("p72")

internal class CaseFileApp : FrameApp() {
    override fun source(): PackSource = TestPacks(listOf(FOLDER))
}

/** The case file as a player meets it: from the shelf, by the icon that the title has put on its home screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = CaseFileApp::class, qualifiers = "w360dp-h640dp-xhdpi")
internal class P72WiringTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun theCaseFileOpensFromTheHomeScreenWithWhatHeHoldsTonight() =
        SlicePlayer(frames).use { player ->
            with(player) {
                boot(FOLDER)
                reachDecision()
                settle(STILL)
                tap("home", "Home")
                settle(STILL)
                photo("home", PHASE)
                assertFalse(FIRST in seen(), "The home screen shows no paper: ${seen()}")
                tap("the icon", "Case file")
                settle(STILL)
                photo("casefile", PHASE)
                assertTrue(FIRST in seen(), "${seen()}")
                tap("back home", "Home")
                settle(STILL)
                assertTrue("Case file" in seen() && FIRST !in seen(), "${seen()}")
            }
        }

    private fun SlicePlayer.seen(): Set<String> = nodes().flatMapTo(mutableSetOf()) { it.labels() }

    private companion object {
        const val PHASE = "phase-72"

        /** The first thing that he finds this evening. */
        const val FIRST = "A key tag"
        const val STILL = 60
    }
}
