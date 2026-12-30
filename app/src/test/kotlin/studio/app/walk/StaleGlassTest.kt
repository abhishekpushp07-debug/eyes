package studio.app.walk

import android.graphics.Bitmap
import org.junit.Test
import org.robolectric.annotation.Config
import studio.app.reopen
import studio.engine.phone.examination
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.sim.walk.WalkPlan
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * He looks at a stranger's photo and Android ends the app. When he comes back, the phone went back to the desk long ago and a new
 * evening is next. Android still remembers the page that he left. The story does not: he sees the end of the evening on his own
 * phone, the same as somebody who never stood at the stranger's, and goes on into the next one.
 */
@Config(application = StaleGlassTest.App::class)
internal class StaleGlassTest : WalkCase() {
    @Test fun `a photo in a conversation of the stranger`() = nothingOfItIsLeft { toThread(ThreadId("found-rosa")) }

    @Test fun `a photo in the gallery of the stranger`() = nothingOfItIsLeft { toAppOf("photos") }

    private fun nothingOfItIsLeft(way: Way.() -> Unit) =
        stage { stage ->
            val eyes = AtStranger(stage) { stage.open(way) }
            try {
                stage.play(listOf(stage.title.evening(FIRST)), atStop = listOf(eyes))
                error("He never looked")
            } catch (_: Looked) {
                assertTrue(stage.read().any { PHOTO in it }, "${stage.read()}")
            }
            val next = stage.title.evening(FIRST.inc())
            val left = stage.after(next)
            assertTrue(left.first.none { PHOTO in it || BAG in it }, "${left.first}")
            // The second time the page that Android remembers is his own.
            val own = stage.after(next)
            assertEquals(own.first, left.first)
            assertTrue(own.second.sameAs(left.second), "The picture is another one")
            stage.leave()
            stage.play(listOf(next))
        }

    /** Android ends the app, the evening is over meanwhile, and he comes back: everything he can read, and what is drawn. */
    private fun WalkStage.after(next: WalkPlan): Pair<List<String>, Bitmap> {
        player.reopen { write(title.savedBefore(next)) }
        player.advanceUntil("the end of the evening") { read().any { "Continue" in it } }
        player.settle(STILL)
        assertNull(player.session.run { examination(state.value, title.pack) })
        return read() to player.root.photo()
    }

    private fun WalkStage.read(): List<String> = finger.shown.flatMap { it.words }

    private fun WalkStage.open(way: Way.() -> Unit) {
        Way(finger, title.pack, words) { player.session.state.value }.way()
        finger.press(finger.find("his photo") { it.tells(PHOTO) && Can.PRESS in it.can })
        player.settle(STILL)
    }

    private class AtStranger(
        private val stage: WalkStage,
        private val look: () -> Unit,
    ) : AtStop {
        override fun stop(
            plan: WalkPlan,
            answer: Int,
        ) {
            if (answer != UNTIL_OPEN) return
            assertNotNull(stage.player.session.run { examination(state.value, plan.title) })
            look()
            throw Looked()
        }
    }

    private class Looked : RuntimeException()

    internal class App : WalkApp(TitleId("p58"))

    private companion object {
        const val FIRST = 1
        const val UNTIL_OPEN = 2
        const val STILL = 60
        const val PHOTO = "A shed door"
        const val BAG = "Bag 4"
    }
}
