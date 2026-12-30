package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.ui.phone.speech.PoliteReader
import studio.ui.phone.speech.PoliteReader.Event
import studio.ui.phone.speech.SpokenA11y
import studio.ui.phone.speech.SpokenA11yHost
import studio.ui.phone.speech.SpokenA11yHost.Settings
import studio.ui.phone.speech.SpokenA11yHost.Signal
import studio.ui.phone.speech.SpokenOutput
import studio.ui.phone.speech.SpokenVoice
import studio.ui.phone.speech.SpeechEvent
import studio.ui.phone.speech.VoiceSink
import studio.ui.phone.speech.VoiceTransport
import studio.ui.phone.speech.VoiceTransport.Event as TransportEvent
import studio.ui.phone.speech.SpokenA11y.Command
import studio.ui.phone.speech.SpokenA11y.Display
import studio.ui.phone.speech.SpokenA11y.Line
import studio.ui.phone.speech.SpokenA11y.Part
import studio.ui.phone.speech.SpokenA11y.PlayVoice
import studio.ui.phone.speech.SpokenA11y.Playback
import studio.ui.phone.speech.SpokenA11y.ReadPolitely
import studio.ui.phone.speech.SpokenA11y.Stop
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.Continuation
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

class SpokenA11yTest {
    private val policy = SpokenA11y(readerOn = true, soundOn = true)
    private val line = Line(1, "caption", voiced = true)
    private val described = line.copy(sounds = listOf("bell"))

    // The fake reader holds the audio path until an explicit completion. Any overlap fails immediately.
    private var speaking: Playback? = null
    private val events = mutableListOf<String>()

    private fun apply(commands: List<Command>) {
        for (command in commands) {
            when (command) {
                is Display -> events.add("show ${command.text}")
                is Playback -> {
                    assertNull(speaking)
                    speaking = command
                    when (command) {
                        is PlayVoice -> events.add("voice ${command.occurrence}")
                        is ReadPolitely -> events.add("polite ${command.text}")
                    }
                }
                is Stop -> {
                    assertSame(speaking, command.playback)
                    speaking = null
                    events.add("stop")
                }
            }
        }
    }

    private fun finish(): Playback {
        val completed = checkNotNull(speaking)
        speaking = null
        apply(policy.finished(completed))
        return completed
    }

    @Test
    fun playingVoiceKeepsCaptionVisibleAndSilentAcrossFocusRecomposition() {
        apply(policy.present(line))
        val voice = speaking as PlayVoice
        repeat(3) { apply(policy.present(line)) }
        assertSame(voice, speaking)
        finish()
        apply(policy.output(readerOn = true, soundOn = false))
        assertEquals(listOf("show caption", "voice 1"), events)
    }

    @Test
    fun silentAndUnvoicedLinesReadOncePerOccurrence() {
        apply(policy.output(readerOn = true, soundOn = false))
        apply(policy.present(line))
        apply(policy.present(line))
        finish()
        apply(policy.output(readerOn = true, soundOn = true))
        apply(policy.present(line.copy(occurrence = 2, voiced = false)))
        finish()
        assertEquals(listOf("show caption", "polite caption", "show caption", "polite caption"), events)
    }

    @Test
    fun describedSoundFinishesBeforeVoiceEvenOnDuplicateCallbacks() {
        apply(policy.present(described))
        assertEquals(listOf("show bell", "polite bell"), events)
        val old = finish()
        apply(policy.finished(old))
        apply(policy.present(described))
        assertEquals(listOf("show bell", "polite bell", "show caption", "voice 1"), events)
    }

    @Test
    fun mutedDuringDescriptionAnnouncesSoundsThenLineWithoutPlayback() {
        val sounds = mutableListOf("bell", "chime")
        apply(policy.present(line.copy(sounds = sounds)))
        sounds.clear()
        apply(policy.output(readerOn = true, soundOn = false))
        val first = finish()
        apply(policy.finished(first))
        finish()
        assertEquals(
            listOf("show bell", "polite bell", "show chime", "polite chime", "show caption", "polite caption"),
            events,
        )
        assertEquals(Part.LINE, (speaking as ReadPolitely).part)
    }

    @Test
    fun muteStopsVoiceBeforeCaptionAndUnmuteCannotRestartIt() {
        apply(policy.present(line))
        val voice = speaking as PlayVoice
        repeat(2) { apply(policy.output(readerOn = true, soundOn = false)) }
        apply(policy.finished(voice))
        apply(policy.output(readerOn = true, soundOn = true))
        assertEquals(listOf("show caption", "voice 1", "stop", "polite caption"), events)
    }

    @Test
    fun failedVoiceFallsBackExactlyOnce() {
        apply(policy.present(line))
        val voice = speaking as PlayVoice
        repeat(2) { apply(policy.voiceUnavailable(voice)) }
        assertEquals(listOf("show caption", "voice 1", "stop", "polite caption"), events)
    }

    @Test
    fun skipDuringEitherPlaybackCannotRestartTheLine() {
        for (item in listOf(line, described.copy(occurrence = 2))) {
            apply(policy.present(item))
            val token = checkNotNull(speaking)
            repeat(2) { apply(policy.skip(item.occurrence)) }
            apply(policy.finished(token))
            apply(policy.present(item))
            assertNull(speaking)
        }
        assertEquals(listOf("show caption", "voice 1", "stop", "show bell", "polite bell", "stop"), events)
    }

    @Test
    fun newerLineRejectsStaleSkipPresentationAndReaderCompletion() {
        apply(policy.present(described))
        val old = checkNotNull(speaking)
        apply(policy.present(line.copy(occurrence = 3)))
        apply(policy.skip(1))
        apply(policy.present(line.copy(occurrence = 2)))
        apply(policy.finished(old))
        assertEquals(listOf("show bell", "polite bell", "stop", "show caption", "voice 3"), events)
    }

    @Test
    fun readerOffShowsDescriptionsAndCaptionsWithoutAnnouncements() {
        apply(policy.output(readerOn = false, soundOn = true))
        apply(policy.present(described))
        finish()
        apply(policy.output(readerOn = false, soundOn = false))
        apply(policy.present(described.copy(occurrence = 2)))
        assertEquals(listOf("show bell", "show caption", "voice 1", "show bell", "show caption"), events)
    }

    @Test
    fun disablingReaderDuringSoundCancelsBeforeVoiceAndIgnoresLateCompletion() {
        apply(policy.present(described))
        val token = checkNotNull(speaking)
        apply(policy.output(readerOn = false, soundOn = true))
        apply(policy.output(readerOn = true, soundOn = true))
        assertTrue(policy.finished(token).isEmpty())
        assertEquals(listOf("show bell", "polite bell", "stop", "show caption", "voice 1"), events)
    }

    @Test
    fun invalidNextLineLeavesTheCurrentPlaybackIntact() {
        apply(policy.present(line))
        assertThrows(IllegalArgumentException::class.java) {
            policy.present(line.copy(occurrence = 2, sounds = listOf(" ")))
        }
        assertEquals(listOf(Stop(speaking!!)), policy.skip(1))
    }
}

class SpokenA11yHostTest {
    private val line = Line(1, "caption", voiced = true)
    private val described = line.copy(sounds = listOf("bell"))
    private var held: Playback? = null
    private var callback: (Command) -> Unit = {}
    private val events = mutableListOf<String>()
    private var emitting = false
    private val host = SpokenA11yHost(readerOn = true, soundOn = true, ::record)
    private lateinit var report: (Signal) -> Unit
    private lateinit var silent: () -> Unit
    private var probe: (Playback) -> Signal? = { null }
    private var withdraw: (PlayVoice) -> Boolean = { false }
    private val connected = SpokenA11yHost(true, true, object : SpokenA11yHost.Output {
        override fun withdrawQueued(voice: PlayVoice) = withdraw(voice)

        override fun display(command: Display) = record(command)

        override fun start(token: Playback, report: (Signal) -> Unit) {
            this@SpokenA11yHostTest.report = report
            record(token)
        }

        override fun cut(token: Playback, silent: () -> Unit) {
            this@SpokenA11yHostTest.silent = silent
            record(Stop(token))
        }

        override fun status(token: Playback) = probe(token)
    })

    private fun record(command: Command) {
        check(!emitting) { "Nested dispatch" }
        emitting = true
        when (command) {
            is Display -> events.add("show ${command.text}")
            is Playback -> {
                assertNull(held)
                held = command
                events.add(if (command is ReadPolitely) "read ${command.text}" else "voice ${command.occurrence}")
            }
            is Stop -> {
                assertSame(held, command.playback)
                events.add("cut")
            }
        }
        callback(command)
        emitting = false
    }

    private fun finish(signal: Signal) {
        checkNotNull(held)
        held = null
        report(signal)
    }

    private fun end(): Playback {
        val token = checkNotNull(held)
        held = null
        host.ended(token)
        return token
    }

    @Test
    fun replacementDuringQueuedWithdrawalRetiresOnlyTheOldVoice() {
        connected.present(line)
        val old = report
        withdraw = { voice ->
            assertSame(held, voice)
            held = null
            connected.output(readerOn = true, soundOn = false)
            connected.present(line.copy(occurrence = 2))
            true
        }
        connected.setAttached(1, false)
        connected.setAttached(1, true)
        old(Signal.NOT_STARTED)
        assertEquals(listOf("show caption", "voice 1", "show caption", "read caption"), events)
        assertEquals(2L, (held as ReadPolitely).occurrence)
    }

    @Test
    fun replacementDuringRefusedWithdrawalCutsTheOldVoiceBeforeStartingTheNext() {
        connected.present(line)
        withdraw = {
            connected.present(line.copy(occurrence = 2))
            false
        }
        connected.setAttached(1, false)
        assertEquals(listOf("show caption", "voice 1", "cut"), events)
        finish(Signal.CANCELLED)
        silent()
        assertEquals(listOf("show caption", "voice 2"), events.drop(3))
    }

    @Test
    fun reattachingInsideRefusedWithdrawalRecoversTheMissedCancellation() {
        connected.present(line)
        val old = report
        withdraw = {
            connected.setAttached(1, true)
            false
        }
        probe = {
            assertSame(held, it)
            held = null
            Signal.CANCELLED
        }
        connected.setAttached(1, false)
        old(Signal.FINISHED)
        assertEquals(listOf("show caption", "voice 1", "read caption"), events)
        assertTrue(held is ReadPolitely)
    }

