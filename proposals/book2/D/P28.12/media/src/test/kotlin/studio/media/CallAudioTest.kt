package studio.media

import org.junit.Assert.*
import org.junit.Test
import studio.media.call.*

class CallAudioTest {
    private val path = VoicePath()
    private val frames = mutableListOf<CallMix>()
    private val audio = CallAudio(path) { frames.add(it) }
    private val incoming = CallOccurrence(true, "custom")

    @Test fun aSilentRingCheckRequiresTheSelectedDirectionWithoutStartingOrClaimingAnything() {
        assertFalse(audio.canListenRing(incoming, true))
        assertTrue(audio.select(incoming))
        assertFalse(audio.canListenRing(incoming, false))
        assertFalse(audio.canListenRing(CallOccurrence(true, "custom"), true))
        repeat(2) { assertTrue(audio.canListenRing(incoming, true)) }
        assertTrue(frames.isEmpty())
        assertNull(path.current.value)
        val ring = requireNotNull(audio.listenRing(incoming))
        assertFalse(audio.canListenRing(incoming, true))
        assertTrue(audio.pause(incoming, ring))
        assertTrue(audio.canListenRing(incoming, true))
        val voice = requireNotNull(audio.listen(incoming, null, null))
        assertTrue(audio.pause(incoming, voice))
        assertFalse(audio.canListenRing(incoming, true))
        assertTrue(audio.holdsVoice(incoming))
    }

    @Test fun theLastRingLossCannotSilenceTheAnswerOnTheSameOccurrence() {
        assertTrue(audio.select(incoming))
        val ring = requireNotNull(audio.listenRing(incoming))
        val delayedLoss = { audio.pause(incoming, ring) }
        assertTrue(audio.ringing(incoming, ring))
        assertFalse(audio.listening(incoming, ring))
        assertNull(audio.listenRing(incoming))
        assertFalse(audio.resumeRing(incoming))
        assertNull(audio.listen(incoming, "bed", "line"))
        assertFalse(audio.resumeConnected(incoming, "bed", "line"))
        assertNull(path.current.value)
        assertTrue(audio.pause(incoming, ring))
        val voice = requireNotNull(audio.listen(incoming, "bed", "line"))
        val grant = requireNotNull(path.current.value)
        assertFalse(delayedLoss())
        assertFalse(audio.ringing(incoming, ring))
        assertFalse(audio.ringing(incoming, voice))
        assertTrue(audio.listening(incoming, voice))
        assertNull(audio.listenRing(incoming))
        assertSame(grant, path.current.value)
        assertEquals(listOf(CallMix("custom", true), CallMix(),
            CallMix(blip = "connect", voiceBed = "bed", line = "line")), frames)
        assertTrue(audio.end(incoming))
        assertFalse(audio.end(incoming))
        assertFalse(delayedLoss())
        assertFalse(audio.pause(incoming, voice))
        assertNull(path.current.value)
        assertEquals(1, frames.count { it.blip == "end" })
    }

    @Test fun aRingbackRestartNeedsFreshFocusEvenWithTheSameLoop() {
        val outgoing = CallOccurrence(false)
        assertTrue(audio.select(outgoing))
        val first = requireNotNull(audio.listenRing(outgoing))
        assertFalse(audio.pause(incoming, first))
        assertTrue(audio.pause(outgoing, first))
        val second = requireNotNull(audio.listenRing(outgoing))
        assertFalse(audio.pause(outgoing, first))
        assertFalse(audio.ringing(outgoing, first))
        assertTrue(audio.ringing(outgoing, second))
        assertFalse(audio.ringing(incoming, second))
        assertTrue(audio.select(incoming))
        val next = requireNotNull(audio.listenRing(incoming))
        assertFalse(audio.pause(incoming, second))
        assertTrue(audio.ringing(incoming, next))
        val ringback = CallMix(cueLoop = "ringback")
        assertEquals(listOf(ringback, CallMix(), ringback, CallMix(), CallMix("custom", true)), frames)
        assertNull(path.current.value)
    }

