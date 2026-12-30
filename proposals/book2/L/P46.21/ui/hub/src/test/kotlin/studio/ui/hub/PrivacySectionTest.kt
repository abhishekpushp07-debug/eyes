package studio.ui.hub

import org.junit.Assert.*
import org.junit.Test
import studio.services.core.consent.*
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage
import studio.services.core.telemetry.*
import studio.services.net.telemetry.BatchSender
import studio.services.net.telemetry.SendWindow
import studio.services.net.telemetry.UsageGate
import studio.ui.hub.first.AgeAnswer
import studio.ui.hub.privacy.PrivacySection

class PrivacySectionTest {
    @Test fun minorLockDuringFinalTermsReadKeepsOfflineDeletionAndHidesBothSwitches() {
        var finalRead = false
        lateinit var store: AppConsentStore
        store = AppConsentStore(ConsentSettings(), { purpose ->
            if (finalRead && purpose == Diagnostics) {
                finalRead = false
                store.answerMinor()
            }
            1
        }, { 7 }, queue::clear)
        val deletion = ForgetRequest(queue, settings, store, { online }) { deleted.addAll(it) }
        var reads = 0
        val panel = PrivacySection(store, queue, deletion, {
            if (deletion.pending && ++reads == 2) finalRead = true
            AgeAnswer.Adult
        }, { error("No preview lookup during deletion") }) {}
        store.recordChoices(usage = true, diagnostics = true, adult = true)
        assertTrue(queue.append(Usage, id, wire.encodeToByteArray()))
        assertNotNull(queue.reserveUsage(id))
        panel.deleteReports()

        val view = panel.view(true)
        assertTrue(store.minor)
        assertEquals(AgeAnswer.Under18, view.age)
        assertTrue(view.switches.isEmpty())
        assertNotNull(view.restriction)
        assertNull(view.preview)
        assertTrue(view.deletionPending)
        assertTrue(deleted.isEmpty())

        online = true
        deletion.trigger()
        assertEquals(listOf(id), deleted)
        assertFalse(deletion.pending)
        assertTrue(panel.view().switches.isEmpty())
    }

    @Test fun confirmedDeletionSurvivesFailedMarkerClearWithoutReplayingTheUpload() {
        var saved = ConsentSnapshot()
        var pending = false
        var elapsed = 0L
        var posts = 0
        fun session(attempt: Int) {
            val first = attempt == 0
            val flags = JournaledForgetSettings({ pending }) {
                if (attempt < 2 && !it) throw java.io.IOException()
                pending = it
            }
            val batches = flags.queue(disk) { 7 }
            val store = AppConsentStore(ConsentSettings(saved) { saved = it }, { 1 }, { 7 }, batches::clear)
            val deletion = ForgetRequest(batches, flags, store, { true }) { deleted.addAll(it) }
            val panel = PrivacySection(store, batches, deletion, { answer }, { id }) {}
            val sender = BatchSender(batches, store, { SendWindow(elapsed, true, false, true, flags.deletionPending) },
                UsageGate { it() }, {
                    assertArrayEquals(wire.encodeToByteArray(), it)
                    posts++
                    throw java.net.SocketTimeoutException()
                }, { 0L })
            if (first) {
                panel.setSharing(Usage, true)
                panel.setSharing(Diagnostics, true)
                assertTrue(batches.append(Usage, id, wire.encodeToByteArray()))
                sender.trigger()
                assertNotNull(panel.view(true).preview)
                assertThrows(java.io.IOException::class.java) { panel.deleteReports() }
                elapsed = 600_000L
            }
            if (attempt == 1) {
                assertTrue(panel.view().switches.single { it.purpose == Diagnostics }.enabled)
                panel.setSharing(Diagnostics, false)
                assertThrows(java.io.IOException::class.java) { deletion.trigger() }
            }
            val view = panel.view(true)
            assertEquals(first, view.switches.single { it.purpose == Diagnostics }.enabled)
            assertTrue(view.switches.single { it.purpose == Usage }.enabled)
            assertTrue(view.deletionPending)
            assertNull(view.preview)
            assertTrue(disk.data.isEmpty())
            assertFalse(batches.append(Usage, id, wire.encodeToByteArray()))
            sender.trigger()
            if (attempt == 2) {
                val held = store.state(Usage) as ConsentState.Granted
                deletion.trigger()
                assertNotSame(held, store.state(Usage))
                val recovered = panel.view(true)
                assertFalse(recovered.deletionPending)
                assertNull(recovered.preview)
                assertEquals(mapOf(Usage to true, Diagnostics to false),
                    recovered.switches.associate { it.purpose to it.enabled })
                sender.trigger()
                val fresh = BatchId(-1, 2)
                val body = wire.replace("0001", "0002").encodeToByteArray()
                assertTrue(batches.append(Usage, fresh, body))
                assertNull(panel.view(true).preview)
                assertArrayEquals(body, batches.body(Usage, fresh))
            }
            assertEquals(1, posts)
            assertEquals(listOf(id), deleted)
        }
        session(0)
        assertTrue(pending)
        session(1)
        assertTrue(pending)
        session(2)
        assertFalse(pending)
    }