    @Test
    fun focusLostDuringSuccessfulWithdrawalCannotRestartTheVoiceOnReturn() {
        connected.present(line)
        val old = report
        withdraw = {
            old(Signal.AUDIO_FOCUS_LOST)
            held = null
            true
        }
        connected.setAttached(1, false)
        assertEquals(listOf("show caption", "voice 1"), events)
        connected.setAttached(1, true)
        old(Signal.NOT_STARTED)
        connected.present(line)
        assertEquals(listOf("show caption", "voice 1", "read caption"), events)
        assertTrue(held is ReadPolitely)
    }

    @Test
    fun naturalEndDuringRefusedWithdrawalWinsOverFocusLossAndLateCancellation() {
        connected.present(line)
        val old = report
        withdraw = {
            old(Signal.AUDIO_FOCUS_LOST)
            finish(Signal.FINISHED)
            connected.setAttached(1, true)
            false
        }
        connected.setAttached(1, false)
        connected.present(line.copy(occurrence = 2))
        old(Signal.CANCELLED)
        connected.skip(2)
        assertEquals(listOf("show caption", "voice 1", "show caption", "voice 2", "cut"), events)
        assertEquals(2L, (held as PlayVoice).occurrence)
    }

    @Test
    fun inlineWithdrawalReceiptAfterReaderInterruptionRetriesOnlyTheQueuedVoice() {
        connected.present(described)
        val reader = report
        connected.output(readerOn = false, soundOn = true)
        connected.output(readerOn = true, soundOn = true)
        finish(Signal.CANCELLED)
        val old = report
        withdraw = { voice ->
            assertSame(held, voice)
            finish(Signal.NOT_STARTED)
            connected.setAttached(1, true)
            true
        }
        connected.setAttached(1, false)
        reader(Signal.FINISHED)
        old(Signal.CANCELLED)
        assertEquals(listOf("show bell", "read bell", "cut", "show caption", "voice 1", "voice 1"), events)
        assertTrue(held is PlayVoice)
        connected.present(described.copy(occurrence = 2))
        old(Signal.FINISHED)
        assertEquals("cut", events.last())
        finish(Signal.CANCELLED)
        assertEquals(listOf("show bell", "read bell"), events.drop(7))
        assertEquals(2L, (held as ReadPolitely).occurrence)
    }

    @Test
    fun losingFocusAfterInlineWithdrawalReceiptStillRevokesTheRetry() {
        connected.present(line)
        val old = report
        withdraw = {
            finish(Signal.NOT_STARTED)
            old(Signal.AUDIO_FOCUS_LOST)
            true
        }
        connected.setAttached(1, false)
        connected.setAttached(1, true)
        old(Signal.FINISHED)
        assertEquals(listOf("show caption", "voice 1", "read caption"), events)
        assertTrue(held is ReadPolitely)
    }

    @Test
    fun muteWaitsForFadeEndAndLateFailureCannotCutTheReader() {
        host.present(line)
        val voice = held as PlayVoice
        repeat(2) { host.output(readerOn = true, soundOn = false) }
        assertEquals(listOf("show caption", "voice 1", "cut"), events)
        end()
        host.voiceUnavailable(voice)
        host.ended(voice)
        assertEquals(listOf("show caption", "voice 1", "cut", "read caption"), events)
    }

    @Test
    fun repeatedReplacementDuringCutDropsUnstartedDescriptionsAndStaleSkips() {
        host.present(described)
        host.present(described.copy(occurrence = 2))
        host.present(line.copy(occurrence = 3))
        host.skip(2)
        host.present(described.copy(occurrence = 2))
        val old = end()
        host.ended(old)
        assertEquals(listOf("show bell", "read bell", "cut", "show caption", "voice 3"), events)
    }

    @Test
    fun skipPendingLineDuringCutLeavesNoDeferredPlayback() {
        host.present(line)
        host.present(described.copy(occurrence = 2))
        host.skip(2)
        end()
        assertNull(held)
        assertEquals(listOf("show caption", "voice 1", "cut"), events)
    }

    @Test
    fun repeatedTextStillRequiresEachDistinctSpeechEnd() {
        host.present(described.copy(sounds = listOf("bell", "bell")))
        val first = end()
        host.ended(first)
        assertEquals(listOf("show bell", "read bell", "show bell", "read bell"), events)
        end()
        assertTrue(held is PlayVoice)
    }

    @Test
    fun synchronousFailureAndStopCompletionAreSerialized() {
        callback = {
            if (it is PlayVoice) host.voiceUnavailable(it)
            if (it is Stop) end()
        }
        host.present(line)
        assertEquals(listOf("show caption", "voice 1", "cut", "read caption"), events)
    }

    @Test
    fun skipFromDisplayPreventsVoiceStart() {
        callback = { if (it is Display) host.skip(it.occurrence) }
        host.present(line)
        assertEquals(listOf("show caption"), events)
    }

    @Test
    fun immediateReaderCallbacksDrainWithoutRecursion() {
        callback = { if (it is ReadPolitely) end() }
        host.present(line.copy(sounds = List(1_000) { "tick" }))
        assertEquals(1_000, events.count { it == "read tick" })
        assertEquals("voice 1", events.last())
    }

    @Test
    fun mutedReplacementWhileStoppingRetainsOnlyThePoliteCaption() {
        host.present(line)
        host.present(line.copy(occurrence = 2, caption = "second"))
        host.output(readerOn = true, soundOn = false)
        end()
        assertEquals(listOf("show caption", "voice 1", "cut", "show second", "read second"), events)
    }

    @Test
    fun enablingTheReaderWhileTheOldVoiceFadesReadsEachPendingSoundThenTheMutedCaption() {
        host.output(readerOn = false, soundOn = true)
        host.present(line)
        host.output(readerOn = false, soundOn = false)
        val sounds = mutableListOf("bell", "tick")
        host.present(line.copy(occurrence = 2, caption = "second", sounds = sounds))
        sounds.clear()
        repeat(2) { host.output(readerOn = true, soundOn = false) }
        assertEquals(listOf("show caption", "voice 1", "cut"), events)
        end()
        assertEquals(listOf("show bell", "read bell"), events.drop(3))
        end()
        end()
        end()
        assertEquals(listOf("show tick", "read tick", "show second", "read second"), events.drop(5))
    }

    @Test
    fun unmutingBeforeTheFirstDisplayUsesVoiceAndSuppressesThePendingCaption() {
        host.present(line)
        host.output(readerOn = true, soundOn = false)
        host.present(line.copy(occurrence = 2, caption = "second"))
        host.output(readerOn = true, soundOn = true)
        end()
        assertEquals(listOf("show caption", "voice 1", "cut", "show second", "voice 2"), events)
    }

    @Test
    fun invalidReplacementCannotRetirePendingLineAndSkippedLinesStayRetired() {
        host.present(line)
        host.present(described.copy(occurrence = 2))
        assertThrows(IllegalArgumentException::class.java) {
            host.present(line.copy(occurrence = 3, caption = " "))
        }
        end()
        assertEquals("read bell", events.last())
        host.present(line.copy(occurrence = 3))
        host.skip(3)
        host.output(readerOn = true, soundOn = false)
        host.present(line.copy(occurrence = 3))
        end()
        assertNull(held)
        assertEquals(listOf("show caption", "voice 1", "cut", "show bell", "read bell", "cut"), events)
    }

    @Test
    fun callbackOrdersDescriptionBeforeVoiceAndMutedCaption() {
        connected.present(described)
        report(Signal.AUDIO_FOCUS_LOST)
        finish(Signal.FINISHED)
        repeat(2) { connected.present(described) }
        finish(Signal.FINISHED)
        connected.output(readerOn = true, soundOn = false)
        connected.present(described.copy(occurrence = 2))
        finish(Signal.FINISHED)
        assertEquals(
            listOf("show bell", "read bell", "show caption", "voice 1",
                "show bell", "read bell", "show caption", "read caption"),
            events,
        )
    }

    @Test
    fun synchronousRejectedVoiceReadsOnceWithoutWaitingForAnImpossibleCut() {
        callback = { if (it is PlayVoice) finish(Signal.NOT_STARTED) }
        connected.present(line)
        connected.present(line)
        finish(Signal.FINISHED)
        connected.output(readerOn = false, soundOn = true)
        connected.present(line.copy(occurrence = 2))
        assertNull(held)
        assertEquals(listOf("show caption", "voice 1", "read caption", "show caption", "voice 2"), events)
    }

    @Test
    fun failedStartWaitsForSilenceAndLateCallbacksCannotCutFallback() {
        connected.present(line)
        val voice = report
        repeat(2) { voice(Signal.FAILED) }
        assertEquals(listOf("show caption", "voice 1", "cut"), events)
        held = null
        silent()
        for (signal in Signal.entries) voice(signal)
        silent()
        assertTrue(held is ReadPolitely)
        assertEquals(listOf("show caption", "voice 1", "cut", "read caption"), events)
    }

    @Test
    fun lostAudioFocusCutsOnceAndCancellationCanConfirmSilenceBeforeCutReturns() {
        connected.present(line)
        repeat(2) { report(Signal.AUDIO_FOCUS_LOST) }
        finish(Signal.CANCELLED)
        silent()
        assertEquals(listOf("show caption", "voice 1", "cut", "read caption"), events)
    }

    @Test
    fun cancellationOfCurrentVoiceFallsBackButSkippedAndReplacedVoicesStayRetired() {
        connected.present(line)
        finish(Signal.CANCELLED)
        finish(Signal.FINISHED)
        connected.present(line.copy(occurrence = 2))
        connected.skip(2)
        finish(Signal.CANCELLED)
        connected.present(line.copy(occurrence = 3))
        connected.present(line.copy(occurrence = 4))
        finish(Signal.NOT_STARTED)
        assertEquals(4L, (held as PlayVoice).occurrence)
        assertEquals(listOf("read caption"), events.filter { it.startsWith("read") })
        assertEquals(2, events.count { it == "cut" })
    }

    @Test
    fun failedReaderCutsBeforeNextSoundAndRejectedReadDoesNotBlockVoice() {
        connected.present(line.copy(sounds = listOf("bell", "tick")))
        val first = report
        first(Signal.FAILED)
        assertEquals(listOf("show bell", "read bell", "cut"), events)
        finish(Signal.CANCELLED)
        first(Signal.FAILED)
        finish(Signal.NOT_STARTED)
        assertEquals(
            listOf("show bell", "read bell", "cut", "show tick", "read tick", "show caption", "voice 1"),
            events,
        )
    }