    @Test fun aBusyAnswerRetiresTheRingAndWaitsForANewConnectedGain() {
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertTrue(path.acquire(recording))
        assertTrue(audio.select(incoming))
        val ring = requireNotNull(audio.listenRing(incoming))
        assertTrue(audio.pause(incoming, ring))
        assertNull(audio.listen(incoming, "bed", "line"))
        assertSame(recording, path.current.value)
        assertNull(audio.listenRing(incoming))
        assertFalse(audio.pause(incoming, ring))
        path.release(recording)
        val fresh = requireNotNull(audio.listen(incoming, "bed", "line"))
        assertFalse(audio.pause(incoming, ring))
        assertTrue(audio.listening(incoming, fresh))
        assertEquals(1, frames.count { it.cueLoop != null })
        assertEquals(1, frames.count { it.blip == "connect" })
    }

    @Test fun retireOnlyTheSelectedSilentIncomingRingWithoutTakingAVoice() {
        val outgoing = CallOccurrence(false)
        assertFalse(audio.retireRing(incoming))
        assertTrue(audio.select(outgoing))
        assertFalse(audio.retireRing(outgoing))
        assertTrue(audio.select(incoming))
        assertEquals(CallMix(), frames.single())
        frames.clear()
        val ring = requireNotNull(audio.listenRing(incoming))
        assertFalse(audio.retireRing(incoming))
        assertTrue(audio.ringing(incoming, ring))
        assertTrue(audio.pause(incoming, ring))
        assertFalse(audio.retireRing(CallOccurrence(true, "custom")))
        assertFalse(audio.ringRetired(incoming))
        assertTrue(audio.retireRing(incoming))
        assertTrue(audio.ringRetired(incoming))
        assertFalse(audio.retireRing(incoming))
        assertFalse(audio.canListenRing(incoming, true))
        assertNull(audio.listenRing(incoming))
        assertFalse(audio.resumeRing(incoming))
        assertNull(path.current.value)
        assertEquals(listOf(CallMix("custom", true), CallMix()), frames)
    }

    @Test fun failedFocusAndWithdrawalCannotStopTheRecordingInTheAnswerGap() {
        assertTrue(audio.select(incoming))
        val ring = requireNotNull(audio.listenRing(incoming))
        assertTrue(audio.pause(incoming, ring))
        assertTrue(audio.retireRing(incoming))
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertTrue(path.acquire(recording))
        repeat(2) {
            assertNull(audio.listen(incoming, "bed", "line"))
            assertFalse(audio.pause(incoming, ring))
            assertNull(audio.listenRing(incoming))
        }
        assertTrue(audio.end(incoming))
        assertFalse(audio.ringRetired(incoming))
        assertFalse(audio.end(incoming))
        assertSame(recording, path.current.value)
        assertEquals(listOf(CallMix("custom", true), CallMix()), frames)
        path.release(recording)
        assertNull(audio.listen(incoming, "bed", "line"))
        assertNull(path.current.value)
    }

    @Test fun releasingTheRecorderDoesNotAuthorizeEitherSavedCopyToTakeTheSilentRing() {
        assertTrue(audio.select(incoming))
        val ring = requireNotNull(audio.listenRing(incoming))
        assertTrue(audio.pause(incoming, ring))
        assertTrue(audio.retireRing(incoming))
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertTrue(path.acquire(recording))
        path.release(recording)
        repeat(2) {
            assertFalse(audio.resumeConnected(incoming, "bed", "line"))
            assertNull(audio.listen(incoming, "bed", "line"))
            assertNull(audio.listenRing(incoming))
            assertFalse(audio.pause(incoming, ring))
            assertTrue(audio.ringRetired(incoming))
        }
        assertNull(path.current.value)
        assertEquals(listOf(CallMix("custom", true), CallMix()), frames)
    }