    private inner class Restart {
        var version = 1
        var afterSave: (ConsentSnapshot) -> Unit = {}
        var saved = ConsentSnapshot()
        var marker: Withdrawal? = null
        var failRetirement = false
        private val journal = object : ConsentSettings.Journal {
            override fun read() = marker
            override fun replace(withdrawal: Withdrawal?) {
                if (withdrawal == null && failRetirement) throw java.io.IOException()
                marker = withdrawal
            }
        }
        var failSettings = false
        fun open(readAge: () -> AgeAnswer = { answer }): PrivacySection {
            val local = JournaledForgetSettings({ false }, {})
            val batches = local.queue(disk) { 7 }
            val choices = ConsentSettings(saved, journal) {
                if (failSettings) throw java.io.IOException()
                saved = it
                afterSave(it)
            }
            val store = AppConsentStore(choices, { version }, { 7 }, batches::clear)
            val deletion = ForgetRequest(batches, local, store, { false }) { error("offline") }
            return PrivacySection(store, batches, deletion, readAge, { id }) {}
        }
    }

    @Test fun interruptedWithdrawalSurvivesRestartBeforeAnyNewGrant() = with(Restart()) {
        val before = open()
        before.setSharing(Usage, true)
        before.setSharing(Diagnostics, true)
        val diagnostic = BatchId(1, 1)
        assertTrue(queue.append(Usage, id, wire.encodeToByteArray()))
        assertTrue(queue.append(Diagnostics, diagnostic, byteArrayOf(1)))
        assertNotNull(before.view(true).preview)

        disk.failWrite = true
        failSettings = true
        assertThrows(java.io.IOException::class.java) { before.setSharing(Usage, false) }
        assertNull(before.view(true).preview)
        assertTrue(saved.usage.state is ConsentState.Granted)
        assertEquals(ConsentState.Declined, marker?.usage)
        assertNull(marker?.diagnostics)
        failSettings = false
        assertThrows(java.io.IOException::class.java) { open() }
        assertNotNull(marker)

        disk.failWrite = false
        val after = open()
        val view = after.view(true)
        assertEquals(mapOf(Usage to false, Diagnostics to true), view.switches.associate { it.purpose to it.enabled })
        assertFalse(view.deletionPending)
        assertNull(view.preview)
        assertNull(marker)
        assertEquals(ConsentState.Declined, saved.usage.state)
        assertTrue(queue.pending(Usage).isEmpty())
        assertArrayEquals(byteArrayOf(1), queue.body(Diagnostics, diagnostic))
        after.setSharing(Usage, true)
        assertNull(after.view(true).preview)
    }