    @Test
    fun missedFadeCallbackWaitsForIndependentSilenceBeforeFallback() {
        connected.present(line)
        val voice = held as PlayVoice
        val late = report
        connected.output(readerOn = true, soundOn = false)
        repeat(3) { connected.reconcile() }
        assertEquals(listOf("show caption", "voice 1", "cut"), events)
        held = null
        probe = { if (it === voice) Signal.CANCELLED else null }
        repeat(2) { connected.reconcile() }
        silent()
        late(Signal.FAILED)
        assertTrue(held is ReadPolitely)
        assertEquals(listOf("show caption", "voice 1", "cut", "read caption"), events)
    }

    @Test
    fun recoveredDescriptionCannotReleaseAnotherWithIdenticalText() {
        connected.present(line.copy(sounds = listOf("bell", "bell")))
        val first = held as ReadPolitely
        val late = report
        held = null
        probe = { if (it === first) Signal.FINISHED else null }
        repeat(2) { connected.reconcile() }
        late(Signal.FINISHED)
        assertEquals(listOf("show bell", "read bell", "show bell", "read bell"), events)
        finish(Signal.FINISHED)
        assertTrue(held is PlayVoice)
    }

    @Test
    fun uncertainOutcomeCutsOnlyOnceAndRetiredRequestsStaySkipped() {
        connected.present(line)
        probe = { Signal.FAILED }
        repeat(3) { connected.reconcile() }
        connected.present(described.copy(occurrence = 2))
        connected.skip(2)
        held = null
        var queries = 0
        probe = {
            queries++
            Signal.FINISHED
        }
        repeat(2) { connected.reconcile() }
        assertEquals(1, queries)
        assertNull(held)
        assertEquals(listOf("show caption", "voice 1", "cut"), events)
    }

    @Test
    fun callbackDuringProbeWinsAndNextStartWaitsUntilProbeReturns() {
        connected.present(described)
        probe = {
            assertSame(held, it)
            connected.reconcile()
            finish(Signal.FINISHED)
            assertNull(held)
            Signal.FAILED
        }
        connected.reconcile()
        assertTrue(held is PlayVoice)
        assertEquals(listOf("show bell", "read bell", "show caption", "voice 1"), events)
    }
}

class SpokenOutputTest {
    private val line = Line(1, "caption", voiced = true)
    private val events = mutableListOf<String>()
    private val callbacks = mutableListOf<(Signal) -> Unit>()
    private val stopped = mutableListOf<() -> Unit>()
    private var probe: () -> Signal? = { null }

    private fun playing(report: (Signal) -> Unit): SpokenOutput.Request {
        callbacks.add(report)
        return SpokenOutput.Request(status = { probe() }) { fade, silent ->
            events.add("stop $fade")
            stopped.add(silent)
        }
    }

    private val host = SpokenA11yHost(true, true, SpokenOutput(
        show = { events.add("show ${it.text}") },
        readPolitely = { read, report ->
            events.add("polite ${read.text}")
            playing(report)
        },
        speak = { id, report ->
            events.add("voice $id")
            playing(report)
        },
    ))

    @Test
    fun focusLossAfterInlineWithdrawalThroughSpokenOutputStillBlocksRetry() {
        val connected = SpokenA11yHost(true, true, SpokenOutput(
            show = { events.add("show ${it.text}") },
            readPolitely = { read, report ->
                events.add("polite ${read.text}")
                playing(report)
            },
            speak = { id, report ->
                events.add("voice $id")
                callbacks.add(report)
                SpokenOutput.Request(queued = { true }) { _, silent ->
                    report(Signal.NOT_STARTED)
                    report(Signal.AUDIO_FOCUS_LOST)
                    silent()
                }
            },
        ))
        connected.present(line)
        connected.setAttached(1, false)
        connected.setAttached(1, true)
        assertEquals(listOf("show caption", "voice 1", "polite caption"), events)
        callbacks.first()(Signal.FINISHED)
        connected.skip(1)
        assertEquals("stop 0", events.last())
        stopped.single()()
        connected.present(line.copy(occurrence = 2))
        callbacks.first()(Signal.AUDIO_FOCUS_LOST)
        assertEquals(listOf("show caption", "voice 2"), events.drop(4))
    }

    @Test
    fun politeDescriptionEndsBeforeVoiceAndMuteWaitsForTheFade() {
        host.present(line.copy(sounds = listOf("bell")))
        assertEquals(listOf("show bell", "polite bell"), events)
        callbacks.single()(Signal.FINISHED)
        host.present(line)
        host.output(readerOn = true, soundOn = false)
        host.reconcile()
        assertEquals(listOf("show bell", "polite bell", "show caption", "voice 1", "stop 30"), events)
        stopped.single()()
        callbacks[1](Signal.FAILED)
        stopped.single()()
        assertEquals(listOf("polite caption"), events.drop(5))
    }

    @Test
    fun skipCancelsReaderWithoutFadeAndLateAckCannotReleaseTheReplacement() {
        host.present(line.copy(voiced = false))
        host.skip(1)
        host.present(line.copy(occurrence = 2))
        assertEquals(listOf("show caption", "polite caption", "stop 0"), events)
        callbacks.first()(Signal.CANCELLED)
        stopped.first()()
        host.skip(2)
        assertEquals(listOf("show caption", "voice 2", "stop 30"), events.drop(3))
    }

    @Test
    fun lostCutCallbackCanRecoverAndAProbeCannotOverwriteSynchronousCompletion() {
        host.present(line)
        callbacks.single()(Signal.AUDIO_FOCUS_LOST)
        probe = { Signal.CANCELLED }
        host.reconcile()
        host.present(line.copy(occurrence = 2))
        probe = {
            stopped.last()()
            Signal.FAILED
        }
        host.reconcile()
        host.skip(2)
        assertEquals(
            listOf("show caption", "voice 1", "stop 30", "polite caption", "stop 0",
                "show caption", "voice 2", "stop 30"),
            events,
        )
    }

    @Test
    fun heldPathReadsOnceAndInlineCompletionDoesNotRetainTheOldReader() {
        val inline = SpokenA11yHost(true, true, SpokenOutput(
            show = {},
            readPolitely = { read, report ->
                events.add(read.text)
                report(Signal.FINISHED)
                SpokenOutput.Request { _, _ -> error("already finished") }
            },
            speak = { _, _ -> null },
        ))
        inline.present(line)
        inline.present(line)
        inline.present(line.copy(occurrence = 2, caption = "next"))
        assertEquals(listOf("caption", "next"), events)
    }
}

class SpokenSurfaceTest {
    internal class Ui : AbstractCoroutineContextElement(ContinuationInterceptor), ContinuationInterceptor {
        private val tasks = ArrayDeque<() -> Unit>()
        var afterDispatch: () -> Unit = {}
        override fun <T> interceptContinuation(continuation: Continuation<T>) = object : Continuation<T> {
            override val context = continuation.context
            override fun resumeWith(result: Result<T>) {
                tasks.addLast { continuation.resumeWith(result) }
                afterDispatch()
            }
        }

        val pending: Int get() = tasks.size
        fun runNext() = tasks.removeFirst()()
        fun drain() {
            while (tasks.isNotEmpty()) runNext()
        }
    }

    private val ui = Ui()
    private val events = mutableListOf<String>()
    private var held: String? = null
    private var now = 0
    private var deadline: Int? = null
    private lateinit var returned: Continuation<Signal>
    private lateinit var reader: (Signal) -> Unit
    private lateinit var cut: () -> Unit

    private fun surface(name: String, index: Int, marks: List<Int>) = SpokenOutput(
        show = { events.add("$name show ${it.text}") },
        readPolitely = { read, report ->
            assertNull(held)
            held = name
            events.add("$name polite ${read.text}")
            reader = report
            SpokenOutput.Request { fade, silent ->
                assertEquals(0, fade)
                events.add("$name cancel")
                cut = silent
            }
        },
        speak = { _, report ->
            val request = SpokenOutput.Request(status = {
                assertEquals(name, held)
                if (deadline?.let { now >= it } == true) {
                    held = null
                    Signal.CANCELLED
                } else null
            }) { fade, silent ->
                assertEquals(name, held)
                events.add("$name fade $fade")
                deadline = now + fade
                cut = silent
            }
            request.start(ui, report) {
                assertNull(held)
                held = name
                deadline = null
                events.add("$name play ${marks[index]}..${marks[index + 1]}")
                suspendCoroutine { returned = it }
            }
        },
    )

    private val recorder = surface("rec", 1, listOf(0, 800, 1510))
    private val call = surface("call", 0, listOf(10, 1290))
    private val host = SpokenA11yHost(true, true, recorder)
    private val first = Line(1, "Speaker A • One two", true)
    private val second = Line(2, "Speaker B • Three", true, listOf("[tone]"))

    @Test fun lostDispatchReplyDisarmsAQueuedVoiceButAnOpenedCallStillNeedsItsOwnDrain() {
        ui.afterDispatch = { error("lost reply after enqueue") }
        host.present(first)
        assertEquals(1, ui.pending)
        ui.drain()
        assertEquals(listOf("rec show Speaker A • One two", "rec polite Speaker A • One two"), events)
        held = null
        reader(Signal.FINISHED)

        ui.afterDispatch = {
            ui.runNext()
            error("lost reply after open")
        }
        host.present(second.copy(sounds = emptyList()), call)
        ui.afterDispatch = {}
        now = 29
        host.reconcile()
        assertEquals(listOf("call show Speaker B • Three", "call play 10..1290", "call fade 30"), events.drop(2))
        now = 30
        host.reconcile()
        returned.resume(Signal.CANCELLED)
        ui.drain()
        host.skip(2)
        assertEquals(listOf("call polite Speaker B • Three", "call cancel"), events.drop(5))
    }

    @Test fun switchingDuringFadeProbesTheOldPlayerAndAnnouncesOnlyOnTheNewSurface() {
        host.present(first)
        ui.drain()
        val old = returned
        host.present(second, call)
        host.present(second, recorder)
        now = 29
        host.reconcile()
        assertEquals(listOf("rec show Speaker A • One two", "rec play 800..1510", "rec fade 30"), events)
        now = 30
        host.reconcile()
        assertEquals(listOf("call show [tone]", "call polite [tone]"), events.drop(3))
        old.resume(Signal.CANCELLED)
        cut()
        ui.drain()
        assertEquals("call", held)
        held = null
        reader(Signal.FINISHED)
        ui.drain()
        assertEquals(listOf("call show Speaker B • Three", "call play 10..1290"), events.drop(5))
        held = null
        returned.resume(Signal.FINISHED)
        ui.drain()
        host.skip(2)
        assertEquals(7, events.size)
    }

