package studio.app.book3

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.InterruptionApp
import studio.app.RootState
import studio.app.SliceAudio
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.action
import studio.app.disturb
import studio.app.labels
import studio.engine.session.PackSource
import studio.engine.vm.Input
import studio.kernel.TitleId
import studio.script.model.Words
import studio.script.model.story.Order
import studio.script.model.words.P65Words
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val EVENING = TitleId("p65")
private const val AT_REST = 30

internal class FieldApp : InterruptionApp() {
    override fun source(): PackSource = TestPacks(listOf(EVENING))
}

/**
 * He is in the middle of a scene and goes away, on every road the phone has. What he had in his hand lies there when he comes
 * back, and he has seen no second twice (decision 133). An order that was given for good is never asked for again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = FieldApp::class,
    qualifiers = "w360dp-h740dp-mdpi",
)
internal class FieldRoadsTest {
    @get:Rule val frames = ActivityFrames()
    private val words = Words.of("en")

    @Test
    fun aHalfMadePlanAndTheUnitInHisHand() =
        at(RAID) {
            touch("Unit 1")
            touch("Back door")
            touch("Unit 2")
            onEveryRoad(RAID) { road ->
                assertTrue(shows("Unit 1 at the Back door, Unit 2 stays here, Unit 3 stays here"), "$road: ${said()}")
                assertEquals(listOf("Unit 2"), chosen("Unit"), road)
            }
        }

    @Test
    fun aStepHalfDecided() =
        at(WALK) {
            touch("To the tram stop")
            touch(words.text(P65Words.NEAR))
            onEveryRoad(WALK) { road ->
                assertEquals(listOf("To the tram stop", words.text(P65Words.NEAR)), chosen("To", "Down", "Stay"), road)
                assertTrue(shows(words.text(P65Words.GO)), "$road: ${said()}")
            }
        }

    /** The gate goes on where he left it: no second is lost, and none comes twice. */
    @Test
    fun theMinuteOfTheWatch() =
        at(WATCH) {
            settle(A_WHILE)
            touch(words.text(P65Words.KEEP))
            var before = seconds()
            assertTrue(before > 0)
            onEveryRoad(WATCH) { road ->
                val now = seconds()
                assertTrue(now in before..before + ON_THE_WAY, "$road: $now after $before")
                assertTrue(shows(words.text(P65Words.LEFT, "count" to "2")), "$road: ${said()}")
                before = now
            }
        }

    /** Who reads his scenes reads the next one too, and also when the app was ended in between. */
    @Test
    fun theFormHeHasChosen() =
        at(WATCH) {
            touch(words.text(P65Words.TEXT))
            onEveryRoad(WATCH) { road -> assertEquals(listOf(words.text(P65Words.TEXT)), turnedOn(), road) }
            answer()
            reach(WALK)
            open(WALK)
            assertEquals(listOf(words.text(P65Words.TEXT)), turnedOn(), "the next scene")
        }

    private fun at(
        question: String,
        play: SlicePlayer.() -> Unit,
    ) = SlicePlayer(frames).use { player ->
        player.boot(EVENING)
        player.reach(question)
        player.open(question)
        player.play()
    }

    private fun SlicePlayer.onEveryRoad(
        question: String,
        look: SlicePlayer.(String) -> Unit,
    ) {
        for ((road, go) in roads) {
            go(this)
            open(question)
            look(road)
        }
    }

    /** Answers what comes before it. */
    private fun SlicePlayer.reach(question: String) {
        repeat(QUESTIONS) {
            reachDecision()
            settle(AT_REST)
            if (state.interaction?.prompt == question) return
            answer()
        }
        error("Nobody asked: $question")
    }

    private fun SlicePlayer.answer() {
        val asked = checkNotNull(state.interaction)
        val order = checkNotNull(ANSWERS[asked.prompt]) { asked.prompt }
        val before = state.committedInputs
        session.playFrom(state, Input.Submit(asked.index, order.target())) { _, _ -> }
        advanceUntil("the story goes on") { state.committedInputs > before }
        settle(AT_REST)
    }

    /** The question comes as a sheet over the chat or waits in a bar, and its button opens the scene. */
    private fun SlicePlayer.open(question: String) {
        val here = words.text(P65Words.TEXT)
        repeat(DOORS) {
            if (shows(here)) return
            if (state.decisionContext == null) reachDecision()
            offers(AS_WRITTEN)?.let { press(AS_WRITTEN, it) }
            val door = offers(words.text(P65Words.OPEN)) ?: offers(question)
            if (door != null) press("the way to the scene", door) else settle(AT_REST)
            settle(AT_REST)
        }
        error("No way to \"$question\": ${said().takeLast(14)}")
    }

    private fun SlicePlayer.touch(label: String) {
        val button = nodes().firstOrNull { node -> node.action() != null && node.labels().any { it.startsWith(label) } }
        press(label, checkNotNull(button) { "No $label in ${said()}" })
        settle(AT_REST)
    }

    private fun SlicePlayer.said(): List<String> = nodes().flatMap { it.labels() }

    private fun SlicePlayer.shows(words: String): Boolean = said().any { words in it }

    /** What is chosen, of everything that begins like one of [names]. A card says more than its name. */
    private fun SlicePlayer.chosen(vararg names: String): List<String> =
        nodes()
            .filter { it.config.getOrNull(SemanticsProperties.Selected) == true }
            .mapNotNull { node -> node.words().firstOrNull { word -> names.any(word::startsWith) } }
            .distinct()

    private fun SlicePlayer.turnedOn(): List<String> =
        nodes()
            .filter { it.config.getOrNull(SemanticsProperties.ToggleableState)?.name == "On" }
            .mapNotNull { it.words().firstOrNull() }

    private fun SemanticsNode.words(): List<String> = labels() + children.flatMap { it.words() }

    /** What the clock of the camera says, in seconds. */
    private fun SlicePlayer.seconds(): Int {
        val clock = said().firstNotNullOf { CLOCK.matchEntire(it) }
        val (hours, minutes, seconds) = clock.destructured
        return (hours.toInt() * SIXTY + minutes.toInt() - START_MINUTE) * SIXTY + seconds.toInt()
    }

    private companion object {
        const val WATCH = "Which pictures do you keep?"
        const val WALK = "Where does he go?"
        const val RAID = "Who stands where?"
        val ANSWERS =
            mapOf(
                WATCH to Order(listOf(Order.Move("yard-gate", "1500"))),
                WALK to Order(listOf(Order.Move("stalls", "river.far"), Order.Move("stop", "back.far"))),
            )
        val CLOCK = Regex("""(\d\d):(\d\d):(\d\d)""")
        const val SIXTY = 60
        const val START_MINUTE = 19 * SIXTY + 8
        const val QUESTIONS = 4
        const val DOORS = 6

        /** Six seconds before the gate, and so many frames that no road needs more seconds than [ON_THE_WAY]. */
        const val A_WHILE = 400
        const val ON_THE_WAY = 4
        val roads: Map<String, (SlicePlayer) -> Unit> =
            mapOf(
                "Back, to look something up" to { it.back() },
                "The settings" to {
                    it.host.openPlayerSettings()
                    it.settle(AT_REST)
                    it.host.settingsVisible.value = false
                    it.settle(AT_REST)
                },
                "The library" to {
                    it.leave()
                    it.host.open(EVENING)
                    it.advanceUntil("the title again") {
                        it.host.state.value is RootState.InTitle && it.host.title.value != null
                    }
                    it.settle(AT_REST)
                },
                "The phone is turned" to { it.disturb(Disturbance.ROTATE) {} },
                "An hour away" to { it.disturb(Disturbance.BACKGROUND_HOUR) {} },
                "The app is ended with the scene open" to { it.disturb(Disturbance.RECREATE) {} },
            )
    }
}