    @Test fun failedDiagnosticRetirementKeepsUsageUntilItsOwnTermsExpire() = with(Restart()) {
        val before = open()
        before.setSharing(Usage, true)
        before.setSharing(Diagnostics, true)
        val bytes = wire.encodeToByteArray()
        assertTrue(queue.append(Usage, id, bytes))
        assertTrue(queue.append(Diagnostics, BatchId(1, 1), byteArrayOf(1)))

        failRetirement = true
        assertThrows(java.io.IOException::class.java) { before.setSharing(Diagnostics, false) }
        assertThrows(java.io.IOException::class.java) { open() }
        assertNull(marker?.usage)
        assertEquals(ConsentState.Declined, marker?.diagnostics)
        assertTrue(queue.pending(Diagnostics).isEmpty())
        assertArrayEquals(bytes, queue.body(Usage, id))

        failRetirement = false
        assertNotNull(open().view(true).preview)
        assertNull(marker)
        var reads = 0
        val reopened = open {
            if (++reads == 2) version++ // The last age lookup crosses the usage terms change.
            answer
        }
        val view = reopened.view(true)
        assertNull(view.preview)
        assertEquals(mapOf(Usage to false, Diagnostics to false), view.switches.associate { it.purpose to it.enabled })
        assertEquals(ConsentState.Unknown, saved.usage.state)
        assertEquals(ConsentState.Declined, saved.diagnostics.state)
        assertTrue(disk.data.isEmpty())
        assertNull(marker)
    }

    @Test fun minorLockSurvivesJournalRetirementFailureAfterBothPurges() = with(Restart()) {
        val before = open()
        before.setSharing(Usage, true)
        before.setSharing(Diagnostics, true)
        assertTrue(queue.append(Usage, id, wire.encodeToByteArray()))
        assertTrue(queue.append(Diagnostics, BatchId(1, 1), byteArrayOf(1)))
        assertNotNull(before.view(true).preview)

        failRetirement = true
        answer = AgeAnswer.Under18
        assertThrows(java.io.IOException::class.java) { before.view(true) }
        assertTrue(disk.data.isEmpty())
        assertTrue(saved.minor)
        assertFalse(saved.usage.pendingClear || saved.diagnostics.pendingClear)
        assertEquals(Withdrawal(ConsentState.Declined, ConsentState.Declined, true), marker)

        answer = AgeAnswer.Adult
        assertThrows(java.io.IOException::class.java) { open() }
        assertTrue(disk.data.isEmpty())
        assertNotNull(marker)
        failRetirement = false
        val after = open()
        assertNull(marker)
        for (purpose in listOf(Usage, Diagnostics)) after.setSharing(purpose, true)
        val view = after.view(true)
        assertEquals(AgeAnswer.Under18, view.age)
        assertTrue(view.switches.isEmpty())
        assertNotNull(view.restriction)
        assertNull(view.preview)
        assertEquals(ConsentState.Declined, saved.usage.state)
        assertEquals(ConsentState.Declined, saved.diagnostics.state)
        assertTrue(disk.data.isEmpty())
    }

    @Test fun secondExpiredQueueRecoversFromJournalBeforeEitherSwitchCanResume() = with(Restart()) {
        val before = open()
        before.setSharing(Usage, true)
        before.setSharing(Diagnostics, true)
        val diagnostic = BatchId(1, 1)
        assertTrue(queue.append(Usage, id, wire.encodeToByteArray()))
        assertTrue(queue.append(Diagnostics, diagnostic, byteArrayOf(1)))

        version++
        // The first queue was replaced. Fail the next settings and queue replacements.
        afterSave = {
            if (it.usage == ConsentDecision()) {
                disk.failWrite = true
                failSettings = true
            }
        }
        assertThrows(java.io.IOException::class.java) { before.view(true) }
        assertTrue(queue.pending(Usage).isEmpty())
        assertArrayEquals(byteArrayOf(1), queue.body(Diagnostics, diagnostic))
        assertEquals(ConsentState.Unknown, marker?.diagnostics)
        assertTrue(saved.diagnostics.state is ConsentState.Granted)
        afterSave = {}
        failSettings = false
        assertThrows(java.io.IOException::class.java) { open() }
        assertNotNull(marker)

        disk.failWrite = false
        // Even a rollback of the wording cannot resurrect the interrupted grant.
        version--
        val after = open()
        assertNull(marker)
        assertTrue(disk.data.isEmpty())
        assertEquals(listOf(false, false), after.view(true).switches.map { it.enabled })
        after.setSharing(Diagnostics, true)
        assertEquals(listOf(false, true), after.view().switches.map { it.enabled })
        after.setSharing(Usage, true)
        val renewed = after.view(true)
        assertEquals(listOf(true, true), renewed.switches.map { it.enabled })
        assertNull(renewed.preview)
        assertTrue(queue.pending(Diagnostics).isEmpty())
    }