    @Test fun skippingBeforeTheUiStartsPlaybackCannotOpenOrCutThePlayer() {
        host.present(first)
        host.reconcile()
        host.skip(1)
        host.output(readerOn = true, soundOn = false)
        host.present(second.copy(sounds = emptyList()), call)
        ui.drain()
        assertEquals(
            listOf(
                "rec show Speaker A • One two", "call show Speaker B • Three", "call polite Speaker B • Three",
            ),
            events,
        )
    }

    @Test fun readerCancellationWaitsForSilenceAndDropsAnIntermediateSurface() {
        host.present(first.copy(voiced = false))
        val late = reader
        host.present(second, call)
        host.present(first.copy(occurrence = 3))
        host.present(second, call)
        ui.drain()
        assertEquals("rec cancel", events.last())
        held = null
        cut()
        ui.drain()
        late(Signal.FINISHED)
        assertEquals(listOf("rec show Speaker A • One two", "rec play 800..1510"), events.drop(3))
        assertTrue(events.none { it.startsWith("call") })
    }

    @Test fun suspendedFailureWaitsForTheCutBeforeReadingTheWholeLine() {
        host.present(second.copy(sounds = emptyList()), call)
        ui.drain()
        returned.resumeWithException(IllegalStateException("transport failed"))
        ui.drain()
        assertEquals("call fade 30", events.last())
        held = null
        cut()
        assertEquals(listOf("call polite Speaker B • Three"), events.drop(3))
    }
}

class PoliteReaderTest {
    private val line = Line(1, "A • one", voiced = true, sounds = listOf("[tone]"))
    private val log = mutableListOf<String>()
    private val posted = mutableMapOf<ReadPolitely, (Event) -> Unit>()
    private val evidence = mutableMapOf<ReadPolitely, Set<Event>>()
    private val cancelled = mutableListOf<ReadPolitely>()
    private var accept = true
    private var inline = false
    private val reader = PoliteReader(
        post = { token, receive ->
            if (accept) {
                log.add("read ${token.text}")
                posted[token] = receive
                receive(Event.POSTED)
                if (inline) {
                    receive(Event.FINISHED)
                    receive(Event.DRAINED)
                }
            }
            accept
        },
        cancel = { cancelled.add(it) },
        probe = { evidence[it].orEmpty() },
    )

    private fun surface(name: String) = SpokenOutput(
        show = { log.add("$name ${it.text}") },
        readPolitely = reader::read,
        speak = { id, _ ->
            log.add("$name play $id")
            SpokenOutput.Request { fade, silent ->
                log.add("fade $fade")
                silent()
            }
        },
    )

    private val host = SpokenA11yHost(true, true, surface("rec"))

    @Test fun detachedDescriptionResumesWithTheReaderAndMuteSettingsAtReturn() {
        host.present(line.copy(sounds = listOf("[tone]", "[tap]")))
        val old = posted.keys.single()
        host.setAttached(1, false)
        host.output(readerOn = false, soundOn = false)
        assertEquals(listOf(old), cancelled)
        posted.getValue(old)(Event.CANCELLED)
        evidence[old] = setOf(Event.DRAINED)
        host.reconcile()
        assertEquals(listOf("rec [tone]", "read [tone]"), log)
        host.output(readerOn = true, soundOn = false)
        repeat(2) { host.setAttached(1, true) }
        assertEquals(listOf("rec [tap]", "read [tap]"), log.drop(2))
        val next = posted.values.last()
        next(Event.FINISHED)
        next(Event.DRAINED)
        assertEquals(listOf("rec A • one", "read A • one"), log.drop(4))
    }

    @Test fun pendingReplacementWaitsForItsOwnSurfaceAndIgnoresStaleLifecycleEvents() {
        host.present(line)
        val old = posted.values.single()
        host.setAttached(1, false)
        host.present(line.copy(occurrence = 2, caption = "B"), surface("call"))
        host.setAttached(2, false)
        host.output(readerOn = true, soundOn = false)
        old(Event.DRAINED)
        old(Event.CANCELLED)
        host.setAttached(1, true)
        assertEquals(2, log.size)
        host.setAttached(2, true)
        host.setAttached(1, false)
        val next = posted.values.last()
        next(Event.FINISHED)
        next(Event.DRAINED)
        assertEquals(listOf("call [tone]", "read [tone]", "call B", "read B"), log.drop(2))
    }

    @Test fun repeatedSoundsNeedTheirOwnTerminalResultAndDrainInEitherOrder() {
        host.present(line.copy(sounds = listOf("[tone]", "[tone]")))
        val first = posted.values.single()
        first(Event.STARTED)
        repeat(2) { first(Event.FINISHED) }
        host.reconcile()
        assertEquals(listOf("rec [tone]", "read [tone]"), log)
        first(Event.DRAINED)
        val second = posted.values.last()
        first(Event.CANCELLED)
        repeat(2) { second(Event.DRAINED) }
        assertEquals(listOf("rec [tone]", "read [tone]", "rec [tone]", "read [tone]"), log)
        second(Event.FINISHED)
        host.present(line)
        assertEquals(listOf("rec A • one", "rec play 1"), log.drop(4))
        assertTrue(cancelled.isEmpty())
    }

    @Test fun cancellationMustDrainBeforeAnotherSurfaceCanReadTheMutedLine() {
        host.present(line)
        val old = posted.keys.single()
        host.output(true, false)
        host.present(line.copy(occurrence = 2), surface("call"))
        posted.getValue(old)(Event.CANCELLED)
        assertEquals(listOf(old), cancelled)
        assertEquals(2, log.size)
        evidence[old] = setOf(Event.DRAINED)
        repeat(2) { host.reconcile() }
        posted.getValue(old)(Event.FINISHED)
        assertEquals(listOf("call [tone]", "read [tone]"), log.drop(2))
        val sound = posted.keys.last()
        evidence[sound] = setOf(Event.DRAINED, Event.FINISHED)
        repeat(2) { host.reconcile() }
        assertEquals(listOf("call A • one", "read A • one"), log.drop(4))
    }

    @Test fun equalMutedCaptionWaitsForTheOldReaderCancellationAfterDrain() = replaceMutedCaption(false)

    @Test fun equalVoicedCaptionWaitsForTheOldReaderCancellationAfterDrain() = replaceMutedCaption(true)

    private fun replaceMutedCaption(unmute: Boolean) {
        val caption = line.copy(sounds = emptyList())
        host.output(readerOn = true, soundOn = false)
        host.present(caption)
        val first = posted.keys.single()
        val old = posted.getValue(first)
        old(Event.STARTED)
        host.setAttached(1, false)
        host.present(caption.copy(occurrence = 2), surface("call"))
        host.setAttached(2, false)
        old(Event.DRAINED)
        host.output(readerOn = true, soundOn = unmute)
        host.setAttached(2, true)
        host.setAttached(1, true)
        host.skip(1)
        assertEquals(listOf(first), cancelled)
        assertEquals(listOf("rec A • one", "read A • one"), log)

        old(Event.CANCELLED)
        old(Event.FINISHED)
        host.reconcile()
        host.present(caption.copy(occurrence = 2))
        assertEquals(listOf("call A • one", if (unmute) "call play 2" else "read A • one"), log.drop(2))
        assertEquals(if (unmute) listOf(1L) else listOf(1L, 2L), posted.keys.map { it.occurrence })
        host.skip(2)
        if (unmute) {
            assertEquals("fade 30", log.last())
            assertEquals(listOf(first), cancelled)
        } else {
            assertEquals(posted.keys.toList(), cancelled)
            val next = posted.values.last()
            next(Event.CANCELLED)
            next(Event.DRAINED)
        }
    }

    @Test fun failureCancelsOnceAndWaitsForDrainBeforePlayingVoice() {
        host.present(line)
        val old = posted.keys.single()
        repeat(2) {
            posted.getValue(old)(Event.FAILED)
            host.reconcile()
        }
        assertEquals(listOf(old), cancelled)
        assertEquals(2, log.size)
        posted.getValue(old)(Event.DRAINED)
        assertEquals(listOf("rec A • one", "rec play 1"), log.drop(2))
    }

    @Test fun skippingTheReaderRetiresTheLineEvenAfterSuccessfulCompletion() {
        host.present(line)
        val old = posted.keys.single()
        repeat(2) { host.skip(1) }
        posted.getValue(old)(Event.DRAINED)
        posted.getValue(old)(Event.FINISHED)
        host.present(line)
        assertEquals(listOf(old), cancelled)
        assertEquals(listOf("rec [tone]", "read [tone]"), log)
    }

    @Test fun inlineCompletionReadsTheUnvoicedCaptionOnceAndRejectionDoesNotWait() {
        inline = true
        repeat(2) { host.present(line.copy(voiced = false)) }
        assertEquals(listOf("rec [tone]", "read [tone]", "rec A • one", "read A • one"), log)
        accept = false
        host.present(line.copy(occurrence = 2))
        host.skip(2)
        assertEquals(listOf("rec [tone]", "rec A • one", "rec play 2", "fade 30"), log.drop(4))
        assertTrue(cancelled.isEmpty())
    }
}

class SpokenVoiceTest {
    private val line = Line(1, "caption", voiced = true)
    private val log = mutableListOf<String>()
    private val voices = mutableMapOf<Long, (Event) -> Unit>()
    private val readers = mutableListOf<(Event) -> Unit>()
    private val evidence = mutableMapOf<Long, Set<Event>>()
    private var available = true
    private val voice = SpokenVoice(
        play = { id, receive ->
            if (available) {
                voices[id] = receive
                log.add("play $id")
                receive(Event.STARTED)
            }
            available
        },
        cut = { id, fade -> log.add("cut $id $fade") },
        probe = { evidence[it].orEmpty() },
    )
    private val reader = PoliteReader(
        post = { token, receive ->
            log.add("read ${token.text}")
            readers.add(receive)
            true
        },
        cancel = { log.add("cancel ${it.text}") },
    )
    private fun surface(show: (Display) -> Unit = {}) = SpokenOutput(show, reader::read, voice::speak)
    private val host = SpokenA11yHost(true, true, surface())

    @Test fun skipRetiresAConfirmedMuteFallbackBeforeTheSurfaceReturns() {
        host.present(line)
        host.setAttached(1, false)
        host.output(readerOn = true, soundOn = false)
        val old = voices.getValue(1)
        old(Event.CANCELLED)
        old(Event.DRAINED)
        host.skip(1)
        host.setAttached(1, true)
        host.present(line.copy(occurrence = 2, caption = "next"))
        assertEquals(listOf("play 1", "cut 1 30", "read next"), log)
    }

