package studio.surfaces.leak

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.vm.Input
import studio.script.model.words.P61Words
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.surfaces.toolShot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the player sees and hears of it. */
@Suppress("MagicNumber") // Places and sizes of the sample.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LeakSheetTest {
    @Test
    fun heLaysTheStripAndOnlyTheButtonNamesTheMessage() {
        val sample = LeakSample()
        val state = LeakState(sample.leak)
        val sent = mutableListOf<Input.Submit>()
        val mine = english.text(P61Words.LEAK_MINE)
        spokenScreen({ inEnglish { leakSheet(sample.page, state) { sent += it } } }) {
            assertTrue(nodes().none { mine in it.label }, "Nothing to press before the strip lies somewhere")
            nodes().first { it.clickable && "Tove, 18:20" in it.description }.activate()
            assertEquals(sample.mine.first(), state.under)
            val spoken = nodes().first { "Tove, 18:20" in it.description }.description
            assertTrue(spoken.endsWith("Under the old lamp."), spoken)
            nodes().first { it.clickable && "Rask, 18:21" in it.description }.activate()
            assertTrue(nodes().any { english.text(P61Words.LEAK_NOTHING) in it.description })
            assertEquals(emptyList(), sent, "Trying costs nothing")
            pick(mine)
            assertEquals(listOf(sample.page.mine(sample.mine.last())), sent)
        }
    }

    @Test
    fun theStripAtHomeAndOnAMessage() {
        val tall = ShotConfig.PhoneTall
        for (config in listOf(tall, tall.copy(dark = true), ShotConfig.PhoneSmall.copy(fontScale = 1.5f))) {
            for (versions in listOf(2, 3)) {
                for (laid in listOf(null, 1)) {
                    val sample = LeakSample(versions)
                    toolShot("leak-strip-$versions-${laid ?: "home"}", config) {
                        inEnglish { leakSheet(sample.page, LeakState(sample.leak, laid)) {} }
                    }
                }
            }
        }
    }
}