    @Test fun minorRecordedDuringAgeReadOverridesTheReturnedAdultAnswer() {
        prepare()
        var lookups = 0
        val reader = PrivacySection(consent, queue, forget, {
            consent.answerMinor()
            AgeAnswer.Adult
        }, { lookups++; id }) {}
        val view = reader.view(true)
        assertEquals(AgeAnswer.Under18, view.age)
        assertTrue(view.switches.isEmpty())
        assertNotNull(view.restriction)
        assertNull(view.preview)
        assertEquals(0, lookups)
        assertTrue(disk.data.isEmpty())
    }

    private val disk = object : QueueFile {
        var data = byteArrayOf()
        var failWrite = false
        override fun read() = data.copyOf()
        override fun replace(bytes: ByteArray) {
            if (failWrite) throw java.io.IOException()
            data = bytes.copyOf()
        }
        override fun reportCorruptSnapshot() = error("corruption")
    }
    private val settings = JournaledForgetSettings({ false }, {})
    private var onDayRead: () -> Unit = {}
    private val queue = settings.queue(disk) {
        onDayRead()
        7
    }
    private var words = 1
    private var diagnosticWords = 1
    private val consent = AppConsentStore(ConsentSettings(), { if (it == Usage) words else diagnosticWords },
        { 7 }, queue::clear)
    private var online = false
    private val deleted = mutableListOf<BatchId>()
    private val forget = ForgetRequest(queue, settings, consent, { online }) { deleted.addAll(it) }
    private var answer = AgeAnswer.Adult
    private val id = BatchId(-1, 1)
    private var last: BatchId? = id
    private var policy = false
    private val section = PrivacySection(consent, queue, forget, { answer }, { last }) { policy = true }
    private val wire = """{"id":"ffffffffffffffff0000000000000001","day":7,"appVersion":1,"titleVersion":2,""" +
        """"language":"Hi","events":[{"title":"SampleA","episode":2,"kind":"began"},""" +
        """{"title":"SampleA","episode":2,"kind":"ended","lengthBucket":3}]}"""

    private fun prepare(body: String = wire) {
        section.setSharing(Usage, true)
        section.setSharing(Diagnostics, true)
        assertTrue(queue.append(Usage, id, body.encodeToByteArray()))
        assertTrue(queue.append(Diagnostics, BatchId(1, 1), byteArrayOf(1)))
    }

    @Test fun fieldsMatchTheExactDispatchAndLeaveNoPreviewCopy() {
        prepare()
        assertNull(section.view().preview)
        val view = section.view(true)
        assertEquals(2, view.switches.filter { it.enabled }.size)
        val lines = requireNotNull(view.preview)
        assertTrue(lines.contains("\"episode\":2,"))
        var sent: ByteArray? = null
        BatchSender(queue, consent, { SendWindow(1, true, false, true, false) },
            UsageGate { it() }, { sent = it; 204 }).trigger()
        assertArrayEquals(lines.joinToString("").encodeToByteArray(), sent)
        assertNull(section.view(true).preview)
        section.openPolicy()
        assertTrue(policy)
    }

    @Test fun oneTapClearsOnlyTheChosenPurpose() {
        prepare()
        section.setSharing(Usage, false)
        assertTrue(queue.pending(Usage).isEmpty())
        assertNull(section.view(true).preview)
        assertEquals(listOf(BatchId(1, 1)), queue.pending(Diagnostics))
        section.setSharing(Usage, true)
        assertNull(section.view(true).preview)
        section.setSharing(Diagnostics, false)
        assertTrue(disk.data.isEmpty())
        assertTrue(consent.state(Usage) is ConsentState.Granted)
    }