    @Test fun muteAfterDisplayBeforeReattachmentReadsOnceWithoutStartingTheVoice() {
        var audio = true
        lateinit var current: SpokenA11yHost
        current = SpokenA11yHost(true, true, surface {
            log.add("show ${it.text}")
            current.setAttached(it.occurrence, false)
        }, sample = { Settings(true, audio, true) })
        current.present(line)
        audio = false // Volume changed before its notification was delivered.
        current.reconcile()
        assertEquals(listOf("show caption"), log)
        repeat(2) { current.setAttached(1, true) }
        assertEquals(listOf("show caption", "read caption"), log)
    }

    @Test fun reattachingInsideDisplaySamplesMuteBeforeTheVoiceCanStart() {
        var audio = true
        lateinit var current: SpokenA11yHost
        current = SpokenA11yHost(true, true, surface {
            log.add("show ${it.text}")
            current.setAttached(it.occurrence, false)
            audio = false
            current.setAttached(it.occurrence, true)
        }, sample = { Settings(true, audio, true) })
        current.present(line)
        assertEquals(listOf("show caption", "read caption"), log)
    }

    @Test fun replacementDuringRefreshSamplesItsOwnSurfaceAfterAnInlineReturn() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface {
            log.add("old ${it.text}")
            current.setAttached(1, false)
        }, sample = {
            when (++samples) {
                2 -> current.present(
                    line.copy(occurrence = 2, caption = "next", sounds = listOf("[tone]")),
                    surface { log.add("new ${it.text}") },
                )
                3 -> {
                    current.setAttached(2, false)
                    current.setAttached(2, true)
                }
            }
            Settings(true, soundOn = samples <= 3, soundCaptions = samples > 3)
        })
        current.present(line)
        current.setAttached(1, true)
        assertEquals(listOf("old caption", "new [tone]", "read [tone]"), log)
        readers.single()(Event.FINISHED)
        readers.single()(Event.DRAINED)
        assertEquals(listOf("new next", "read next"), log.drop(3))
    }

    @Test fun inlineReturnDuringDescriptionDrainRefreshesMuteBeforeStartingTheLine() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface { log.add("show ${it.text}") }, sample = {
            if (++samples == 2) {
                current.setAttached(1, false)
                current.setAttached(1, true)
            }
            Settings(true, soundOn = samples <= 2, soundCaptions = true)
        })
        current.present(line.copy(sounds = listOf("[tone]")))
        val read = readers.single()
        read(Event.FINISHED)
        read(Event.DRAINED)
        assertEquals(listOf("show [tone]", "read [tone]", "show caption", "read caption"), log)
    }

    @Test fun inlineMuteAtFirstSampleKeepsTheDescriptionEvenWhenSettingsWereAlreadyMuted() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, false, surface { log.add("show ${it.text}") }, sample = {
            if (++samples == 1) {
                current.output(readerOn = true, soundOn = false, soundCaptions = true)
                Settings(true, true, false)
            } else Settings(true, false, true)
        })
        val described = line.copy(sounds = listOf("[tone]"))
        current.present(described)
        assertEquals(listOf("show [tone]", "read [tone]"), log)
        val sound = readers.single()
        sound(Event.FINISHED)
        repeat(2) { sound(Event.DRAINED) }
        current.present(described)
        assertEquals(listOf("show caption", "read caption"), log.drop(2))
        assertEquals(2, samples)
    }

    @Test fun inlineMuteDuringDescriptionDrainOverridesTheStaleSampleWithoutRetrying() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface { log.add("show ${it.text}") }, sample = {
            if (++samples == 2) current.output(readerOn = true, soundOn = false)
            Settings(true, true, true)
        })
        current.present(line.copy(sounds = listOf("[tone]")))
        val sound = readers.single()
        sound(Event.DRAINED)
        repeat(2) { sound(Event.FINISHED) }
        assertEquals(listOf("show [tone]", "read [tone]", "show caption", "read caption"), log)
        assertEquals(2, samples)
    }

    @Test fun inlineMuteCannotAdvanceADescriptionWithdrawnDuringItsDrainSample() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface { log.add("show ${it.text}") }, sample = {
            if (++samples == 2) {
                current.output(readerOn = true, soundOn = false)
                current.skip(1)
            }
            Settings(true, true, true)
        })
        val described = line.copy(sounds = listOf("[first]", "[second]"))
        current.present(described)
        val sound = readers.single()
        sound(Event.FINISHED)
        repeat(2) { sound(Event.DRAINED) }
        current.present(described)
        current.present(line.copy(occurrence = 2, caption = "next"))
        assertEquals(listOf("show [first]", "read [first]", "show next", "play 2"), log)
        assertEquals(3, samples)
    }

    @Test fun failedSampleKeepsMuteThroughTheDescriptionAndRetriesOnReplacement() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(false, true, surface { log.add("show ${it.text}") }, sample = {
            if (++samples == 1) {
                current.output(readerOn = true, soundOn = false, soundCaptions = false)
                error("volume unavailable")
            }
            current.output(readerOn = true, soundOn = true, soundCaptions = false)
            Settings(false, false, true)
        })
        val described = line.copy(sounds = listOf("[tone]"))
        current.present(described)
        val sound = readers.single()
        current.output(readerOn = true, soundOn = true)
        sound(Event.FINISHED)
        repeat(2) { sound(Event.DRAINED) }
        assertEquals(listOf("show [tone]", "read [tone]", "show caption", "read caption"), log)
        assertEquals(1, samples)
        current.skip(1)
        current.present(described.copy(occurrence = 2, caption = "next"))
        val caption = readers.last()
        caption(Event.DRAINED)
        assertEquals(1, samples)
        caption(Event.CANCELLED)
        assertEquals(listOf("cancel caption", "show next", "play 2"), log.drop(4))
        assertEquals(2, samples)
    }

    @Test fun detachedFailureBeforeDisplayKeepsDescriptionsAndHonorsReaderOffOnReturn() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface { log.add("show ${it.text}") }, sample = {
            if (++samples == 1) {
                current.setAttached(1, false)
                error("volume unavailable")
            }
            Settings(true, true, false)
        })
        current.present(line.copy(sounds = listOf("[tone]")))
        current.output(readerOn = false, soundOn = true, soundCaptions = false)
        assertTrue(log.isEmpty())
        current.setAttached(1, true)
        assertEquals(listOf("show [tone]", "show caption"), log)
        assertEquals(1, samples)
    }

    @Test fun detachedFailureCannotEnableHiddenSoundsOnTheFirstSuccessfulRetry() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(false, true, surface { log.add("show ${it.text}") }, sample = {
            if (++samples == 1) {
                current.setAttached(1, false)
                error("volume unavailable")
            }
            current.output(readerOn = true, soundOn = true)
            Settings(true, true, false)
        })
        val described = line.copy(sounds = listOf("[tone]"))
        current.output(readerOn = false, soundOn = true, soundCaptions = false)
        current.present(described)
        current.output(readerOn = false, soundOn = true)
        assertTrue(log.isEmpty())
        repeat(2) { current.setAttached(1, true) }
        assertEquals(listOf("show [tone]", "show caption"), log)
        assertEquals(1, samples)
        current.present(described.copy(occurrence = 2, caption = "next"))
        assertEquals(listOf("show next", "play 2"), log.drop(2))
        assertEquals(2, samples)
    }

    @Test fun firstSuccessfulRetryHonorsMuteAfterAnInlineReturnDuringDescriptionDrain() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(false, true, surface { log.add("show ${it.text}") }, sample = {
            when (++samples) {
                1 -> error("volume unavailable")
                3 -> {
                    current.setAttached(2, false)
                    current.setAttached(2, true)
                    current.output(readerOn = true, soundOn = false)
                }
            }
            Settings(true, true, true)
        })
        current.present(line)
        val next = line.copy(occurrence = 2, caption = "next", sounds = listOf("[tone]"))
        current.present(next)
        val sound = readers.single()
        sound(Event.FINISHED)
        assertEquals(listOf("show caption", "show [tone]", "read [tone]"), log)
        repeat(2) { sound(Event.DRAINED) }
        current.reconcile()
        current.present(next)
        assertEquals(listOf("show next", "read next"), log.drop(3))
        assertEquals(3, samples)
    }

    @Test fun muteBeforeAnInlineReturnCannotOverrideTheNewSurfaceDuringDescriptionDrain() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface { log.add("show ${it.text}") }, sample = {
            if (++samples == 2) {
                current.output(readerOn = true, soundOn = false)
                current.setAttached(1, false)
                current.setAttached(1, true)
            }
            Settings(true, true, true)
        })
        current.present(line.copy(sounds = listOf("[tone]")))
        val sound = readers.single()
        sound(Event.DRAINED)
        assertEquals(listOf("show [tone]", "read [tone]"), log)
        repeat(2) { sound(Event.FINISHED) }
        assertEquals(listOf("show caption", "play 1"), log.drop(2))
        assertEquals(3, samples)
    }

    @Test fun muteAfterAnotherInlineReturnAppliesToTheAlreadyDisplayedCaption() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface {
            log.add("show ${it.text}")
            current.setAttached(1, false)
        }, sample = {
            if (++samples == 2) {
                current.setAttached(1, false)
                current.setAttached(1, true)
                current.output(readerOn = true, soundOn = false)
            }
            Settings(true, true, true)
        })
        current.present(line)
        repeat(2) { current.setAttached(1, true) }
        assertEquals(listOf("show caption", "read caption"), log)
        assertEquals(2, samples)
    }

    @Test fun detachedFailureOnSecondSoundDrainKeepsTheVoiceMutedOnReturn() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface { log.add("show ${it.text}") }, sample = {
            if (++samples == 3) {
                current.setAttached(1, false)
                current.output(readerOn = false, soundOn = false)
                error("volume unavailable")
            }
            Settings(true, true, true)
        })
        current.present(line.copy(sounds = listOf("[first]", "[second]")))
        repeat(2) {
            val sound = readers[it]
            sound(Event.FINISHED)
            sound(Event.DRAINED)
        }
        current.output(readerOn = true, soundOn = true)
        current.reconcile()
        assertEquals(listOf("show [first]", "read [first]", "show [second]", "read [second]"), log)
        repeat(2) { current.setAttached(1, true) }
        readers[1](Event.DRAINED)
        assertEquals(listOf("show caption", "read caption"), log.drop(4))
        assertEquals(3, samples)
        val caption = readers.last()
        caption(Event.DRAINED)
        caption(Event.FINISHED)
        current.present(line.copy(occurrence = 2, caption = "next"))
        assertEquals(listOf("show next", "play 2"), log.drop(6))
        assertEquals(4, samples)
    }

    @Test fun failedDrainSampleCannotMuteTheReplacementWaitingForReattachment() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        val next = line.copy(occurrence = 2, caption = "next", sounds = listOf("[tone]"))
        current = SpokenA11yHost(true, true, surface { log.add("old ${it.text}") }, sample = {
            if (++samples == 2) {
                current.output(readerOn = true, soundOn = false)
                current.present(next, surface { log.add("new ${it.text}") })
                current.setAttached(2, false)
                error("old settings unavailable")
            }
            Settings(true, true, soundCaptions = samples == 1)
        })
        current.present(line.copy(sounds = listOf("[tone]", "[second]")))
        val sound = readers.single()
        sound(Event.FINISHED)
        assertEquals(1, samples)
        sound(Event.DRAINED)
        current.setAttached(1, true)
        current.reconcile()
        assertEquals(listOf("old [tone]", "read [tone]"), log)
        assertEquals(2, samples)
        repeat(2) { current.setAttached(2, true) }
        sound(Event.DRAINED)
        current.present(next)
        assertEquals(listOf("new next", "play 2"), log.drop(2))
        assertEquals(3, samples)
    }

    @Test fun inlineReplacementKeepsItsOwnFailedReadSilentUntilTheNextOccurrence() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        val next = line.copy(occurrence = 2, caption = "next", sounds = listOf("[tone]"))
        current = SpokenA11yHost(false, true, surface { log.add("show ${it.text}") }, sample = {
            when (++samples) {
                1 -> {
                    current.present(next)
                    error("old settings unavailable")
                }
                2 -> {
                    current.setAttached(2, false)
                    error("new settings unavailable")
                }
            }
            Settings(true, true, false)
        })
        current.present(line)
        current.output(readerOn = false, soundOn = true, soundCaptions = false)
        assertTrue(log.isEmpty())
        repeat(2) { current.setAttached(2, true) }
        current.reconcile()
        assertEquals(listOf("show [tone]", "show next"), log)
        assertEquals(2, samples)
        current.present(next.copy(occurrence = 3))
        assertEquals(listOf("show next", "play 3"), log.drop(2))
        assertEquals(3, samples)
    }

    @Test fun withdrawnDescriptionIgnoresAnInlineMuteAndFailedDrainSample() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface { log.add("show ${it.text}") }, sample = {
            if (++samples == 2) {
                current.output(readerOn = true, soundOn = false)
                current.skip(1)
                error("surface gone")
            }
            Settings(true, true, true)
        })
        current.present(line.copy(sounds = listOf("[first]", "[second]")))
        val old = readers.single()
        old(Event.DRAINED)
        old(Event.FINISHED)
        current.present(line.copy(occurrence = 2, caption = "next", sounds = listOf("[first]")))
        old(Event.FINISHED)
        val next = readers.last()
        next(Event.FINISHED)
        repeat(2) { next(Event.DRAINED) }
        assertEquals(
            listOf("show [first]", "read [first]", "show [first]", "read [first]", "show next", "play 2"),
            log,
        )
        assertEquals(4, samples)
    }

    @Test fun unmuteAfterDisplayUsesTheNewSettingWithoutReplayingTheDisplay() {
        host.output(readerOn = true, soundOn = false)
        host.present(line, surface {
            log.add("show ${it.text}")
            host.setAttached(it.occurrence, false)
        })
        host.output(readerOn = true, soundOn = true)
        assertEquals(listOf("show caption"), log)
        repeat(2) { host.setAttached(1, true) }
        assertEquals(listOf("show caption", "play 1"), log)
    }

    @Test fun enablingTheReaderAfterDisplayPreservesRepeatedDescriptionsInOrder() {
        host.output(readerOn = false, soundOn = true)
        host.present(line.copy(sounds = listOf("[tone]", "[tone]")), surface {
            log.add("show ${it.text}")
            if (log.size == 1) host.setAttached(it.occurrence, false)
        })
        host.output(readerOn = true, soundOn = false, soundCaptions = false)
        host.setAttached(1, true)
        repeat(2) {
            assertEquals(List(it + 1) { listOf("show [tone]", "read [tone]") }.flatten(), log)
            val read = readers.last()
            read(Event.FINISHED)
            read(Event.DRAINED)
        }
        assertEquals(listOf("show caption", "read caption"), log.drop(4))
    }

    @Test fun detachingDuringTheSettingsReadDefersTheDecisionUntilReturn() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface(), sample = {
            samples++
            if (samples == 1 || samples == 3) current.setAttached(1, false)
            Settings(readerOn = samples != 3, soundOn = samples < 4, soundCaptions = true)
        })
        current.present(line.copy(sounds = listOf("[tone]")))
        assertTrue(log.isEmpty())
        current.setAttached(1, true)
        assertEquals(listOf("read [tone]"), log)
        readers.single()(Event.FINISHED)
        readers.single()(Event.DRAINED)
        assertEquals(listOf("read [tone]"), log)
        current.setAttached(1, true)
        assertEquals(listOf("read [tone]", "read caption"), log)
    }

    @Test fun readerRecoveryRequestedDuringPostWaitsForTheRequestBeforeProbing() {
        val region = PoliteReader(
            post = { token, receive ->
                receive(Event.DRAINED)
                repeat(2) { host.reconcile() }
                log.add("posted ${token.text}")
                true
            },
            cancel = { error("unexpected cancellation") },
            probe = {
                log.add("probe ${it.text}")
                setOf(Event.FINISHED)
            },
        )
        host.present(line.copy(sounds = listOf("[tone]")), SpokenOutput({}, region::read, voice::speak))
        assertEquals(listOf("posted [tone]", "probe [tone]", "play 1"), log)
    }

    @Test fun recoveryRequestedDuringCutWaitsForReturnAndProbesTheFadingVoiceOnce() {
        val player = SpokenVoice(
            play = { id, receive ->
                voices[id] = receive
                true
            },
            cut = { id, fade ->
                voices.getValue(id)(Event.CANCELLED)
                repeat(2) { host.reconcile() }
                log.add("cut $id $fade")
            },
            probe = {
                log.add("probe $it")
                setOf(Event.DRAINED)
            },
        )
        host.present(line, SpokenOutput({}, reader::read, player::speak))
        host.output(readerOn = true, soundOn = false)
        assertEquals(listOf("cut 1 30", "probe 1", "read caption"), log)
    }

    @Test fun zeroVolumeBeforeTheNotificationArrivesReadsTheSoundThenTheMutedCaption() {
        var volume = 1
        val samples = mutableListOf<Int>()
        val current = SpokenA11yHost(true, true, surface(), sample = {
            samples.add(volume)
            Settings(readerOn = true, soundOn = volume > 0, soundCaptions = volume == 0)
        })
        val call = line.copy(occurrence = 2, sounds = listOf("[tone]"))
        current.present(line)
        current.present(call, surface { log.add("show ${it.text}") })
        voices.getValue(1)(Event.CANCELLED)
        assertEquals(listOf(1), samples)
        volume = 0
        repeat(2) { voices.getValue(1)(Event.DRAINED) }
        assertEquals(listOf("play 1", "cut 1 30", "show [tone]", "read [tone]"), log)
        val sound = readers.single()
        sound(Event.DRAINED)
        current.present(call)
        assertEquals(4, log.size)
        assertEquals(listOf(1, 0), samples)
        sound(Event.FINISHED)
        assertEquals(listOf("show caption", "read caption"), log.drop(4))
        assertEquals(listOf(1, 0, 0), samples)
    }

    @Test fun muteDuringDescriptionDrainReadsTheCaptionInsteadOfOpeningAudio() {
        var audio = true
        val current = SpokenA11yHost(true, true, surface(), sample = { Settings(true, audio, true) })
        current.present(line.copy(sounds = listOf("[tone]")))
        val description = readers.single()
        description(Event.FINISHED)
        audio = false // The volume notification is still queued.
        assertEquals(listOf("read [tone]"), log)
        repeat(2) { description(Event.DRAINED) }
        assertEquals(listOf("read [tone]", "read caption"), log)
    }

    @Test fun unmuteDuringDescriptionDrainPreservesTheSequenceAndPlaysOnce() {
        var audio = false
        val current = SpokenA11yHost(true, false, surface(), sample = { Settings(true, audio, !audio) })
        current.present(line.copy(sounds = listOf("[first]", "[second]")))
        val first = readers.single()
        first(Event.DRAINED)
        audio = true
        first(Event.FINISHED)
        assertEquals(listOf("read [first]", "read [second]"), log)
        val second = readers.last()
        second(Event.FINISHED)
        repeat(2) { second(Event.DRAINED) }
        assertEquals(listOf("play 1"), log.drop(2))
    }

    @Test fun unmuteDuringVoiceCutReadsOnceIfTheReaderBecameActiveBeforeDrain() {
        var readerOn = false
        val current = SpokenA11yHost(false, true, surface(), sample = { Settings(readerOn, true, true) })
        current.present(line)
        current.output(false, false)
        val old = voices.getValue(1)
        old(Event.CANCELLED)
        current.output(false, true)
        readerOn = true
        assertEquals(listOf("play 1", "cut 1 30"), log)
        repeat(2) { old(Event.DRAINED) }
        assertEquals(listOf("read caption"), log.drop(2))
    }

    @Test fun replacementWhileSamplingAfterDrainCannotInheritTheOldMute() {
        lateinit var current: SpokenA11yHost
        var count = 0
        current = SpokenA11yHost(true, true, surface(), sample = {
            val replace = ++count == 2
            if (replace) current.present(line.copy(occurrence = 2, caption = "next"))
            Settings(true, !replace, true)
        })
        current.present(line.copy(sounds = listOf("[tone]")))
        val original = readers.single()
        original(Event.FINISHED)
        original(Event.DRAINED)
        assertEquals(listOf("read [tone]", "play 2"), log)
        assertEquals(3, count)
    }

    @Test fun failedSettingsReadKeepsDescriptionsAndCannotReuseThePreviousVoicePermission() {
        var count = 0
        val current = SpokenA11yHost(true, true, surface(), sample = {
            if (++count == 2) error("preference unavailable")
            Settings(true, true, false)
        })
        val described = line.copy(sounds = listOf("[tone]"))
        current.present(described)
        current.present(described.copy(occurrence = 2))
        val old = voices.getValue(1)
        old(Event.DRAINED)
        assertEquals(listOf("play 1", "cut 1 30"), log)
        old(Event.CANCELLED)
        repeat(2) {
            val read = readers.last()
            read(Event.FINISHED)
            read(Event.DRAINED)
        }
        current.present(described.copy(occurrence = 3))
        assertEquals(listOf("read [tone]", "read caption", "play 3"), log.drop(2))
    }

    @Test fun replacementDuringSamplingDiscardsTheOldSettingsAndSkipRetiresTheNextLine() {
        lateinit var current: SpokenA11yHost
        var samples = 0
        current = SpokenA11yHost(true, true, surface(), sample = {
            when (++samples) {
                1 -> current.present(line.copy(occurrence = 2, caption = "second"))
                3 -> current.skip(3)
            }
            Settings(true, samples != 2, false)
        })
        current.present(line)
        val read = readers.single()
        read(Event.FINISHED)
        read(Event.DRAINED)
        repeat(2) { current.present(line.copy(occurrence = 3)) }
        assertEquals(listOf("read second"), log)
        assertEquals(3, samples)
    }

    @Test fun playThrowsAfterQueueingAndTheCaptionWaitsForTheActualOutcomeAndDrain() {
        val player = SpokenVoice(
            play = { id, receive ->
                voices[id] = receive
                receive(Event.STARTED)
                error("lost play reply")
            },
            cut = { id, fade ->
                log.add("cut $id $fade")
                error("lost cut reply")
            },
            probe = { id -> evidence.getValue(id) },
        )
        host.present(line, SpokenOutput({}, reader::read, player::speak))
        host.reconcile() // No status available yet.
        voices.getValue(1)(Event.DRAINED)
        assertEquals(listOf("cut 1 30"), log)
        evidence[1] = setOf(Event.CANCELLED)
        repeat(2) { host.reconcile() }
        assertEquals(listOf("cut 1 30", "read caption"), log)
    }

    @Test fun readerPostThrowsAfterQueueingAndTheDescriptionStillOwnsThePath() {
        val region = PoliteReader(
            post = { token, receive ->
                log.add("read ${token.text}")
                readers.add(receive)
                error("lost post reply")
            },
            cancel = { log.add("cancel ${it.text}") },
        )
        val described = line.copy(sounds = listOf("[tone]"))
        host.present(described, SpokenOutput({}, region::read, voice::speak))
        host.present(described)
        val sound = readers.single()
        sound(Event.CANCELLED)
        assertEquals(listOf("read [tone]", "cancel [tone]"), log)
        repeat(2) { sound(Event.DRAINED) }
        assertEquals(listOf("play 1"), log.drop(2))
    }

    @Test fun mutingBetweenNaturalCompletionAndDrainDoesNotReadTheHeardCaption() {
        host.present(line)
        val voice = voices.getValue(1)
        voice(Event.FINISHED)
        host.output(readerOn = true, soundOn = false)
        assertEquals(listOf("play 1", "cut 1 30"), log)
        voice(Event.DRAINED)
        host.present(line.copy(occurrence = 2, caption = "next"))
        assertEquals(listOf("play 1", "cut 1 30", "read next"), log)
    }

    @Test fun cancellationFromMuteCleanupCannotUndoANaturalEndBeforeDrain() {
        host.present(line)
        val voice = voices.getValue(1)
        voice(Event.FINISHED)
        host.output(readerOn = true, soundOn = false)
        repeat(2) { voice(Event.CANCELLED) }
        assertEquals(listOf("play 1", "cut 1 30"), log)
        repeat(2) { voice(Event.DRAINED) }
        host.present(line.copy(occurrence = 2, caption = "next"))
        assertEquals(listOf("play 1", "cut 1 30", "read next"), log)
    }

    @Test fun naturalEndRecoveredBeforeCleanupFailureStillSuppressesTheCaption() {
        host.present(line)
        evidence[1] = setOf(Event.FINISHED)
        host.reconcile()
        host.output(readerOn = true, soundOn = false)
        evidence[1] = setOf(Event.FAILED, Event.DRAINED)
        repeat(2) { host.reconcile() }
        host.present(line.copy(occurrence = 2, caption = "next"))
        assertEquals(listOf("play 1", "cut 1 30", "read next"), log)
    }

    @Test fun lateFinishCannotHideAnInterruptedCaptionOrReleaseItBeforeDrain() {
        host.present(line)
        val voice = voices.getValue(1)
        voice(Event.CANCELLED)
        evidence[1] = setOf(Event.FINISHED)
        host.reconcile()
        assertEquals(listOf("play 1"), log)
        repeat(2) { voice(Event.DRAINED) }
        assertEquals(listOf("play 1", "read caption"), log)
    }

    @Test fun recoveredNaturalEndAfterDrainAndMuteDoesNotRepeatTheCaption() {
        host.present(line)
        voices.getValue(1)(Event.DRAINED)
        host.output(readerOn = true, soundOn = false)
        evidence[1] = setOf(Event.FINISHED)
        repeat(2) { host.reconcile() }
        host.present(line.copy(occurrence = 2, caption = "next"))
        assertEquals(listOf("play 1", "cut 1 30", "read next"), log)
    }

    @Test fun enablingReaderDuringMuteFadeReadsTheCurrentCaptionOnceAfterSilence() {
        host.output(readerOn = false, soundOn = true)
        host.present(line, surface { log.add("show ${it.text}") })
        host.output(readerOn = false, soundOn = false)
        val voice = voices.getValue(1)
        voice(Event.CANCELLED)
        repeat(2) { host.output(readerOn = true, soundOn = false) }
        assertEquals(listOf("show caption", "play 1", "cut 1 30"), log)
        repeat(2) { voice(Event.DRAINED) }
        host.present(line)
        assertEquals(listOf("read caption"), log.drop(3))
    }

    @Test fun readerOffAtDrainSuppressesTheFallbackEvenIfEnabledAgainLater() {
        host.present(line)
        val voice = voices.getValue(1)
        voice(Event.FAILED)
        host.output(readerOn = false, soundOn = true)
        voice(Event.DRAINED)
        host.output(readerOn = true, soundOn = true)
        host.present(line)
        assertEquals(listOf("play 1", "cut 1 30"), log)
    }

    @Test fun interruptedSoundWaitsForCancellationBeforeChoosingHowToReadTheRemainingSounds() {
        host.present(line.copy(sounds = listOf("[first]", "[second]")))
        host.output(readerOn = false, soundOn = true)
        val first = readers.single()
        first(Event.DRAINED)
        host.output(readerOn = true, soundOn = false)
        assertEquals(listOf("read [first]", "cancel [first]"), log)
        first(Event.CANCELLED)
        assertEquals(listOf("read [second]"), log.drop(2))
        val second = readers.last()
        second(Event.FINISHED)
        second(Event.DRAINED)
        assertEquals(listOf("read caption"), log.drop(3))
    }

    @Test fun zeroVolumeWhileRecorderFadesRevealsTheCallSoundBeforeTheCompletedCaption() {
        host.output(readerOn = true, soundOn = true, soundCaptions = false)
        host.present(line)
        val sounds = mutableListOf("[tone]")
        val call = line.copy(occurrence = 2, caption = "B • two", sounds = sounds)
        host.present(call, surface { log.add("call ${it.text}") })
        sounds.clear()
        voices.getValue(1)(Event.CANCELLED)
        host.output(readerOn = true, soundOn = false, soundCaptions = true)
        assertEquals(listOf("play 1", "cut 1 30"), log)
        voices.getValue(1)(Event.DRAINED)
        val description = readers.single()
        description(Event.FINISHED)
        host.present(call)
        assertEquals(listOf("call [tone]", "read [tone]"), log.drop(2))
        repeat(2) { description(Event.DRAINED) }
        assertEquals(listOf("call B • two", "read B • two"), log.drop(4))
    }

    @Test fun disablingSoundCaptionsDuringFadeHidesOnlyTheDescriptionEvenIfPlaybackIsRejected() {
        host.present(line)
        host.present(line.copy(occurrence = 2, sounds = listOf("[tone]")), surface { log.add("call ${it.text}") })
        host.output(readerOn = true, soundOn = true, soundCaptions = false)
        voices.getValue(1)(Event.DRAINED)
        available = false
        voices.getValue(1)(Event.CANCELLED)
        host.output(readerOn = true, soundOn = true, soundCaptions = true)
        assertEquals(listOf("play 1", "cut 1 30", "call caption", "read caption"), log)
    }

    @Test fun visualSoundPreferenceAndScreenReaderAreIndependentAcrossOccurrences() {
        val recorder = surface { log.add("rec ${it.text}") }
        val described = line.copy(voiced = false, sounds = listOf("[tone]"))
        host.output(readerOn = false, soundOn = true, soundCaptions = true)
        host.present(described, recorder)
        host.output(readerOn = true, soundOn = true, soundCaptions = false)
        host.present(described.copy(occurrence = 2), recorder)
        assertEquals(listOf("rec [tone]", "rec caption", "rec caption", "read caption"), log)
    }

    @Test fun changingPreferenceDuringSoundDoesNotSplitOrReplayTheCurrentSequence() {
        val described = line.copy(sounds = listOf("[one]", "[two]"))
        host.present(described)
        host.output(readerOn = true, soundOn = true, soundCaptions = false)
        repeat(2) {
            val read = readers.last()
            read(Event.DRAINED)
            read(Event.FINISHED)
            host.present(described)
        }
        host.present(described.copy(occurrence = 2))
        voices.getValue(1)(Event.CANCELLED)
        voices.getValue(1)(Event.DRAINED)
        assertEquals(listOf("read [one]", "read [two]", "play 1", "cut 1 30", "play 2"), log)
    }

    @Test fun naturalEndWaitsForDrainBeforeTheNextDescriptionAndIgnoresTheOldListener() {
        host.present(line)
        val old = voices.getValue(1)
        old(Event.FINISHED)
        host.present(line.copy(occurrence = 2, sounds = listOf("tone")), surface())
        repeat(2) { host.reconcile() }
        assertEquals(listOf("play 1", "cut 1 30"), log)
        old(Event.DRAINED)
        readers.single()(Event.DRAINED)
        old(Event.CANCELLED)
        assertEquals(listOf("read tone"), log.drop(2))
        readers.single()(Event.FINISHED)
        old(Event.FAILED)
        assertEquals(listOf("play 2"), log.drop(3))
    }

    @Test fun muteWaitsForCancellationEvenAfterDrainAndRecoversTheMissedResultOnce() {
        host.present(line)
        repeat(2) { host.output(true, false) }
        voices.getValue(1)(Event.DRAINED)
        host.reconcile()
        assertEquals(listOf("play 1", "cut 1 30"), log)
        evidence[1] = setOf(Event.CANCELLED)
        repeat(2) { host.reconcile() }
        voices.getValue(1)(Event.CANCELLED)
        assertEquals(listOf("read caption"), log.drop(2))
    }

    @Test fun focusLossRequestsOneFadeButCannotStandInForATerminalResult() {
        host.present(line)
        val receive = voices.getValue(1)
        receive(Event.AUDIO_FOCUS_LOST)
        receive(Event.DRAINED)
        repeat(2) { host.reconcile() }
        assertEquals(listOf("play 1", "cut 1 30"), log)
        receive(Event.FAILED)
        assertEquals(listOf("read caption"), log.drop(2))
    }

    @Test fun skipDuringFailureDropsTheFallbackAndWaitsForTheExactVoiceToDrain() {
        host.present(line)
        val receive = voices.getValue(1)
        repeat(2) { receive(Event.FAILED) }
        host.skip(1)
        host.present(line.copy(occurrence = 2))
        evidence[2] = setOf(Event.FINISHED, Event.DRAINED)
        host.reconcile()
        assertEquals(listOf("play 1", "cut 1 30"), log)
        evidence[1] = setOf(Event.DRAINED)
        host.reconcile()
        assertEquals(listOf("play 2"), log.drop(2))
    }

    @Test fun heldVoicePathNeedsNoDrainButTheReaderStillFinishesBeforePlayback() {
        available = false
        repeat(2) { host.present(line) }
        readers.single()(Event.FINISHED)
        available = true
        host.present(line.copy(occurrence = 2))
        assertEquals(listOf("read caption", "cancel caption"), log)
        readers.single()(Event.DRAINED)
        assertEquals(listOf("play 2"), log.drop(2))
    }
}

