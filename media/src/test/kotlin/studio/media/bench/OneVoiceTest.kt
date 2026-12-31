package studio.media.bench

import android.media.AudioManager
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.media.VoiceBusTest
import studio.media.audio.ClipPhase
import studio.media.audio.TitleSound
import studio.media.image.PackKey
import studio.platform.Settings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A note in its chat and the same recording on the bench, on the one voice that a title has in the app. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class OneVoiceTest {
    private val sound = TitleSound(RuntimeEnvironment.getApplication())
    private val note = VoiceBusTest.Voice()
    private lateinit var tape: FakeTransport
    private val bench =
        BenchPlayer({ silence, volume -> sound.lease(silence, volume, alone = true) }) {
            FakeTransport(pcm(10_000, 1) { _, _ -> 1_000 }, it.sides.filterNotNull()).also { made -> tape = made }
        }

    @BeforeTest
    fun aNotePlays() {
        sound.voice.attach(note) {}
        sound.update(Settings())
        sound.foreground(true)
        bench.open(BenchSound(AssetId("layers"), 10_000, listOf(BenchSide.MIDDLE)))
        noteAgain()
    }

    @AfterTest
    fun over() {
        bench.close()
        sound.close()
    }

    private fun noteAgain() {
        assertTrue(sound.prepareVoice(note))
        note.play(checkNotNull(PackKey.parse("pack://mini/note")))
    }

    /** Who is heard in the next fifth of a second. */
    private fun heard() =
        listOfNotNull(
            "note".takeIf { note.state.value.phase == ClipPhase.PLAYING },
            "bench".takeIf { tape.run(200).any { it != 0 } },
        )

    private fun focus(change: Int) =
        shadowOf(sound.app.getSystemService(AudioManager::class.java))
            .lastAudioFocusRequest.listener
            .onAudioFocusChange(change)

    /** What the page does twice a second while its strip runs unheard. */
    private fun asked() {
        sound.tick()
        if (sound.comesBack) bench.regained()
    }

    @Test
    fun whoeverBeginsToSpeakSilencesTheOther() {
        bench.shadow(0L)
        assertEquals(listOf("note"), heard(), "the layers run beside it and nobody hears them")
        bench.play()
        assertEquals(listOf("bench"), heard())
        noteAgain()
        assertEquals(listOf("note"), heard())
        assertEquals(ClipPhase.PAUSED, bench.state.value.phase)
        bench.drag(3_000L)
        assertEquals(listOf("bench"), heard(), "a finger on the strip is heard as well")
    }

    @Test
    fun aPlugThatWasPulledGivesTheVoiceToNobody() {
        bench.play()
        sound.unplug()
        assertEquals(emptyList(), heard())
        bench.play()
        assertEquals(ClipPhase.PLAYING to true, bench.state.value.run { phase to mute })
        assertEquals(emptyList(), heard())
        sound.headphones()
        assertEquals(emptyList(), heard(), "nothing bursts out")
        asked()
        assertEquals(ClipPhase.PAUSED to false, bench.state.value.run { phase to mute })
        assertEquals(emptyList(), heard())
        bench.play()
        assertEquals(listOf("bench"), heard(), "one press is enough")
    }

    @Test
    fun aCallThatIsOverGivesTheVoiceBackToNobodyWhoHadLostItBefore() {
        bench.play()
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertEquals(emptyList(), heard())
        focus(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(emptyList(), heard())
        bench.play()
        assertEquals(listOf("bench"), heard())
    }

    /** The call came while the note still played. He has pressed Play on the bench since then, and that is what he wants to hear. */
    @Test
    fun theNoteThatACallInterruptedStaysSilentOnceTheBenchWasAskedToPlay() {
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        bench.play()
        assertEquals(emptyList(), heard())
        focus(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(emptyList(), heard())
        asked()
        bench.play()
        assertEquals(listOf("bench"), heard())
    }

    /**
     * A phone call that was there before the title gives no sound away and never says so. The strip is all there is then: it has
     * to run on, or he sees half a second of it at a time.
     */
    @Test
    fun aCallThatWasThereFirstLetsTheSilentStripRun() {
        sound.foreground(false)
        sound.foreground(true)
        shadowOf(sound.app.getSystemService(AudioManager::class.java))
            .setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        bench.play()
        assertEquals(ClipPhase.PLAYING to true, bench.state.value.run { phase to mute })
        repeat(3) { asked() }
        assertEquals(ClipPhase.PLAYING to true, bench.state.value.run { phase to mute })
        assertEquals(emptyList(), heard())
        shadowOf(sound.app.getSystemService(AudioManager::class.java))
            .setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        bench.pause()
        bench.play()
        assertEquals(listOf("bench"), heard(), "the call is over, and he asks again")
    }

    /** The strip is his while he holds it, whatever the phone does meanwhile. The next touch asks for the voice again. */
    @Test
    fun aCallOrAPulledPlugUnderTheFingerLeavesItTheStripAndTheNextTouchIsHeard() {
        val calls = { focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) } to { focus(AudioManager.AUDIOFOCUS_GAIN) }
        for ((comes, goes) in listOf(calls, sound::unplug to sound::headphones)) {
            bench.drag(3_000L)
            assertEquals(listOf("bench"), heard())
            comes()
            assertEquals(emptyList(), heard())
            bench.drag(3_400L)
            assertEquals(emptyList(), heard())
            assertEquals(
                3_400L to true,
                bench.positionMs to bench.state.value.mute,
                "it goes along and says why it is silent",
            )
            goes()
            asked()
            bench.drag(3_500L)
            assertEquals(emptyList(), heard(), "nothing bursts out under a finger that looks")
            bench.drop()
            asked()
            assertEquals(ClipPhase.PAUSED to false, bench.state.value.run { phase to mute })
            bench.drag(3_600L)
            assertEquals(listOf("bench"), heard())
            bench.drop()
        }
    }

    /** He started music in the shade above the game. The game never left the glass: whoever presses Play in it wants it back. */
    @Test
    fun whoeverPressesPlayAfterAnotherAppTookTheSoundForGoodIsHeard() {
        val system = shadowOf(sound.app.getSystemService(AudioManager::class.java))
        for ((who, press) in listOf("bench" to bench::play, "note" to ::noteAgain)) {
            bench.play()
            focus(AudioManager.AUDIOFOCUS_LOSS)
            sound.speaking(false)
            assertEquals(emptyList(), heard(), "nothing of ours comes back by itself")
            press()
            assertEquals(listOf(who), heard())
        }
        focus(AudioManager.AUDIOFOCUS_LOSS)
        system.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        bench.play()
        assertEquals(emptyList(), heard(), "the phone is asked, and it may say no")
        assertTrue(bench.state.value.mute)
    }
}
