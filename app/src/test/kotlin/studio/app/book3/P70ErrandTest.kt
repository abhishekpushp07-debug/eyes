package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.engine.sitting.SittingReader
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Target
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** He leaves the hearing for his phone, by touch, and comes back with something in his hand. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = HearingApp::class, qualifiers = "w360dp-h640dp-xhdpi")
internal class P70ErrandTest {
    @get:Rule val frames = ActivityFrames()

    private fun play(walk: SlicePlayer.() -> Unit) = inTheHearing(frames, walk)

    /** The room waits under its name while he goes through his phone, and what he takes there is in his hand when he is back. */
    @Test
    fun heFetchesALineFromHisPhoneAndComesBackWithIt() =
        fetches({ it == Target.File(AssetId("register")) }, "4471 · in, shelf C") {
            for (step in listOf("Home", "Files", "Night register, page 40")) goTo(step)
            press("a line", nodes().first { node -> node.labels().any { "4471 · in" in it } && node.action() != null })
            settle(STILL)
        }

    /** A message is held down in its chat. It is a paper like any other, though his phone means this very one. */
    @Test
    fun heFetchesAMessageFromHisPhone() =
        fetches({ it is Target.Message && it.thread == ThreadId("bea") }, HATCH) {
            for (step in listOf("Home", "Messages", "Bea")) goTo(step)
            val message =
                nodes().single { node ->
                    SemanticsActions.OnLongClick in node.config &&
                        node.labels().any { HATCH in it }
                }
            assertTrue(message.config[SemanticsActions.OnLongClick].action?.invoke() == true)
            settle(STILL)
            photo("held")
        }

    /** What he has kept is one tap nearer. */
    @Test
    fun heFetchesAPaperHeHasKept() =
        fetches({ it == Target.Pin(PinId("P02")) }, "Night register") {
            for (step in listOf("Evidence items: 5", "Night register")) goTo(step)
        }

    private fun SlicePlayer.goTo(step: String) {
        advanceUntil(step) { offers(step) != null }
        press(step, assertNotNull(offers(step)))
        settle(STILL)
        photo("way-${step.substringBefore(':')}")
    }

    /** The paper lies among the exhibits, and what he meant in it stands on the record. */
    private fun fetches(
        paper: (Target) -> Boolean,
        words: String,
        way: SlicePlayer.() -> Unit,
    ) = play {
        until("What do you ask her?")
        press("all papers", nodes().first { TABLE in it.labels() && it.action() != null })
        settle(STILL)
        photo("away")
        assertTrue(ROOM in seen() && TABLE !in seen(), "${seen()}")
        way()
        tap("use it", "Use in argument")
        settle(STILL)
        photo("back")
        assertTrue("Lay it down" in seen(), "${seen()}")
        press("lay it down", nodes().single { "Lay it down" in it.labels() && it.action() != null })
        advanceUntil("the quiet is over") { SittingReader(session).view(state)?.exhibits?.isNotEmpty() == true }
        val item = assertNotNull(SittingReader(session).view(state)).exhibits.single().item
        assertTrue(paper(item), "$item")
        assertTrue(done().any { words in it }, "${done()}")
    }

    /** The bar brings him back with empty hands. */
    @Test
    fun heComesBackWithoutAnything() =
        play {
            until("What do you ask her?")
            press("all papers", nodes().first { TABLE in it.labels() && it.action() != null })
            press("back to the room", nodes().first { ROOM in it.labels() && it.action() != null })
            settle(STILL)
            assertTrue(TABLE in seen() && "Who else has a key to the shutter?" in seen())
        }

    private companion object {
        const val HATCH = "I was at her side hatch"
    }
}