class VoiceTransportTest {
    private val events = mutableMapOf<Long, (TransportEvent) -> Unit>()
    private val drains = mutableListOf<() -> Unit>()
    private val log = mutableListOf<String>()
    private var failRegistration = false
    private val transport = VoiceTransport(
        play = { id, emit ->
            log.add("play $id")
            events[id] = emit
            id != 3L
        },
        cut = { id, fade -> log.add("cut $id $fade") },
        awaitDrain = { id, silent ->
            log.add("arm $id")
            drains.add(silent)
            if (failRegistration) error("lost registration reply")
        },
    )
    private val reader = PoliteReader(
        post = { token, emit ->
            log.add("read ${token.text}")
            emit(SpeechEvent.FINISHED)
            emit(SpeechEvent.DRAINED)
            true
        },
        cancel = { error("unexpected reader cut") },
    )
    private val host = SpokenA11yHost(true, true, SpokenOutput({}, reader::read, transport::speak))
    private val first = SpokenA11y.Line(1, "A", voiced = true)

    @Test fun naturalEndAndCloseBothPrecedeTheFinalSinkAcknowledgement() {
        host.present(first)
        val old = events.getValue(1)
        old(TransportEvent.FINISHED)
        host.present(first.copy(occurrence = 2, caption = "B", sounds = listOf("[tone]")))
        host.reconcile()
        assertEquals(listOf("play 1", "cut 1 30"), log)
        repeat(2) { old(TransportEvent.CLOSED) }
        assertEquals(listOf("arm 1"), log.drop(2))
        repeat(2) { drains.single()() }
        old(TransportEvent.FAILED)
        assertEquals(listOf("read [tone]", "play 2"), log.drop(3))
        events.getValue(2)(TransportEvent.FINISHED)
        events.getValue(2)(TransportEvent.CLOSED)
        drains.last()()
        assertEquals(listOf("arm 2"), log.drop(5))
    }