    @Test fun minorCannotReenableFromAnOldView() {
        prepare()
        answer = AgeAnswer.Under18
        val view = section.view(true)
        assertEquals(AgeAnswer.Under18, view.age)
        assertTrue(view.switches.isEmpty())
        assertNotNull(view.restriction)
        answer = AgeAnswer.Adult
        assertNull(view.preview)
        for (p in Purpose.entries) {
            section.setSharing(p, true)
            assertEquals(ConsentState.Declined, consent.state(p))
        }
        assertTrue(disk.data.isEmpty())
    }

    @Test fun noSilentGrantOrFallbackToAnOlderEpisode() {
        answer = AgeAnswer.Unanswered
        section.setSharing(Usage, true)
        assertEquals(ConsentState.Unknown, consent.state(Usage))
        answer = AgeAnswer.Adult
        prepare()
        last = null
        assertNull(section.view(true).preview)
        last = BatchId(9, 9)
        assertNull(section.view(true).preview)
        last = id
        words++
        assertNull(section.view(true).preview)
        assertTrue(queue.pending(Usage).isEmpty())
    }

    @Test fun deletionDuringFinalAgeReadRetiresThePreviewButKeepsBothSwitches() {
        prepare()
        var reads = 0
        val panel = PrivacySection(consent, queue, forget, {
            if (++reads == 2) section.deleteReports()
            answer
        }, { last }) {}
        val rendered = panel.view(true)
        assertEquals(2, reads)
        assertFalse(rendered.deletionPending)
        assertTrue(disk.data.isEmpty())
        assertNull(rendered.preview)
        assertEquals(mapOf(Usage to true, Diagnostics to true), rendered.switches.associate { it.purpose to it.enabled })
        assertEquals(section.view().switches, rendered.switches)
    }

    @Test fun offlineDeletionDuringFinalAgeReadKeepsBothChoicesAndThePendingNotice() {
        prepare()
        queue.reserveUsage(id)
        var reads = 0
        val panel = PrivacySection(consent, queue, forget, {
            if (++reads == 2) section.deleteReports()
            answer
        }, { last }) {}
        val rendered = panel.view(true)
        assertEquals(2, reads)
        assertTrue(rendered.deletionPending)
        assertNull(rendered.preview)
        assertEquals(mapOf(Usage to true, Diagnostics to true), rendered.switches.associate { it.purpose to it.enabled })
        assertTrue(deleted.isEmpty())
        assertEquals(section.view().switches, rendered.switches)
    }

    @Test fun finalAgeReadCanEnableEitherPurposeWithoutRestoringDeletedBytes() {
        for (purpose in Purpose.entries) {
            prepare()
            section.setSharing(purpose, false)
            var reads = 0
            val panel = PrivacySection(consent, queue, forget, {
                if (++reads == 2) {
                    section.deleteReports()
                    section.setSharing(purpose, true)
                }
                answer
            }, { last }) {}
            val rendered = panel.view(true)
            assertEquals(2, reads)
            assertEquals(section.view().switches, rendered.switches)
            assertEquals(2, rendered.switches.count { it.enabled })
            assertNull(rendered.preview)
            assertTrue(disk.data.isEmpty())
        }
    }

    @Test fun dispatchDuringFinalAgeReadRemovesTheExampleWithoutChangingConsent() {
        prepare()
        var reads = 0
        val panel = PrivacySection(consent, queue, forget, {
            if (++reads == 2) {
                BatchSender(queue, consent, { SendWindow(1, true, false, true, false) },
                    UsageGate { it() }, {
                        assertArrayEquals(wire.encodeToByteArray(), it)
                        204
                    }).trigger()
            }
            answer
        }, { last }) {}
        val rendered = panel.view(true)
        assertTrue(queue.pending(Usage).isEmpty())
        assertEquals(listOf(id), queue.remembered())
        assertNull(rendered.preview)
        assertEquals(2, rendered.switches.count { it.enabled })
    }

