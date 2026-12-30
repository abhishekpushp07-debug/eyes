package studio.surfaces.field

import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.director.TimePolicy
import studio.script.model.Words
import studio.script.model.story.Degree
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.words.P65Words
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolStorage
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Who gets which form, and that in the two without a clock nothing passes that he has not asked for. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes, and frames of a watch.
internal class WordsFormTest {
    private val words = Words.of("en")
    private val sights = GateSample.watch.sights
    private val clip = GateSample.watch.clip.value
    private val second = Order(listOf(Order.Move(clip, sights[1].frame.toString())))
    private val truth = FieldTruth.Watch(listOf(FieldTruth.Window(sights[1].frame, sights[1].frame, Degree.CLEAN)))
    private val watch = fieldEvening(FieldScene(GateSample.watch, truth), second)
    private val raid = fieldEvening(HouseSample.scene, HouseSample.late)
    private val reader =
        shadowOf(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))

    @After
    fun nobodyListensAnyMore() = reader.setTouchExplorationEnabled(false)

    @Test
    fun whoeverHasAskedForTimeHasNoClockAndWhoeverListensHasTheWords() {
        for (time in TimePolicy.entries) {
            watch.play(ToolStorage(), time) {
                assertForm(if (time == TimePolicy.Standard) FieldForm.SEEN else FieldForm.SLOW)
                reader.setTouchExplorationEnabled(true)
                assertForm(FieldForm.WORDS)
                reader.setTouchExplorationEnabled(false)
            }
        }
    }

    @Test
    fun whatHeChoosesHimselfWinsAndNothingIsLostOnTheWay() =
        watch.play(time = TimePolicy.Extended) { phone ->
            keep()
            pick(words.text(P65Words.TEXT))
            assertForm(FieldForm.WORDS)
            assertTrue(nodes().any { it.label.startsWith(words.text(P65Words.KEPT, "time" to "")) })
            pick(words.text(P65Words.TEXT))
            assertForm(FieldForm.SEEN)
            phone.open = false
            nodes()
            phone.open = true
            assertForm(FieldForm.SEEN)
            advance(20_000)
            assertEquals(sights[1].line, seen().single())
            pick(words.text(P65Words.SLOW))
            assertForm(FieldForm.SLOW)
            assertEquals(sights[1].line, seen().single())
        }

    /** The words show no more of the evening than the picture does, and what is over cannot be kept any more. */
    @Test
    fun withoutAClockTheNextMomentComesWhenHeAsksAndOnlyThatOneCanBeKept() {
        for (form in listOf(FieldForm.SLOW, FieldForm.WORDS)) {
            watch.play(time = TimePolicy.Untimed) { phone ->
                if (form == FieldForm.WORDS) pick(words.text(P65Words.TEXT))
                advance(120_000)
                assertEquals(listOf(sights[0].line), seen())
                pick(words.text(P65Words.WATCH))
                keep()
                val gone = if (form.pictures) 1 else 0
                for (moment in 2..sights.size) {
                    assertEquals(sights.take(moment).drop(gone * (moment - 1)).map { it.line }.reversed(), seen())
                    pick(words.text(P65Words.WATCH))
                }
                assertTrue(nodes().any { it.label == words.text(P65Words.OVER) })
                assertTrue(nodes().none { it.label == words.text(P65Words.WATCH) }, "nothing more comes")
                pick(words.text(P65Words.DOWN))
                pick(words.text(P65Words.YES))
                phone.settle(this)
                assertEquals(listOf(second.target()), phone.sent.toList())
            }
        }
    }

    /** First what happens, then what is said about it, and never two things at once. */
    @Test
    fun withoutAClockTheRunGoesOnOnlyWhenHeAsks() {
        val calls = HouseSample.run(HouseSample.late).calls().map { it.words }
        for (form in listOf(FieldForm.SLOW, FieldForm.WORDS)) {
            raid.play(time = TimePolicy.Untimed) { phone ->
                if (form == FieldForm.WORDS) pick(words.text(P65Words.TEXT))
                phone.send(this, HouseSample.late)
                val told =
                    buildList {
                        while (phone.sent.isEmpty()) {
                            advance(10_000)
                            val texts = nodes().flatMap { node -> node.texts }
                            val minute = (0..9).last { words.minutes(it) in texts }
                            add(minute to calls.count { it in texts })
                            pick(words.text(P65Words.ON))
                            phone.settle(this@play)
                        }
                    }
                assertEquals(listOf(0 to 0, 1 to 0, 1 to 1, 3 to 1, 3 to 2, 4 to 2, 6 to 2, 6 to 3), told)
                assertEquals(listOf("six-gone"), phone.voices)
            }
        }
    }

    /** Decision 85: what the tree of the screen holds is what the phone reads aloud. */
    @Test
    fun allThatStandsThereIsReadAloud() {
        for (form in listOf(TimePolicy.Untimed to P65Words.TEXT, TimePolicy.Standard to P65Words.SLOW)) {
            watch.play(time = form.first) {
                pick(words.text(form.second))
                pick(words.text(P65Words.WATCH))
                assertReadAloud()
                pick(words.text(P65Words.DOWN))
                assertReadAloud()
            }
            raid.play(time = form.first) { phone ->
                pick(words.text(form.second))
                assertReadAloud()
                phone.send(this, HouseSample.late)
                repeat(3) { pick(words.text(P65Words.ON)) }
                assertReadAloud()
            }
        }
    }

    @Test
    fun everyButtonIsInReachOnTheSmallestPhoneWithLargeLetters() {
        val switches = listOf(P65Words.SLOW, P65Words.TEXT)
        val late = HouseSample.run(HouseSample.late)
        val go = Hands({})
        val keeps = listOf(P65Words.DOWN, P65Words.WATCH)
        tight(FieldForm.SLOW, keeps) { watchScene(GateSample.scene(), PROMPT, GateSample.stills, hands = go) }
        tight(FieldForm.WORDS, keeps + P65Words.KEEP) { watchWords(GateSample.scene(), PROMPT, emptyList(), go) }
        tight(FieldForm.WORDS, listOf(P65Words.NEAR, P65Words.FAR, P65Words.WHICH)) {
            followScene(StreetSample.walk(), null, PROMPT)
        }
        tight(FieldForm.SEEN, listOf(P65Words.ORDER)) {
            raidScene(RaidDraft(HouseSample.brief), HouseSample.plan, PROMPT)
        }
        tight(FieldForm.WORDS, listOf(P65Words.ON)) { runWords(HouseSample.sent(HouseSample.late), late) {} }
        tight(FieldForm.SLOW, listOf(P65Words.ON) + switches) {
            runStage(HouseSample.sent(HouseSample.late), late, HouseSample.plan) {}
        }
    }

    private fun tight(
        form: FieldForm,
        buttons: List<String>,
        scene: @Composable () -> Unit,
    ) = spokenScreen({ tightDesk { fieldPage(form, {}, scene) } }) {
        for (button in buttons) assertInReach(words.text(button))
    }

    private fun SpokenScreen.assertReadAloud() {
        val shown =
            nodes()
                .filterNot { it.boundsInRoot.isEmpty }
                .map { node -> node.description.ifEmpty { node.label } }
                .filter(String::isNotEmpty)
        assertEquals(shown.sorted(), readAloud().sorted())
    }

    private fun SpokenScreen.assertForm(form: FieldForm) {
        val on = nodes().filter { it.choosesForm }.map { it.config[SemanticsProperties.ToggleableState] }
        assertEquals(listOf(FieldForm.SLOW, FieldForm.WORDS).map { ToggleableState(it == form) }, on)
        val shutter = nodes().single { it.keeps }
        assertEquals(form.pictures, shutter.label.isEmpty(), "Only a button of the words has its word written on it")
        assertFalse(form.clock && nodes().any { it.label == words.text(P65Words.WATCH) })
    }

    private fun SpokenScreen.keep() {
        val _ = checkNotNull(nodes().single { it.keeps }.config[SemanticsActions.OnClick].action)()
    }

    private val SemanticsNode.keeps: Boolean
        get() = clickable && words.text(P65Words.KEEP).let { it == label || it == description }

    private val SemanticsNode.texts: List<String>
        get() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    /** The picture that stands there, or the lines of the list, the newest first. */
    private fun SpokenScreen.seen(): List<String> {
        val lines = sights.map { it.line }
        return nodes().flatMap { it.texts + it.description }.filter { it in lines }
    }

    private companion object {
        const val PROMPT = "Watch the gate. Bring back the picture that shows who has a key."
    }
}
