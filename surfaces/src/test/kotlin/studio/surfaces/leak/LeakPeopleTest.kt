package studio.surfaces.leak

import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.surfaces.toolShot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The faces below the strip. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // How many people he knows.
internal class LeakPeopleTest {
    private val confirm = english.text(LexKeys.DECISION_CONFIRM)

    @Test
    fun aFaceIsNamedWithTheButtonAndTheStripStaysWhereItLies() {
        val sample = LeakSample(people = 3)
        val state = LeakState(sample.leak, laid = 1)
        val sent = mutableListOf<Input.Submit>()
        spokenScreen({ inEnglish { leakSheet(sample.page, state) { sent += it } } }) {
            val names = sample.faces.map { it.name }
            assertEquals(names, nodes().map { it.label }.filter { it in names }, "In the order of the title, unmarked")
            assertTrue(SemanticsProperties.Disabled in nodes().single { it.label == confirm }.config)
            assertTrue(nodes().filter { it.label in names }.all { it.description.isEmpty() }, "Nobody is called twice")
            pick(names.last())
            assertEquals(emptyList(), sent, "A face alone is no answer")
            pick(names.first())
            assertEquals(names, nodes().map { it.label }.filter { it in names }, "And still in that order")
            pick(confirm)
            assertEquals(listOf(sample.page.face(sample.faces.first().id)), sent)
            assertEquals(sample.mine.first(), state.under)
        }
    }

    @Test
    fun fiveAndTwelveFaces() {
        val tall = ShotConfig.PhoneTall
        for (config in listOf(tall, tall.copy(dark = true), ShotConfig.PhoneSmall.copy(fontScale = 1.5f))) {
            for (people in listOf(5, 12)) {
                val sample = LeakSample(people = people)
                toolShot("leak-people-$people", config) {
                    inEnglish { leakSheet(sample.page, LeakState(sample.leak, 1)) {} }
                }
            }
        }
    }
}