    @Test fun unstableChoicesRequireAFreshViewAfterTwoRechecks() {
        prepare()
        var reads = 0
        val panel = PrivacySection(consent, queue, forget, {
            reads++
            check(reads <= 4)
            if (reads > 1) {
                section.setSharing(Usage, reads % 2 == 1)
                section.setSharing(Diagnostics, reads % 2 == 0)
            }
            answer
        }, { last }) {}
        val rendered = panel.view(true)
        assertEquals(4, reads)
        assertNotNull(rendered.restriction)
        assertTrue(rendered.switches.isEmpty())
        assertNull(rendered.preview)
        assertEquals(2, section.view().switches.size)
    }

    @Test fun instantDeletionRetiresHeldWorkWithoutChangingEitherChoice() {
        prepare()
        val held = Purpose.entries.associateWith { consent.state(it) as ConsentState.Granted }
        section.deleteReports()
        assertFalse(forget.pending)
        assertTrue(deleted.isEmpty())
        assertTrue(disk.data.isEmpty())
        for ((purpose, grant) in held) {
            val current = consent.state(purpose)
            assertEquals(grant, current)
            assertNotSame(grant, current)
        }
    }

    @Test fun deletionShowsPendingWhileOfflineAndRetiresOnlyKnownIds() {
        prepare()
        queue.reserveUsage(id)
        val held = consent.state(Diagnostics)
        section.deleteReports()
        assertNotSame(held, consent.state(Diagnostics))
        assertTrue(section.view(true).deletionPending)
        assertNull(section.view(true).preview)
        assertTrue(deleted.isEmpty())
        online = true
        forget.trigger()
        assertFalse(section.view().deletionPending)
        assertEquals(listOf(id), deleted)
        assertTrue(disk.data.isEmpty())
    }

    @Test fun interruptedDeletionDuringPreviewKeepsTheOfflineOptOut() {
        prepare()
        queue.reserveUsage(id)
        val reader = PrivacySection(consent, queue, forget, { answer }, {
            disk.failWrite = true
            assertThrows(java.io.IOException::class.java) { section.deleteReports() }
            disk.failWrite = false
            section.setSharing(Diagnostics, false)
            id
        }) {}
        val view = reader.view(true)
        assertTrue(view.deletionPending)
        assertNull(view.preview)
        assertFalse(view.switches.single { it.purpose == Diagnostics }.enabled)
        assertTrue(view.switches.single { it.purpose == Usage }.enabled)
        assertFalse(queue.append(Usage, BatchId(0, 2), wire.encodeToByteArray()))
        forget.trigger()
        assertTrue(section.view(true).deletionPending)
        assertTrue(deleted.isEmpty())
        online = true
        forget.trigger()
        assertEquals(listOf(id), deleted)
        assertTrue(disk.data.isEmpty())
        assertEquals(ConsentState.Declined, consent.state(Diagnostics))
        assertNull(section.view(true).preview)
    }

    @Test fun diagnosticsOffDuringPreviewSurvivesAnUnconfirmedTwoPurposeDeletion() {
        var saved = ConsentSnapshot()
        var pending = false
        val crash = BatchId(1, 1)
        val attempts = mutableListOf<Set<BatchId>>()
        fun open(confirm: Boolean): Pair<PrivacySection, ForgetRequest> {
            val flags = JournaledForgetSettings({ pending }, { pending = it })
            val batches = flags.queue(disk) { 7 }
            val choices = ConsentSettings(saved) { saved = it }
            val store = AppConsentStore(choices, { 1 }, { 7 }, batches::clear)
            val deletion = ForgetRequest(batches, flags, store, { online }) {
                attempts.add(it)
                confirm
            }
            val controls = PrivacySection(store, batches, deletion, { answer }, { id }) {}
            val reader = PrivacySection(store, batches, deletion, { answer }, {
                controls.setSharing(Diagnostics, false)
                controls.deleteReports()
                id
            }) {}
            if (!pending) {
                controls.setSharing(Usage, true)
                controls.setSharing(Diagnostics, true)
                assertTrue(batches.append(Usage, id, wire.encodeToByteArray()))
                assertTrue(batches.append(Diagnostics, crash, byteArrayOf(1)))
                assertNotNull(batches.reserveUsage(id))
                assertNotNull(batches.reserveCrash(batches.selectCrashes().single()))
            }
            return reader to deletion
        }
        val (before, retry) = open(false)
        val view = before.view(true)
        assertTrue(view.deletionPending)
        assertNull(view.preview)
        assertTrue(attempts.isEmpty())
        online = true
        retry.trigger()
        assertTrue(pending)
        assertEquals(listOf(setOf(id, crash)), attempts)

        val (after, resumed) = open(true)
        val restored = after.view(true)
        assertNull(restored.preview)
        assertTrue(restored.deletionPending)
        assertEquals(mapOf(Usage to true, Diagnostics to false), restored.switches.associate { it.purpose to it.enabled })
        resumed.trigger()
        assertEquals(listOf(setOf(id, crash), setOf(id, crash)), attempts)
        assertFalse(after.view().deletionPending)
        assertTrue(disk.data.isEmpty())
    }