    @Test fun foregroundingARetiredRingCannotPlayALineOrAnEndCueOverAnotherOwner() {
        assertTrue(audio.select(incoming))
        val ring = requireNotNull(audio.listenRing(incoming))
        assertTrue(audio.pause(incoming, ring))
        assertTrue(audio.retireRing(incoming))
        assertTrue(audio.show(true))
        assertFalse(audio.connect(incoming, "bed", "line"))
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertTrue(path.acquire(recording))
        assertTrue(audio.end(incoming))
        assertSame(recording, path.current.value)
        assertEquals(listOf(CallMix("custom", true), CallMix()), frames)
    }

    @Test fun aBusyUnperformedAnswerCannotCertifyRetirementOfAPerformedRing() {
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertTrue(path.acquire(recording))
        assertTrue(audio.select(incoming))
        assertNull(audio.listen(incoming, "bed", "line"))
        assertFalse(audio.ringRetired(incoming))
        path.release(recording)
        assertNotNull(audio.listen(incoming, "bed", "line"))
        assertEquals("line", frames.single().line)
    }

    @Test fun aWithdrawnFirstReservationCannotPlayOrKeepThePath() {
        assertTrue(audio.select(incoming))
        val ring = requireNotNull(audio.listenRing(incoming))
        assertTrue(audio.pause(incoming, ring))
        assertTrue(audio.retireRing(incoming))
        assertNull(audio.listenSelected(incoming, "bed", "line") { path.current.value == null })
        assertNull(path.current.value)
        assertFalse(audio.holdsVoice(incoming))
        assertNull(audio.listenSelected(incoming, "bed", "line") { true })
        assertTrue(audio.end(incoming))
        assertEquals(listOf(CallMix("custom", true), CallMix()), frames)
    }

    @Test fun aGrantReplacedDuringTheLastConfirmationCannotPlayOrReleaseTheReplacement() {
        assertTrue(audio.select(incoming))
        assertTrue(audio.retireRing(incoming))
        val other = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertNull(audio.listenSelected(incoming, "bed", "line") {
            path.current.value?.let {
                path.release(it)
                assertTrue(path.acquire(other))
            }
            true
        })
        assertTrue(audio.select(null))
        assertSame(other, path.current.value)
        assertTrue(frames.isEmpty())
    }

    @Test fun cancellationDuringReservationReturnsOnlyTheProvisionalGrant() {
        assertTrue(audio.select(incoming))
        assertTrue(audio.retireRing(incoming))
        val cancelled = java.util.concurrent.CancellationException()
        val failure = assertThrows(java.util.concurrent.CancellationException::class.java) {
            audio.listenSelected(incoming, "bed", "line") {
                if (path.current.value != null) throw cancelled
                true
            }
        }
        assertSame(cancelled, failure)
        assertNull(path.current.value)
        assertTrue(audio.end(incoming))
        assertTrue(frames.isEmpty())
    }

