package studio.app.book3

import android.media.AudioManager
import android.view.accessibility.AccessibilityManager
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.StudioApp
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = WalkPhone::class,
    qualifiers = "w360dp-h640dp-mdpi",
    shadows = [SilentFile::class, SilentCodec::class, SteadyTrack::class],
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class BenchWalkTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun withSound() =
        walk("sound") {
            hearsTheRumble()

            ask("cut")
            touch("Play")
            wait(7.5)
            touch("Pause")
            pull("Voice", 1f, 0f)
            pull("Behind", 1f, 0f)
            see("only the room, and the gap in it")
            under(6.4)
            answerWithThePin("Then somebody took it out.")

            turnsTheHeadAndLaysTheBell()

            ask("rooms")
            touch("Una, 3 Mar, 17:05")
            wait(0.6)
            see("the hum breaks off at the seam")
            touch("Una, 3 Mar, 17:03")
            wait(0.6)
            see("the hum runs on")
            touch("Hear them in turn")
            wait(3.0)
            touch("This is it")
            answered("On the porch. Not in any mill.")

            last()
        }

    @Test
    fun withTheSoundOff() =
        walk("silent", loud = false) {
            readsTheRumble()

            ask("cut")
            touch("Play")
            wait(15.0)
            wonder(
                "Heard to the end. Something behind the voice, it says from the first " +
                    "second to the last, and nothing of a gap.",
            )
            pull("Voice", 1f, 0f)
            playUntil("The hum trips")
            see("the gap stands to the left of the line")
            under(6.4)
            answerWithThePin("Then somebody took it out.")

            ask("side")
            playUntil("A deep voice")
            see("the words stand on the left")
            answerFromTheLeft()

            ask("hour")
            pull("Voice", 1f, 0f)
            playUntil("One heavy stroke")
            layTheBell()

            ask("rooms")
            touch("Una, 3 Mar, 17:05")
            wait(0.6)
            see("another hum, in words")
            touch("Una, 3 Mar, 17:03")
            wait(0.6)
            see("the same hum, in words")
            touch("This is it")
            answered("On the porch. Not in any mill.")

            last()
        }

    private fun kept() =
        (RuntimeEnvironment.getApplication() as StudioApp)
            .graph.settings.state.value

    /** Only what a reader says, and only its two gestures. */
    @Test
    fun withClosedEyes() =
        walk("reader", reader = true) {
            ask("rumble")
            check(swipeUntil("A long rumble with"))
            see("the voice hides where it begins")
            press("Voice")
            check(swipeUntil("A long rumble with"))
            press("Mark here")
            press("This is it")
            answered("The slow train. It goes past my porch")

            feelsForTheCut()

            ask("side")
            check(swipeUntil("Voice, left: A deep voice"))
            swipe("Turn your head", up = false)
            wait(0.6)
            press("From the left")
            answered("Then the other one holds the phone.")

            ask("hour")
            press("Voice")
            check(swipeUntil("One heavy stroke"))
            press("The big bell")
            press("This is it: 16:")
            answered("An hour before it reached me.")

            ask("rooms")
            press("Una, 3 Mar, 17:05")
            see("another hum, in words")
            press("Una, 3 Mar, 17:03")
            see("the same hum, in words")
            press("This is it")
            answered("On the porch. Not in any mill.")

            last()
        }

    /** A phone that has the story and its notes, but neither the layers nor their pictures. */
    @Test
    fun withoutTheFilesOfTheBench() =
        walk("no-files", whole = false) {
            ask("rumble")
            check(shows("The recording cannot be played here")) { "Nobody says why nothing can be played" }
            pull("Voice", 1f, 0f)
            under(5.7)
            see("the words are enough")
            answerWithThePin("The slow train. It goes past my porch")

            ask("cut")
            pull("Voice", 1f, 0f)
            under(6.4)
            answerWithThePin("Then somebody took it out.")

            ask("side")
            under(1.0)
            answerFromTheLeft()

            ask("hour")
            under(9.6)
            layTheBell()

            ask("rooms")
            touch("Una, 3 Mar, 17:03")
            wait(0.6)
            see("two empty halves and their words")
            touch("This is it")
            answered("On the porch. Not in any mill.")

            last()
        }

    private fun BenchWalk.hearsTheRumble() {
        ask("rumble")
        touch(RUMBLE)
        see("the whole question")
        touch(RUMBLE)
        back()
        see("back in the chat")
        touch(RUMBLE)
        touch("TAPE")
        wait(0.8)
        touch("Play")
        wait(3.2)
        touch("Pause")
        touch("Mark here")
        wait(0.6)
        touch("This is it")
        check(shows("Not this one. Try another.")) { "A wrong place is answered in the words of a search" }
        wait(2.2)
        see("one of the plates moved by itself, so I try the one that is in my way")
        assertEquals(listOf(true, false), listOf(kept().knowsFaders, kept().knowsHead), "the plates were shown")
        pull("Voice", 1f, 0f)
        under(5.7)
        answerWithThePin("The slow train. It goes past my porch")
    }

    private fun BenchWalk.turnsTheHeadAndLaysTheBell() {
        ask("side")
        touch("Play")
        wait(2.0)
        see("there is no key, but it says that my head can turn")
        pullTheHead(-60f)
        wonder("It turns a little under the finger, and nothing comes of it.")
        assertTrue(kept().knowsHead)
        answerFromTheLeft()

        ask("hour")
        under(9.6)
        layTheBell()
    }

    private fun BenchWalk.readsTheRumble() {
        ask("rumble")
        playUntil("Something behind the voice")
        pull("Voice", 1f, 0f)
        playUntil("A long rumble with")
        see("he stopped when the words came, and the strip went back to where they began")
        answerWithThePin("The slow train. It goes past my porch")
    }

    private fun BenchWalk.feelsForTheCut() {
        ask("cut")
        press("Voice")
        check(swipeUntil("The hum trips")) { "It lasts six tenths of a second, and no swipe may pass over it" }
        press("Mark here")
        press("This is it")
        answered("Then somebody took it out.")
    }

    private fun walk(
        name: String,
        loud: Boolean = true,
        reader: Boolean = false,
        whole: Boolean = true,
        steps: BenchWalk.() -> Unit,
    ) {
        val phone = RuntimeEnvironment.getApplication()
        if (loud) phone.getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_MUSIC, 5, 0)
        shadowOf(phone.getSystemService(AccessibilityManager::class.java)).run {
            setEnabled(reader)
            setTouchExplorationEnabled(reader)
        }
        if (!whole) phone.install("titles/p62")
        SlicePlayer(frames).use { player ->
            val walk = BenchWalk(player, name)
            walk.enter()
            if (!whole) phone.forgetTheLayers(player.title)
            walk.steps()
        }
    }

    private companion object {
        const val RUMBLE = "TAPE · A long rumble"
    }
}