    @Test fun lookupCannotSubstituteAnotherGrantEvenForTheSameId() {
        prepare()
        val reader = PrivacySection(consent, queue, forget, { answer }, {
            section.setSharing(Usage, false)
            section.setSharing(Usage, true)
            assertTrue(queue.append(Usage, id, wire.encodeToByteArray()))
            id
        }) {}
        assertNull(reader.view(true).preview)
        assertNotNull(section.view(true).preview)
    }

    @Test fun changedUsageTermsDuringQueueReadSuppressTheExampleImmediately() {
        prepare()
        onDayRead = {
            onDayRead = {}
            words++
        }
        val view = section.view(true)
        assertEquals(2, words)
        assertNull(view.preview)
        assertEquals(mapOf(Usage to false, Diagnostics to true), view.switches.associate { it.purpose to it.enabled })
        assertTrue(queue.pending(Usage).isEmpty())
        assertEquals(listOf(BatchId(1, 1)), queue.pending(Diagnostics))
    }

    @Test fun diagnosticPurgeCanAlsoInvalidateTheUsagePreview() {
        prepare()
        diagnosticWords++
        var reads = 0
        onDayRead = { if (++reads == 2) words++ }
        val view = section.view(true)
        assertEquals(2, words)
        assertNull(view.preview)
        assertEquals(mapOf(Usage to false, Diagnostics to false), view.switches.associate { it.purpose to it.enabled })
        assertTrue(disk.data.isEmpty())
    }

    @Test fun usagePurgeRechecksDiagnosticTermsBeforeReturningEitherSwitch() {
        prepare()
        var reads = 0
        onDayRead = {
            when (++reads) {
                1 -> words++ // The preview body was requested under the previous terms.
                2 -> diagnosticWords++ // Clearing usage invalidates the other grant.
            }
        }
        val view = section.view(true)
        assertEquals(2, diagnosticWords)
        assertNull(view.preview)
        assertEquals(mapOf(Usage to false, Diagnostics to false), view.switches.associate { it.purpose to it.enabled })
        assertTrue(disk.data.isEmpty())
    }

    @Test fun minorAnswerDuringTermsPurgeHidesBothSwitchesInTheSameView() {
        prepare()
        diagnosticWords++
        onDayRead = { answer = AgeAnswer.Under18 }
        val view = section.view()
        assertEquals(AgeAnswer.Under18, view.age)
        assertNotNull(view.restriction)
        assertTrue(view.switches.isEmpty())
        assertNull(view.preview)
        assertTrue(consent.minor)
        assertTrue(disk.data.isEmpty())
    }

    @Test fun malformedAndMismatchedBodiesAreNeverDisplayed() {
        for (body in listOf(wire.replace("Hi", "Unlisted"), wire.replace("0001", "0002"),
            wire.replace("began", "other"), wire.substringBefore("[") + "[{}]}",
            wire.replace("\"day\":7", "\"day\":2147483648"), wire.replace("3}", "3,\"extra\":0}"))) {
            prepare(body)
            assertNull(section.view(true).preview)
            queue.clearPending()
        }
    }
}
