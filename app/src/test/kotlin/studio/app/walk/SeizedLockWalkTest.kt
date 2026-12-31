package studio.app.walk

import org.robolectric.annotation.Config
import studio.app.Disturbance
import studio.app.disturb
import studio.app.walk.hands.OPENING
import studio.engine.phone.Examination
import studio.engine.phone.examination
import studio.engine.query.lockView
import studio.kernel.TitleId
import studio.script.model.words.P58Words
import studio.sim.walk.WalkPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** P58.11 and P58.18 in the app: the code of a phone out of a bag, on the smallest glass and with life in between. */
@Config(application = SeizedLockWalkTest.App::class)
internal class SeizedLockWalkTest : WalkCase() {
    @Test
    @Config(qualifiers = "w360dp-h568dp-mdpi")
    fun `letters of twice their size on the smallest glass leave every key under the finger`() =
        stage { stage ->
            stage.lock { glass ->
                stage.letters(TWICE)
                glass.picture("shut-large")
                pad(glass)
                val keys =
                    glass.shown.filter { thing ->
                        Can.PRESS in thing.can &&
                            thing.words.any { it.length == ONE_SIGN }
                    }
                glass.picture("large")
                assertEquals(DIGITS, keys.size, "${keys.map { it.words to it.bounds }}")
                val small = keys.filter { it.bounds.width < FINGER || it.bounds.height < FINGER }
                assertEquals(emptyList(), small.map { it.words to it.bounds })
                glass.back()
                stage.letters(ONCE)
            }
        }

    /** He has paid for one mistake and begun a second code when his phone goes dark. Nothing is charged twice, nothing is told. */
    @Test fun `the app is killed between two keys of a code`() =
        stage { stage ->
            stage.lock { glass ->
                pad(glass)
                code(glass, "0000")
                assertEquals(PRICE, visit().spent)
                "14".forEach { key(glass, it) }
                glass.back()
                glass.pause(OPENING)
                assertTrue(glass.shown.none { it.says(word(P58Words.PAD_TRY)) }, "Back leaves the pad")
                assertEquals(PRICE, visit().spent, "Whoever goes back has not tried")
                pad(glass)
                "14".forEach { key(glass, it) }
                player.disturb(Disturbance.RECREATE) {}
                assertEquals(true, visit().locked)
                assertEquals(PRICE, visit().spent)
                assertEquals(
                    listOf("0000"),
                    player.session
                        .lockView(player.state)
                        ?.tried
                        ?.toList(),
                )
                pad(glass)
                code(glass, "0000")
                assertTrue(glass.shown.any { it.says(word(P58Words.PAD_KNOWN)) }, "He is told that he knew it")
                assertEquals(PRICE, visit().spent, "And pays once")
                glass.back()
            }
        }

    private class AtLock(
        val stage: WalkStage,
        val plan: WalkPlan,
    ) {
        val player get() = stage.player

        fun word(key: String) = stage.words.text(key)

        fun visit(): Examination = checkNotNull(player.session.examination(player.state, plan.title))

        fun pad(glass: Glass) {
            glass.swipeUp()
            glass.pause(OPENING)
        }

        fun key(
            glass: Glass,
            key: Char,
        ) = glass.press(glass.await("the key $key") { shown.firstOrNull { Can.PRESS in it.can && "$key" in it.words } })

        fun code(
            glass: Glass,
            code: String,
        ) {
            code.forEach { key(glass, it) }
            glass.press(glass.await("the button that tries it") { button(word(P58Words.PAD_TRY)) })
            glass.pause(OPENING)
        }
    }

    /** The first evening to its end, and [act] where the glass of the other phone is shut. */
    private fun WalkStage.lock(act: AtLock.(Glass) -> Unit) =
        play(
            listOf(title.evening(FIRST)),
            atStop = listOf(AtStop { plan, answer -> if (answer == LOCK) AtLock(this, plan).act(glass) }),
        )

    internal class App : WalkApp(TitleId("p58"))

    private companion object {
        const val FIRST = 1
        const val LOCK = 1
        const val ONE_SIGN = 1
        const val DIGITS = 10
        const val PRICE = 4
        const val ONCE = 1f
        const val TWICE = 2f
        const val FINGER = 48f
    }
}
