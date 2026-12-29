package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.ConnectedSelection.Line
import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.screen.Caption
import studio.apps.calls.screen.ConnectedCall
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState.Connected
import studio.media.call.*

internal class ConnectedReturnTest : Journal {
    private val open = Open("q", "c", 41, Kind.Outgoing)
    private val key = Key(7, open, null)
    private val caption = Caption(open.id, "s", "  x  ")
    private val line = Line("L2", caption, "voice-2")
    private val path = VoicePath()
    private val mixes = mutableListOf<CallMix>()
    private var onPlay = {}
    private val audio = CallAudio(path) {
        mixes += it
        if (it.line != null) onPlay()
    }
    private val call = CallOccurrence(false).also { assertTrue(audio.select(it)) }
    private val original = ConnectedSelection(key, call, "bed", line)
    private var live: ConnectedSelection? = original
    private val initial = Save(open, Connected("c", 59800, "s"), line.id, 300)
    private var record = Receipt(key, initial)
    private var now = 400L
    private var claimed = {}

    override fun selected() = record
    override fun replace(previous: Receipt, next: Receipt): Boolean {
        if (record != previous) return false
        record = next
        if (next.status == Status.Active) claimed()
        return true
    }

    private fun writer(source: ConnectedSelection = original): ConnectedReturn {
        val state = assertIs<Connected>(record.frame.state)
        val selector = CallSelector().apply {
            accept(open)
            accept(Answer(open.id))
            accept(Position(open.id, state.elapsedMs, state.speaking))
        }
        return ConnectedReturn(selector, this, audio, source) { live }
    }

    private fun ConnectedReturn.visit() = assertNotNull(recover(record.frame.copy()) { now })

    @Test fun interruptedLineReturnsFromOneCopyWithoutRepeatingTheConnectCueOrCountingDowntime() {
        val first = writer()
        val old = first.visit()
        assertTrue(old.gain())
        val mix = CallMix(blip = "connect", voiceBed = "bed", line = "voice-2")
        assertEquals(mix, mixes.single())
        val voice = assertNotNull(path.current.value)
        now += 150
        old.loss()
        assertEquals(initial.copy(state = Connected("c", 59950, "s"), activeMs = 450), record.frame)
        assertEquals(CallMix(), mixes.last())
        assertNull(first.screen(old))
        assertFalse(path.acquire(VoiceOwner(VoiceOwner.Kind.NOTE)))
        now += 90000
        val next = writer()
        assertNull(next.recover(initial.copy()) { now })
        val resumed = next.visit()
        val rival = writer().visit()
        assertTrue(resumed.gain())
        assertFalse(rival.gain())
        old.loss()
        old.sample()
        assertSame(voice, path.current.value)
        assertEquals(listOf(mix, CallMix(), mix.copy(blip = null)), mixes)
        assertTrue(mixes.last().duckBed)
        assertEquals(ConnectedCall("c", "0:59", "s", listOf(caption)), next.screen(resumed))
        now += 50
        resumed.sample()
        assertEquals("1:00", next.screen(resumed)?.time)
        resumed.loss()
        assertEquals(500L, record.frame.activeMs)
        assertEquals(Connected("c", 60000, "s"), record.frame.state)
        assertEquals(line.id, record.frame.lineId)
        assertEquals(CallMix(), mixes.last())
    }

    @Test fun identicalLineAtTheSameTickRetiresTheOldListenerBeforeReplayingTheClip() {
        val first = writer()
        val old = first.visit()
        assertTrue(old.gain())
        val voice = assertNotNull(path.current.value)
        val start = mixes.single()
        val next = assertNotNull(first.advance(old) {
            assertNull(first.screen(old))
            assertEquals(listOf(start, CallMix()), mixes)
            assertEquals(Receipt(key, initial, 2), record)
            assertSame(voice, path.current.value)
            assertFalse(path.acquire(VoiceOwner(VoiceOwner.Kind.RECORDING)))
            live = original.copy(line = line.copy(id = "L3"))
        })
        assertEquals(Receipt(key, initial.copy(lineId = "L3"), 3), record)
        assertNull(writer().recover(initial.copy()) { now })
        val fresh = next.visit()
        assertTrue(fresh.gain())
        val active = record
        now += 200
        assertNull(first.advance(old) { fail() })
        assertFalse(old.gain())
        old.sample()
        old.loss()
        assertNull(first.screen(old))
        assertEquals(active, record)
        assertEquals(listOf(start, CallMix(), start.copy(blip = null)), mixes)
        assertSame(voice, path.current.value)
        fresh.sample()
        assertEquals(ConnectedCall("c", "1:00", "s", listOf(caption)), next.screen(fresh))
        assertEquals(Save(open, Connected("c", 60000, "s"), "L3", 500), record.frame)
    }