    @Test fun cancellationWhileConnectingAnUnscopedRingStopsItsCueAndHaptic() {
        assertTrue(audio.select(incoming))
        assertTrue(audio.resumeRing(incoming))
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            audio.listenSelected(incoming, "bed", "line") {
                if (path.current.value != null) throw java.util.concurrent.CancellationException()
                true
            }
        }
        assertNull(path.current.value)
        assertEquals(listOf(CallMix("custom", true), CallMix()), frames)
        assertFalse(audio.resumeRing(incoming))
    }

    @Test fun aFreshOutgoingFocusStillRequestsSilenceWhenTheRecorderIsBusy() {
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertTrue(path.acquire(recording))
        val outgoing = CallOccurrence(false)
        assertTrue(audio.select(outgoing))
        assertFalse(audio.resumeConnected(outgoing, null, "line"))
        assertEquals(listOf(CallMix()), frames)
        assertSame(recording, path.current.value)
    }

    @Test fun aGrantLostInsideOutputStopsBeforeEitherConnectionCanSucceed() {
        for (scoped in listOf(true, false)) {
            val voice = VoicePath()
            val other = VoiceOwner(VoiceOwner.Kind.RECORDING)
            val call = CallOccurrence(true)
            val output = mutableListOf<CallMix>()
            val host = CallAudio(voice) {
                output += it
                if (it.line != null) {
                    voice.release(requireNotNull(voice.current.value))
                    assertTrue(voice.acquire(other))
                }
            }
            assertTrue(host.select(call))
            assertTrue(host.resumeRing(call))
            if (scoped) assertNull(host.listen(call, "bed", "line"))
            else assertFalse(host.resumeConnected(call, "bed", "line"))
            assertEquals(listOf(CallMix("ring", true), CallMix(blip = "connect", voiceBed = "bed", line = "line"),
                CallMix()), output)
            assertTrue(host.end(call))
            assertSame(other, voice.current.value)
        }
    }

    @Test fun aDelayedGainCannotBorrowTheReplacementsPauseFromItsOwnConfirmation() {
        assertTrue(audio.select(incoming))
        val old = requireNotNull(audio.listen(incoming, "bed", "line"))
        val held = requireNotNull(path.current.value)
        assertTrue(audio.pause(incoming, old))
        val fresh = requireNotNull(audio.listen(incoming, "bed", "line"))
        assertNull(audio.listenSelected(incoming, "bed", "stale") { audio.pause(incoming, fresh) })
        assertFalse(audio.pause(incoming, old))
        assertTrue(audio.listening(incoming, fresh))
        assertSame(held, path.current.value)
        assertEquals(listOf("line", null, "line"), frames.map { it.line })
        assertEquals(1, frames.count { it.blip == "connect" })
    }

    @Test fun aFullListenerIntervalDuringConfirmationCannotLendItsSilenceToTheOldRequest() {
        assertTrue(audio.select(incoming))
        val first = requireNotNull(audio.listen(incoming, "bed", "line"))
        val held = requireNotNull(path.current.value)
        assertTrue(audio.pause(incoming, first))
        lateinit var replacement: CallAudio.Listener
        assertNull(audio.listenSelected(incoming, "bed", "line") {
            replacement = requireNotNull(audio.listen(incoming, "bed", "line"))
            audio.pause(incoming, replacement)
        })
        assertTrue(audio.canListen(incoming))
        assertSame(held, path.current.value)
        assertEquals(listOf("line", null, "line", null), frames.map { it.line })
        val fresh = requireNotNull(audio.listen(incoming, "bed", "line"))
        assertFalse(audio.pause(incoming, first))
        assertFalse(audio.pause(incoming, replacement))
        assertTrue(audio.listening(incoming, fresh))
        assertEquals(1, frames.count { it.blip == "connect" })
        assertSame(held, path.current.value)
    }

    @Test fun anUnscopedResumeAndPauseDuringConfirmationAlsoRetiresTheOldRequest() {
        assertTrue(audio.select(incoming))
        assertTrue(audio.resumeConnected(incoming, null, null))
        val held = requireNotNull(path.current.value)
        assertTrue(audio.pause(incoming))
        assertNull(audio.listenSelected(incoming, null, null) {
            assertTrue(audio.resumeConnected(incoming, null, null))
            audio.pause(incoming)
        })
        assertEquals(listOf(CallMix(blip = "connect"), CallMix(), CallMix()), frames)
        assertTrue(audio.canListen(incoming))
        assertSame(held, path.current.value)
    }

    @Test fun aNewListenerDuringConfirmationKeepsTheMixAndTheGrant() {
        assertTrue(audio.select(incoming))
        val old = requireNotNull(audio.listen(incoming, "bed", "line"))
        val held = requireNotNull(path.current.value)
        assertTrue(audio.pause(incoming, old))
        lateinit var fresh: CallAudio.Listener
        assertNull(audio.listenSelected(incoming, "bed", "stale") {
            fresh = requireNotNull(audio.listen(incoming, "bed", "new"))
            true
        })
        assertFalse(audio.pause(incoming, old))
        assertTrue(audio.listening(incoming, fresh))
        assertSame(held, path.current.value)
        assertEquals(listOf("line", null, "new"), frames.map { it.line })
    }

    @Test fun aGrantReplacedInsideAResumedConfirmationMustNotStopTheNewRecording() {
        assertTrue(audio.select(incoming))
        val old = requireNotNull(audio.listen(incoming, "bed", "line"))
        val held = requireNotNull(path.current.value)
        assertTrue(audio.pause(incoming, old))
        val next = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertNull(audio.listenSelected(incoming, "bed", "stale") {
            path.release(held)
            path.acquire(next)
        })
        assertFalse(audio.pause(incoming, old))
        assertSame(next, path.current.value)
        assertEquals(listOf("line", null), frames.map { it.line })
    }

    @Test fun aDelayedStopCannotSilenceAnIdenticalConnectedMixOnFreshFocus() {
        assertTrue(audio.select(incoming))
        val old = requireNotNull(audio.listen(incoming, "bed", "line"))
        val grant = requireNotNull(path.current.value)
        assertTrue(audio.listening(incoming, old))
        assertNull(audio.listen(incoming, "bed", "line"))
        assertFalse(audio.resumeConnected(incoming, "bed", "stale"))
        assertTrue(audio.pause(incoming))
        assertFalse(audio.listening(incoming, old))
        val fresh = requireNotNull(audio.listen(incoming, "bed", "line"))
        assertNotSame(old, fresh)
        assertFalse(audio.pause(incoming, old))
        assertFalse(audio.pause(CallOccurrence(true), fresh))
        assertTrue(audio.listening(incoming, fresh))
        assertSame(grant, path.current.value)
        val line = CallMix(voiceBed = "bed", line = "line")
        assertEquals(listOf(line.copy(blip = "connect"), CallMix(), line), frames)
        assertTrue(audio.pause(incoming, fresh))
        assertFalse(audio.pause(incoming, fresh))
        assertEquals(CallMix(), frames.last())
    }

    @Test fun aLostReservationStillLetsOnlyItsListenerStopTheOldOutput() {
        assertTrue(audio.select(incoming))
        val owner = requireNotNull(audio.listen(incoming, null, "line"))
        path.release(requireNotNull(path.current.value))
        val other = VoiceOwner(VoiceOwner.Kind.NOTE)
        assertTrue(path.acquire(other))
        assertFalse(audio.listening(incoming, owner))
        assertTrue(audio.pause(incoming, owner))
        assertNull(audio.listen(incoming, "bed", "line"))
        assertSame(other, path.current.value)
        assertEquals(CallMix(), frames.last())
    }

    @Test fun onlyTheSelectedHostCanConfirmThePausedCallsLiveReservation() {
        val rival = CallAudio(path) { fail("another host played") }
        assertTrue(audio.select(incoming))
        assertTrue(audio.select(incoming))
        assertFalse(rival.select(incoming))
        assertFalse(audio.holdsVoice(incoming))
        assertTrue(audio.resumeConnected(incoming, "bed", "line"))
        val grant = requireNotNull(path.current.value)
        assertTrue(audio.pause(incoming))
        assertTrue(audio.holdsVoice(incoming))
        assertTrue(audio.holdsVoice(incoming, grant))
        assertFalse(rival.holdsVoice(incoming, grant))
        assertFalse(audio.holdsVoice(CallOccurrence(true, "custom"), grant))
        assertFalse(audio.holdsVoice(incoming, VoiceOwner(VoiceOwner.Kind.CALL)))
        path.release(grant)
        assertFalse(audio.holdsVoice(incoming))
        val other = VoiceOwner(VoiceOwner.Kind.CALL)
        assertTrue(path.acquire(other))
        assertFalse(audio.holdsVoice(incoming, other))
        assertFalse(audio.holdsVoice(incoming, grant))
        assertTrue(audio.select(null))
        assertFalse(rival.select(incoming))
        assertSame(other, path.current.value)
        assertEquals(CallMix(), frames.last())
    }

    @Test fun aNestedHostCannotTakeTheReplacementWhileTheOldMixStops() {
        val other = CallAudio(path) { fail("another host played") }
        val replacement = CallOccurrence(true)
        lateinit var host: CallAudio
        var stopped = 0
        host = CallAudio(path) {
            if (it == CallMix()) {
                stopped++
                assertFalse(host.holdsVoice(incoming))
                assertFalse(other.select(replacement))
            }
        }
        assertTrue(host.select(incoming))
        assertTrue(host.resumeConnected(incoming, null, "line"))
        assertTrue(host.select(replacement))
        assertEquals(1, stopped)
        assertTrue(host.resumeConnected(replacement, null, "line"))
        assertTrue(host.holdsVoice(replacement))
        assertFalse(host.holdsVoice(incoming))
    }

    @Test fun focusRestartsTheCycleAndRetainsOneVoiceGrantAcrossLoss() {
        audio.select(incoming)
        val ring = CallMix(cueLoop = "custom", ringHaptic = true)
        repeat(2) {
            assertTrue(audio.resumeRing(incoming))
            assertTrue(audio.resumeRing(incoming))
            assertTrue(audio.pause(incoming))
            assertTrue(audio.pause(incoming))
        }
        assertEquals(listOf(ring, CallMix(), ring, CallMix()), frames)
        assertTrue(audio.resumeConnected(incoming, "bed", "L1"))
        assertTrue(audio.pause(incoming))
        assertFalse(audio.resumeRing(incoming))
        assertSame(incoming.grant, path.current.value)
        assertTrue(audio.resumeConnected(incoming, "bed", "L1"))
        assertEquals(CallMix(voiceBed = "bed", line = "L1"), frames.last())
        assertEquals(1, frames.count { it.blip == "connect" })
    }

    @Test fun oldFocusCannotWakeOrSilenceAnotherOccurrence() {
        audio.select(incoming)
        audio.resumeRing(incoming)
        val next = CallOccurrence(true, "custom")
        audio.select(next)
        assertTrue(audio.pause(next))
        assertFalse(audio.resumeRing(incoming))
        assertFalse(audio.resumeConnected(incoming, "bed", "L1"))
        assertFalse(audio.ring(next))
        assertTrue(audio.resumeRing(next))
        val count = frames.size
        assertFalse(audio.pause(incoming))
        assertFalse(audio.pause(CallOccurrence(true, "custom")))
        assertEquals(count, frames.size)
        assertTrue(frames.last().ringHaptic)
    }

    @Test fun busyVoiceRejectsGainInSilenceAndCannotRestartRing() {
        val note = VoiceOwner(VoiceOwner.Kind.NOTE)
        path.acquire(note)
        audio.select(incoming)
        assertTrue(audio.resumeRing(incoming))
        assertFalse(audio.resumeConnected(incoming, "bed", "L1"))
        assertFalse(audio.resumeRing(incoming))
        assertEquals(CallMix(), frames.last())
        assertSame(note, path.current.value)
        path.release(note)
        assertFalse(audio.connect(incoming, "bed", "L1"))
        assertTrue(audio.resumeConnected(incoming, "bed", "L1"))
        assertEquals("connect", frames.last().blip)
    }

    @Test fun answerStopsBothLoopsAndExcludesOtherVoices() {
        assertTrue(audio.select(incoming))
        assertTrue(audio.ring(incoming))
        assertEquals(CallMix(cueLoop = "custom", ringHaptic = true), frames.single())
        assertTrue(audio.connect(incoming, "bed", "line"))
        assertEquals(CallMix(blip = "connect", voiceBed = "bed", line = "line"), frames.last())
        assertTrue(frames.last().duckBed)
        for (kind in VoiceOwner.Kind.entries) {
            val other = VoiceOwner(kind)
            assertFalse(path.acquire(other))
            path.release(other)
            assertSame(incoming.grant, path.current.value)
        }
        assertTrue(audio.connect(incoming, "bed", null))
        assertFalse(frames.last().duckBed)
        assertTrue(audio.end(incoming))
        assertEquals(CallMix(blip = "end"), frames.last())
        assertNull(path.current.value)
    }

    @Test fun backgroundClearsRingAndVoiceWithoutGrantingAnotherSpeaker() {
        val call = CallOccurrence(true, " ")
        audio.select(call)
        audio.ring(call)
        assertEquals("ring", frames.last().cueLoop)
        audio.show(false)
        assertEquals(CallMix(), frames.last())
        assertFalse(audio.ring(call))
        audio.show(true)
        assertTrue(audio.connect(call, "bed", "one"))
        audio.show(false)
        assertEquals(CallMix(), frames.last())
        assertFalse(audio.connect(call, "bed", "two"))
        assertFalse(path.acquire(VoiceOwner(VoiceOwner.Kind.NOTE)))
        audio.show(true)
        assertTrue(audio.connect(call, "bed", "one"))
        assertEquals(CallMix(voiceBed = "bed", line = "one"), frames.last())
        audio.show(false)
        audio.end(call)
        assertEquals(CallMix(), frames.last())
        assertNull(path.current.value)
    }

    @Test fun dialingAndBusyVoiceCanRetryWithoutStealing() {
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        assertTrue(path.acquire(recording))
        val dial = CallOccurrence(false)
        audio.select(dial)
        audio.ring(dial)
        audio.ring(dial)
        assertEquals(CallMix(cueLoop = "ringback"), frames.single())
        assertFalse(audio.connect(dial, null, null))
        path.release(recording)
        assertTrue(audio.connect(dial, null, null))
        path.release(recording)
        assertSame(dial.grant, path.current.value)
    }

    @Test fun answeredWhileBusySilencesHapticsAndRejectsLateRing() {
        val recording = VoiceOwner(VoiceOwner.Kind.RECORDING)
        path.acquire(recording)
        audio.select(incoming)
        audio.ring(incoming)
        assertFalse(audio.connect(incoming, "bed", "a"))
        assertEquals(CallMix(), frames.last())
        assertSame(recording, path.current.value)
        assertFalse(audio.ring(incoming))
        path.release(recording)
        assertTrue(audio.connect(incoming, "bed", "a"))
        assertEquals(1, frames.count { it.blip == "connect" })
    }

    @Test fun jointRollbackCannotRearmOrStopSuccessor() {
        val copies = List(2) { incoming }
        audio.select(incoming)
        audio.connect(incoming, null, "a")
        audio.connect(incoming, null, "a")
        assertTrue(audio.end(incoming))
        assertEquals(2, frames.size)
        val next = CallOccurrence(true, "custom")
        audio.select(next)
        audio.connect(next, null, "b")
        for (old in copies) {
            assertFalse(audio.select(old))
            assertFalse(audio.ring(old))
            assertFalse(audio.connect(old, null, "a"))
            assertFalse(audio.end(old))
            assertSame(next.grant, path.current.value)
        }
        assertTrue(audio.end(next))
        assertFalse(path.acquire(incoming.grant))
        assertEquals(2, frames.count { it.blip == "end" })
    }

    @Test fun missingAuthorityAndLookalikeCopiesCannotStartAudio() {
        repeat(2) { assertFalse(audio.ring(CallOccurrence(true, "custom"))) }
        audio.select(incoming)
        assertFalse(audio.connect(CallOccurrence(true, "custom"), null, "a"))
        assertTrue(frames.isEmpty())
        audio.ring(incoming)
        audio.select(null)
        assertFalse(audio.ring(incoming))
        assertFalse(audio.select(incoming))
        assertEquals(CallMix(), frames.last())
    }

    @Test fun nestedEndCannotReleaseTwice() {
        lateinit var host: CallAudio
        var ends = 0
        host = CallAudio(path) {
            if (it.blip == "end") {
                ends++
                assertFalse(host.end(incoming))
            }
        }
        host.select(incoming)
        host.connect(incoming, "bed", null)
        assertTrue(host.end(incoming))
        assertEquals(1, ends)
        assertNull(path.current.value)
    }
}
