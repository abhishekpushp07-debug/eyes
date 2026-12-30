@file:Suppress("MagicNumber") // Halves and counts of what he hears.

package studio.app.book3

import android.content.res.AssetFileDescriptor
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.shadows.ShadowSoundPool
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.util.reflector.Direct
import org.robolectric.util.reflector.ForType
import org.robolectric.util.reflector.Reflector.reflector
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.engine.sitting.SittingReader
import studio.media.audio.TitleSound
import studio.platform.Settings
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What he hears when he lays a paper before the bench (P70.16), on the phone and not on a table of ours. */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [Config.NEWEST_SDK],
    application = HearingApp::class,
    qualifiers = "w360dp-h568dp-mdpi",
    shadows = [RoomEar::class, RoomAir::class],
    instrumentedPackages = ["studio.media.audio"],
)
internal class RoomSoundTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun hisPaperKnocksOnTheWoodOnce() = inTheHearing(frames) { assertEquals(1, knocks()) }

    @Test
    fun whoHasTheSoundOffHearsNothingAndIsAnsweredAllTheSame() =
        inTheHearing(frames) {
            val saved = host.scope.launch { host.graph.settings.update { it.copy(soundEnabled = false) } }
            advanceUntil("the sound is off") { saved.isCompleted }
            assertEquals(0, knocks())
        }

    /** The room of the phone is the one that sinks, and it comes back. */
    @Test
    fun theRoomFallsSilentAndIsHeardAgain() =
        TitleSound(RuntimeEnvironment.getApplication()).use { audio ->
            audio.update(Settings())
            audio.foreground(true)
            val room = RoomOnThePhone(audio)
            room.sink(SINK_MS)
            pass(SINK_MS / 2)
            assertFalse(audio.hushed, "It sinks, it is not cut")
            pass(SINK_MS / 2)
            assertTrue(audio.hushed)
            room.rise()
            pass(SINK_MS)
            assertFalse(audio.hushed)
        }

    @Test
    fun theLibraryIsHeardAfterTheQuiet() = heardAgain { leave() }

    @Test
    fun whoComesBackFromTheLibraryHearsTheEveningAgain() =
        heardAgain {
            leave()
            openParcel("The Last Word")
        }

    @Test
    fun theSettingsLeaveNoSilenceBehind() = heardAgain(toolRoads.getValue("The settings"))

    @Test
    fun aCallThatTakesAnHourLeavesNoSilenceBehind() = heardAgain(toolRoads.getValue("An hour away"))

    /** The next page after the quiet, and the last one of the evening. */
    @Test
    fun theEveningGoesOnAndEndsWithItsSounds() =
        heardAgain {
            advanceUntil("the room answers") { SittingReader(session).view(state)?.exhibits?.isNotEmpty() == true }
            rest()
            assertFalse(RoomAir.now().hushed)
            repeat(WHOLE) { if (state.interaction != null) answerWithWords(null) }
        }

    /** He lays his paper down, and in the middle of the quiet he goes [away]. */
    private fun heardAgain(away: SlicePlayer.() -> Unit) =
        inTheHearing(frames) {
            layDown()
            advanceUntil("the quiet") { RoomAir.now().hushed }
            away(this)
            advanceUntil("he hears his phone") { !RoomAir.now().hushed }
            settle(LONG)
            assertFalse(RoomAir.now().hushed)
        }

    private fun SlicePlayer.layDown() {
        repeat(WHOLE) { if (state.interaction?.prompt != QUESTION) answerWithWords(null) }
        assertEquals(QUESTION, state.interaction?.prompt)
        rest()
        for (words in listOf(PAPER, "Lay it down")) {
            press(words, nodes().last { node -> node.labels().any { words in it } && node.action() != null })
            settle(FEW)
        }
    }

    /** How often paper falls on wood while he lays one down and the room answers. */
    private fun SlicePlayer.knocks(): Int {
        val before = RoomEar.heard.size
        layDown()
        advanceUntil("the room answers") { SittingReader(session).view(state)?.exhibits?.isNotEmpty() == true }
        rest()
        val wood = activity.assets.openFd("cues/ui.paper.ogg").use { it.length }
        return RoomEar.heard.drop(before).count { it == wood }
    }

    private fun pass(ms: Int) = ShadowSystemClock.advanceBy(Duration.ofMillis(ms.toLong()))

    private companion object {
        const val QUESTION = "What do you ask her?"
        const val PAPER = "Counter receipt"
        const val SINK_MS = 120
        const val FEW = 4
        const val LONG = 40
    }
}

/** Knows every sound of the app by the length of its file, and hears which of them are played. */
@Implements(SoundPool::class)
internal class RoomEar : ShadowSoundPool() {
    private val files = mutableMapOf<Int, Long>()

    @Implementation
    fun load(
        asset: AssetFileDescriptor,
        priority: Int,
    ): Int {
        val name = "cue-${files.size}"
        Handler(Looper.getMainLooper()).post { notifyPathLoaded(name, true) }
        return super.load(name, priority).also { files[it] = asset.length }
    }

    @Implementation
    @Suppress("LongParameterList") // As Android has it.
    fun play(
        sample: Int,
        left: Float,
        right: Float,
        priority: Int,
        loop: Int,
        rate: Float,
    ): Int {
        if (left > 0 && right > 0) heard += files.getValue(sample)
        return heard.size + 1
    }

    companion object {
        val heard = mutableListOf<Long>()
    }
}

/** Knows which sound of the app plays now: the last one that came to the front. */
@Implements(TitleSound::class)
internal class RoomAir {
    @RealObject private lateinit var sound: TitleSound

    @Implementation
    fun foreground(running: Boolean) {
        if (running) front = sound
        reflector(Behind::class.java, sound).foreground(running)
    }

    @ForType(TitleSound::class)
    internal interface Behind {
        @Direct
        fun foreground(running: Boolean)
    }

    companion object {
        private var front: TitleSound? = null

        fun now(): TitleSound = checkNotNull(front) { "Nothing plays" }
    }
}