    @Test fun finalIntervalIsCountedOnceAcrossANewSpeakerAndFocusGap() {
        val first = writer()
        val old = first.visit()
        assertTrue(old.gain())
        now += 175
        val row = Line("L3", caption.copy(speaker = "t"), "voice-3")
        val next = assertNotNull(first.advance(old) { live = original.copy(line = row) })
        val frame = Save(open, Connected("c", 59975, "t"), "L3", 475)
        assertEquals(frame, record.frame)
        now += 90000
        val fresh = next.visit()
        assertTrue(fresh.gain())
        assertEquals("voice-3", mixes.last().line)
        assertEquals(listOf(row.caption), next.screen(fresh)?.rows)
        now += 25
        fresh.loss()
        assertEquals(frame.copy(state = Connected("c", 60000, "t"), activeMs = 500), record.frame)
    }

    @Test fun missingRepeatedOrUnrelatedRevealLeavesTheOldLineSilent() {
        for (replacement in listOf(null, original, original.copy(line = null),
            original.copy(line = line.copy(id = "")), original.copy(line = line.copy(id = "L3", voice = "")),
            original.copy(key = key.copy(occurrence = 8), line = line.copy(id = "L3")),
            original.copy(call = CallOccurrence(false), line = line.copy(id = "L3")))) {
            live = original
            val first = writer()
            val old = first.visit()
            assertTrue(old.gain())
            assertNull(first.advance(old) { live = replacement })
            assertEquals(initial, record.frame)
            assertEquals(Status.Paused, record.status)
            assertEquals(CallMix(), mixes.last())
            assertFalse(old.gain())
        }
    }

    @Test fun competingReceiptDuringRevealSurvivesAllCallbacksFromTheOldLine() {
        val first = writer()
        val old = first.visit()
        assertTrue(old.gain())
        val replacement = Receipt(key.copy(occurrence = 8), initial)
        assertNull(first.advance(old) {
            live = original.copy(line = line.copy(id = "L3"))
            record = replacement
        })
        assertNull(first.advance(old) { fail() })
        old.sample()
        old.loss()
        assertEquals(replacement, record)
        assertEquals(CallMix(), mixes.last())
    }

    @Test fun absentOrChangedBindingOnGainHoldsTheSavedLineInSilence() {
        for (replacement in listOf(null, original.copy(line = null), original.copy(key = key.copy(occurrence = 8)),
            original.copy(line = line.copy(id = "L1")), original.copy(line = line.copy(voice = "other")),
            original.copy(line = line.copy(caption = caption.copy(words = "x"))))) {
            live = original
            val next = writer()
            val pending = next.visit()
            claimed = { live = replacement }
            assertFalse(pending.gain())
            assertNull(next.screen(pending))
            assertEquals(initial, record.frame)
            assertEquals(Status.Paused, record.status)
            assertTrue(mixes.isEmpty())
            assertNull(path.current.value)
        }
    }

    @Test fun unresolvableSavedLineCannotBecomeAnEmptyCallOrBorrowAnotherSpeaker() {
        val invalid = listOf(null, line.copy(id = "L1"), line.copy(caption = caption.copy(occurrence = "other")),
            line.copy(caption = caption.copy(speaker = "other")), line.copy(caption = caption.copy(words = " ")),
            line.copy(voice = ""))
        for (bad in invalid) {
            val changed = original.copy(line = bad)
            live = changed
            assertNull(writer(changed).recover(initial.copy()) { now })
        }
        assertTrue(mixes.isEmpty())
        assertEquals(Receipt(key, initial), record)
    }

    @Test fun replacementDuringOutputSilencesTheOldLineAndLeavesTheNewReceiptIntact() {
        val next = writer()
        val visit = next.visit()
        val replacement = Receipt(key.copy(occurrence = 8), initial, 2)
        onPlay = { record = replacement }
        assertFalse(visit.gain())
        assertNull(next.screen(visit))
        assertEquals(replacement, record)
        assertEquals(2, mixes.size)
        assertEquals(CallMix(), mixes.last())
        val other = CallOccurrence(true, "other")
        assertTrue(audio.select(other))
        assertTrue(audio.resumeRing(other))
        visit.loss()
        assertFalse(visit.gain())
        assertEquals(CallMix(cueLoop = "other", ringHaptic = true), mixes.last())
    }

    @Test fun explicitlyUnvoicedCaptionsAndAnEmptyConnectedCallUseOnlyTheBed() {
        for (row in listOf(line.copy(voice = null), null)) {
            val selection = original.copy(line = row)
            live = selection
            val frame = initial.copy(state = Connected("c", 59800, row?.caption?.speaker), lineId = row?.id)
            record = Receipt(key, frame, record.revision + 1)
            val next = writer(selection)
            val active = next.visit()
            assertTrue(active.gain())
            assertEquals("bed", mixes.last().voiceBed)
            assertFalse(mixes.last().duckBed)
            assertEquals(listOfNotNull(row?.caption), next.screen(active)?.rows)
            active.loss()
        }
    }
}