    @Test fun muteDuringFadeWaitsForTheResultEvenIfTheSinkDrainsFirst() {
        host.present(first)
        repeat(2) { host.output(true, false) }
        val old = events.getValue(1)
        old(TransportEvent.CLOSED)
        drains.single()()
        assertEquals(listOf("play 1", "cut 1 30", "arm 1"), log)
        repeat(2) { old(TransportEvent.CANCELLED) }
        host.present(first)
        assertEquals(listOf("read A"), log.drop(3))
    }

    @Test fun skipAndLostDrainRegistrationCannotReleaseOrInterruptTheNextLine() {
        host.present(first)
        val old = events.getValue(1)
        old(TransportEvent.AUDIO_FOCUS_LOST)
        host.skip(1)
        host.present(first.copy(occurrence = 2, caption = "B"))
        old(TransportEvent.FAILED)
        failRegistration = true
        old(TransportEvent.CLOSED)
        failRegistration = false
        repeat(2) { host.reconcile() }
        assertEquals(listOf("play 1", "cut 1 30", "arm 1", "arm 1"), log)
        drains.last()()
        drains.first()()
        old(TransportEvent.CLOSED)
        old(TransportEvent.FINISHED)
        assertEquals(listOf("play 2"), log.drop(4))
    }

    @Test fun definiteRejectionDoesNotNeedAProducerOrDrain() {
        repeat(2) { host.present(first.copy(occurrence = 3)) }
        events.getValue(3)(TransportEvent.CLOSED)
        assertEquals(listOf("play 3", "read A"), log)
    }
}

class VoiceSinkTest {
    private val sink = VoiceSink(1)
    private val buffers = mutableListOf<() -> Unit>()
    private val reads = mutableListOf<String>()
    private lateinit var event: (TransportEvent) -> Unit
    private var detached = false
    private lateinit var delayedDrain: () -> Unit
    private val transport = VoiceTransport(
        play = { _, emit ->
            event = emit
            sink.submit { buffers.add(it) }
        },
        cut = { _, fade ->
            assertEquals(30, fade)
            sink.submit { buffers.add(it) }
        },
        awaitDrain = { id, silent ->
            sink.awaitDrain(id) {
                if (detached) delayedDrain = silent else silent()
            }
        },
        isDrained = sink::isDrained,
    )
    private val host = SpokenA11yHost(true, true, SpokenOutput({}, { token, _ ->
        reads.add(token.text)
        null
    }, transport::speak))
    private val line = Line(1, "A", voiced = true)

    @Test fun muteWhileDetachedKeepsTheCaptionUntilTheSurfaceReturnsAndTheReaderIsOn() {
        host.present(line)
        detached = true
        host.setAttached(1, false)
        host.output(readerOn = true, soundOn = false)
        event(TransportEvent.CANCELLED)
        event(TransportEvent.CLOSED)
        buffers.forEach { it() }
        host.reconcile()
        assertTrue(reads.isEmpty())
        delayedDrain()
        detached = false
        repeat(2) { host.setAttached(1, true) }
        assertEquals(listOf("A"), reads)
    }

    @Test fun cancelledListenerAtHandoffCanRecoverOnlyAfterTheOldFadeRetires() {
        host.present(line)
        detached = true
        host.present(Line(2, "B", voiced = false, sounds = listOf("[tone]")))
        event(TransportEvent.CANCELLED)
        event(TransportEvent.CLOSED)
        buffers.first()()
        host.reconcile()
        assertTrue(reads.isEmpty())
        buffers.last()()
        assertTrue(reads.isEmpty())
        repeat(2) { host.reconcile() }
        assertEquals(listOf("[tone]", "B"), reads)
        delayedDrain()
        event(TransportEvent.FINISHED)
        assertEquals(listOf("[tone]", "B"), reads)
    }

    @Test fun recoveredDrainDuringMuteStillNeedsACancellationResult() {
        host.present(line)
        host.output(true, false)
        detached = true
        buffers.forEach { it() }
        host.reconcile()
        event(TransportEvent.CLOSED)
        host.reconcile()
        assertTrue(reads.isEmpty())
        event(TransportEvent.CANCELLED)
        assertEquals(listOf("A"), reads)
        delayedDrain()
        host.reconcile()
        assertEquals(listOf("A"), reads)
    }

    @Test fun emptyQueueBeforeMuteCannotHideAFadeAddedBeforeClose() {
        host.present(line)
        val old = buffers.single()
        old()
        host.output(true, false)
        event(TransportEvent.CANCELLED)
        event(TransportEvent.CLOSED)
        old()
        host.reconcile()
        assertEquals(2, buffers.size)
        assertTrue(reads.isEmpty())
        repeat(2) { buffers.last()() }
        assertEquals(listOf("A"), reads)
    }

    @Test fun outOfOrderAndDuplicateRetirementsCannotReleaseTheNextLineEarly() {
        host.present(line)
        assertTrue(sink.submit { buffers.add(it) })
        event(TransportEvent.FINISHED)
        event(TransportEvent.CLOSED)
        host.present(line.copy(occurrence = 2, caption = "B", voiced = false))
        assertEquals(2, buffers.size) // A late cut cannot enqueue after close.
        repeat(2) { buffers.last()() }
        assertTrue(reads.isEmpty())
        repeat(2) { buffers.first()() }
        assertEquals(listOf("B"), reads)
    }

    @Test fun rejectedAndInlineWritesNeedNoWaitButOnlyTheRightCloseCanAcknowledge() {
        assertTrue(!sink.submit { false })
        assertTrue(sink.submit { retire ->
            retire()
            true
        })
        var acknowledgements = 0
        assertTrue(!sink.isDrained(1))
        assertThrows(IllegalArgumentException::class.java) { sink.awaitDrain(2) { acknowledgements++ } }
        assertEquals(0, acknowledgements)
        repeat(2) { sink.awaitDrain(1) { acknowledgements++ } }
        assertTrue(sink.isDrained(1))
        assertTrue(!sink.isDrained(2))
        assertEquals(1, acknowledgements)
    }

    @Test fun lostWriteReplyKeepsTheBufferPendingUntilItsOwnRetirement() {
        host.present(line)
        assertThrows(IllegalStateException::class.java) {
            sink.submit {
                buffers.add(it)
                error("lost write reply")
            }
        }
        event(TransportEvent.CLOSED)
        event(TransportEvent.FAILED)
        buffers.first()()
        host.reconcile()
        assertTrue(reads.isEmpty())
        buffers.last()()
        assertEquals(listOf("A"), reads)
    }

    @Test fun lateRetirementFromThePreviousSinkCannotDrainTheNewOccurrence() {
        val next = VoiceSink(2)
        val drained = mutableListOf<Long>()
        sink.submit { buffers.add(it) }
        sink.awaitDrain(1) { drained.add(1) }
        buffers.first()()
        next.submit { buffers.add(it) }
        next.awaitDrain(2) { drained.add(2) }
        buffers.first()()
        assertEquals(listOf(1L), drained)
        buffers.last()()
        assertEquals(listOf(1L, 2L), drained)
    }
}
