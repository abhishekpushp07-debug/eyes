package studio.app

import java.io.File
import java.nio.file.FileSystems
import java.nio.file.StandardWatchEventKinds.ENTRY_MODIFY
import java.util.concurrent.TimeUnit.MILLISECONDS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.app.dev.HotReload
import studio.app.dev.HotReload.Accepted
import studio.app.dev.HotReload.Active
import studio.app.dev.HotReload.Edition
import studio.app.dev.HotReload.Entry
import studio.app.dev.HotReload.Frame
import studio.app.dev.HotReload.Pack
import studio.app.dev.HotReload.Row
import studio.app.dev.ReloadOwner
import studio.app.dev.ReloadOwner.Signal.DRAINED
import studio.app.dev.ReloadOwner.Signal.TERMINAL
import studio.platform.dev.DevPacks
import studio.platform.dev.DevPacks.Snapshot
import studio.script.cli.WatchDraft
import studio.script.cli.WatchDraft.Event
import studio.script.cli.WatchDraft.Prepare
import studio.script.compiler.incremental.CompileCache
import studio.script.compiler.incremental.CompiledEpisode
import studio.script.compiler.incremental.EpisodeSource
import studio.script.compiler.incremental.EpisodeSummary
import studio.script.compiler.incremental.InputHashes

class AuthoringLoopTest {
    @get:Rule val temp = TemporaryFolder()
    private val episode = "s1/e01.pack"
    private val original = "q1=A\nq2=B\nrow=one"
    private val journal = listOf(Entry("q1", 1, "A"), Entry("q2", 2, "B"))
    private var grant: WatchDraft.Grant? = WatchDraft.Grant(1)
    private val watch = WatchDraft({ grant })
    private val installation = DevPacks.Installation()
    private var enrolled: Prepare? = null

    private fun current(): Snapshot? {
        if (enrolled?.let(watch::isCurrent) != true) evict()
        return installation.current
    }

    private fun evict() {
        installation.evict()
        enrolled = null
    }

    private fun changeGrant(next: WatchDraft.Grant?) {
        grant = next
        watch.grantChanged(next)
        // An incomplete marker can end observation without another selection check.
        if (watch.pending?.let(watch::isCurrent) != true) evict()
    }

    private fun resolve(attempt: Prepare) {
        val answer = WatchDraft.Grant(attempt.epoch + 1, attempt)
        changeGrant(answer)
        assertTrue(watch.voidUndispatched(answer))
    }

    private fun watchSaves(
        await: (Long?) -> Event,
        compile: () -> WatchDraft.Result,
        printLine: (String) -> Unit = {},
        nanoTime: () -> Long = { 0L },
    ) {
        watch.run({ delay ->
            val event = await(delay)
            if (event == Event.SAVE) evict()
            event
        }, compile, printLine, nanoTime)
    }

    private fun install(attempt: Prepare): Snapshot? {
        if (!watch.isCurrent(attempt)) return null
        val good = assertNotNull(watch.lastGood)
        installation.install(good.number, good.ids.associateWith(good::pack))
        enrolled = attempt
        return current()
    }

    private fun built(packs: Map<String, ByteArray>) = WatchDraft.Built(packs + mapOf(
        "title.pack" to "demo".encodeToByteArray(),
        "index.json" to "[\"$episode\"]".encodeToByteArray(),
    ), listOf(episode))

    private fun successfulSave(text: String) {
        val events = ArrayDeque(listOf(Event.SAVE, Event.QUIET, Event.CLOSED))
        watchSaves({ events.removeFirst() }, { built(mapOf(episode to text.encodeToByteArray())) })
    }

    private fun prepareCopy(text: String = original): Prepare {
        successfulSave(text)
        return assertNotNull(watch.prepare())
    }

    private fun failedSave(attempt: Prepare) {
        val previous = assertNotNull(watch.lastGood)
        val issue = WatchDraft.Diagnostic("demo.ops", 1, 1, "?", "Unknown opcode", "Remove the symbol.")
        val events = ArrayDeque(listOf(Event.SAVE, Event.QUIET, Event.CLOSED))
        val output = mutableListOf<String>()
        watchSaves({ delay ->
            // No polling current() here. The save itself must retire the installation.
            if (delay != null) assertNull(installation.current)
            events.removeFirst()
        }, { WatchDraft.Failed(listOf(issue)) }, {
            assertNull(enrolled)
            output += it
        })
        assertEquals(listOf(issue.render()), output)
        assertSame(previous, watch.lastGood)
        assertSame(attempt, watch.pending)
        assertFalse(watch.isCurrent(attempt))
        assertNull(install(attempt))
        assertNull(watch.prepare())
    }

    // Synthetic opcodes only. A question consumes one input and a row has no world effect.
    private fun decode(bytes: ByteArray): Pack<Int, Int, String> {
        val text = bytes.decodeToString(throwOnInvalidSequence = true)
        val rows = text.lines().mapIndexed { i, line -> Row(line.substringBefore('='), i + 1, line.substringAfter('=')) }
        val shape = rows.map { if (it.anchor.startsWith("q")) it.words else it.anchor }
        val edition = Edition("demo/s1/e01", InputHashes.sha256(bytes).toHexString(), shape.joinToString("/"))
        fun frame(n: Int) = Frame(n, 17L + n, if (n < 2) rows.take(n + 1) else rows)
        return Pack(edition, { frame(0) }, { n, input ->
            if (n >= 2 || input != n + 1) null else Accepted(rows[n].anchor, rows[n].words, frame(input))
        }, { rows[2].words })
    }

    @Test fun failedSaveOnFinalMarkerReadWithdrawsBeforeDebounceAndAllowsOnlyAFreshGeneration() {
        val attempt = prepareCopy()
        var pin = assertNotNull(install(attempt))
        var markers = 0
        val observer = DevPacks(::current, { name ->
            if (name == "generation") {
                if (++markers == 2) failedSave(attempt)
                pin.generation.toString().encodeToByteArray()
            } else pin.file(name)
        }, { _, _ -> true }, { _, _ -> error("Unexpected rejection") })
        assertNull(observer.changed("generation"))
        assertNull(observer.changed("generation"))
        assertEquals(2, markers)
        resolve(attempt)
        pin = assertNotNull(install(prepareCopy()))
        assertEquals(2L, pin.generation)
        assertSame(pin, observer.changed("generation"))
        assertNull(observer.changed("generation"))
        assertEquals(4, markers)
    }

    @Test fun successfulRetryCannotReplaceAPendingPrepareOrRedrawBeforeIndependentResolution() {
        val first = prepareCopy()
        var pin = assertNotNull(install(first))
        val observer = DevPacks(::current, { name ->
            if (name == "generation") pin.generation.toString().encodeToByteArray() else pin.file(name)
        }, { _, _ -> true }, { _, _ -> error("Unexpected rejection") })
        val accepted = assertNotNull(observer.changed("generation"))
        val pack = decode(accepted.file(episode))
        val old = Active(pack.edition, journal, assertNotNull(pack.advance(1, 2)).frame)
        val fixed = original.replace("one", "two")
        failedSave(first)
        successfulSave(fixed)
        val retry = assertNotNull(watch.lastGood)
        assertEquals(2L, retry.number)
        assertEquals(fixed, retry.pack(episode).decodeToString())
        assertSame(first, watch.pending)
        assertNull(watch.prepare())
        assertNull(install(first))
        assertNull(installation.current)
        assertNull(observer.changed("generation"))
        assertNull(HotReload.changed<Snapshot, Int, Int, String>(accepted, ::current, old) { error("Stale load") })

        val answer = WatchDraft.Grant(2, first)
        assertFalse(watch.voidUndispatched(answer))
        assertSame(first, watch.pending)
        changeGrant(answer)
        assertTrue(watch.voidUndispatched(answer))
        assertNull(watch.prepare())
        val fresh = prepareCopy(fixed)
        pin = assertNotNull(install(fresh))
        assertEquals(3L, pin.generation)
        assertFalse(watch.voidUndispatched(answer))
        assertSame(fresh, watch.pending)
        val next = assertNotNull(observer.changed("generation"))
        assertSame(pin, next)
        assertNull(observer.changed("generation"))
        val redraw = assertNotNull(HotReload.changed(next, ::current, old) { decode(it.file(episode)) })
        assertEquals("two", redraw.active.frame.rows[redraw.active.frame.shown - 1].words)
        assertEquals(old.frame.hash, redraw.active.frame.hash)
    }

    @Test fun grantLossOnAnIncompleteRetryMarkerRetiresTheInstallationEvenIfTheGrantReturns() {
        val first = prepareCopy()
        assertNotNull(install(first))
        failedSave(first)
        val fixed = original.replace("one", "two")
        successfulSave(fixed)
        assertNull(watch.prepare())
        resolve(first)
        val retry = prepareCopy(fixed)
        val prior = assertNotNull(grant)
        var pin = assertNotNull(install(retry))
        assertEquals(3L, pin.generation)
        var markers = 0
        val observer = DevPacks(::current, { name ->
            if (name != "generation") pin.file(name)
            else if (++markers == 2) {
                changeGrant(null)
                null
            } else pin.generation.toString().encodeToByteArray()
        }, { _, _ -> true }, { _, _ -> error("Unexpected rejection") })
        assertNull(observer.changed("generation"))
        assertEquals(2, markers)
        assertNull(installation.current)
        assertNull(enrolled)
        changeGrant(prior)
        assertNull(install(retry))
        assertNull(observer.changed("generation"))
        assertEquals(2, markers)
        assertSame(retry, watch.pending)
        assertEquals(3L, watch.lastGood?.number)

        resolve(retry)
        assertNull(watch.prepare())
        pin = assertNotNull(install(prepareCopy(fixed)))
        assertEquals(4L, pin.generation)
        assertSame(pin, observer.changed("generation"))
        assertNull(observer.changed("generation"))
        assertEquals(4, markers)
    }

    @Test fun failedSaveDuringHistoryDiscardsTheRedrawAndBlocksAnotherLoad() {
        val attempt = prepareCopy()
        val pin = assertNotNull(install(attempt))
        val observer = DevPacks(::current, { name ->
            if (name == "generation") "1".encodeToByteArray() else pin.file(name)
        }, { _, _ -> true }, { _, _ -> error("Unexpected rejection") })
        val accepted = assertNotNull(observer.changed("generation"))
        val pack = decode(accepted.file(episode))
        val old = Active(pack.edition, journal, assertNotNull(pack.advance(1, 2)).frame)
        assertNull(HotReload.changed(accepted, ::current, old) {
            Pack(pack.edition, pack.start, pack.advance) {
                failedSave(attempt)
                pack.history()
            }
        })
        assertNull(installation.current)
        assertNull(HotReload.changed<Snapshot, Int, Int, String>(accepted, ::current, old) { error("Stale load") })
        assertNull(observer.changed("generation"))
    }

    @Test fun aLaterPrepareCannotReviveThePreviousInstallationDuringLoad() {
        val first = prepareCopy()
        val pin = assertNotNull(install(first))
        val observer = DevPacks(::current, { name ->
            if (name == "generation") "1".encodeToByteArray() else pin.file(name)
        }, { _, _ -> true }, { _, _ -> error("Unexpected rejection") })
        val accepted = assertNotNull(observer.changed("generation"))
        val pack = decode(accepted.file(episode))
        val old = Active(pack.edition, journal, assertNotNull(pack.advance(1, 2)).frame)
        val stale = HotReload.changed(accepted, ::current, old) {
            resolve(first)
            prepareCopy()
            pack
        }
        assertNull(stale)
        assertNull(current())
        val second = assertNotNull(watch.pending)
        val fresh = assertNotNull(install(second))
        assertNotSame(accepted, fresh)
        assertEquals(2L, fresh.generation)
        assertNull(install(first))
        assertSame(fresh, current())
    }

    @Test fun identicalReinstallInterruptsObservationAndReplay() {
        val attempt = prepareCopy()
        val first = assertNotNull(install(attempt))
        val reads = mutableListOf<String>()
        val observer = DevPacks(::current, { name ->
            reads += name
            if (reads.size == 1) {
                evict()
                assertNull(current())
                assertNotNull(install(attempt))
            }
            if (name == "generation") "1".encodeToByteArray() else first.file(name)
        }, { _, _ -> true }, { _, _ -> error("Unexpected rejection") })
        assertNull(observer.changed("generation"))
        assertEquals(listOf("generation"), reads)
        val accepted = assertNotNull(observer.changed("generation"))
        assertNotSame(first, accepted)
        val pack = decode(accepted.file(episode))
        val old = Active(pack.edition, journal, assertNotNull(pack.advance(1, 2)).frame)
        assertNull(HotReload.changed(accepted, ::current, old) {
            evict()
            assertNotSame(accepted, assertNotNull(install(attempt)))
            pack
        })
        assertNull(observer.changed("generation"))
        assertSame(attempt, watch.pending)
    }

    private fun debugOwner(
        observed: () -> Snapshot? = ::current,
        selection: () -> Snapshot? = ::current,
    ): ReloadOwner<Snapshot, Int, Int, String> {
        val first = decode(original.encodeToByteArray())
        val initial = Active(first.edition, journal, assertNotNull(first.advance(1, 2)).frame)
        val observer = DevPacks(observed, { name ->
            val pin = assertNotNull(current())
            if (name == "generation") pin.generation.toString().encodeToByteArray() else pin.file(name)
        }, { _, _ -> true }, { _, _ -> error("Unexpected rejection") })
        return ReloadOwner(initial, observer::changed, selection) { decode(it.file(episode)) }
    }

    @Test fun onlyTheCurrentOutputCanReleaseTheWaitingRowAndHistoryInEitherSignalOrder() {
        val owner = debugOwner()
        var cuts = 0
        val old = owner.bindOutput { cuts++ }
        val first = prepareCopy(original.replace("one", "two"))
        assertNotNull(install(first))
        owner.changed("generation")
        old(TERMINAL)
        old(TERMINAL)
        assertNull(owner.redraw)
        assertEquals(1, cuts)
        old(DRAINED)
        val shown = assertNotNull(owner.redraw)
        assertEquals("two", shown.history)

        resolve(first)
        val next = owner.bindOutput { cuts++ }
        val second = prepareCopy(original.replace("one", "three"))
        assertNotNull(install(second))
        owner.changed("generation")
        next(DRAINED)
        old(TERMINAL)
        old(DRAINED)
        assertSame(shown, owner.redraw)
        owner.changed("generation")
        assertEquals(2, cuts)
        next(TERMINAL)
        val replacement = assertNotNull(owner.redraw)
        assertEquals("three", replacement.history)
        assertEquals("three", replacement.active.frame.rows.last().words)
        assertEquals(shown.active.frame.hash, replacement.active.frame.hash)
    }

    @Test fun identicalReinstallDuringDrainDiscardsTheRedrawAndKeepsItsMarkerSpent() {
        val owner = debugOwner()
        val output = owner.bindOutput {}
        val first = prepareCopy()
        val pin = assertNotNull(install(first))
        owner.changed("generation")
        output(TERMINAL)
        evict()
        assertNotSame(pin, assertNotNull(install(first)))
        output(DRAINED)
        owner.changed("generation")
        assertNull(owner.redraw)
        assertSame(first, watch.pending)
        resolve(first)
        assertNotNull(install(prepareCopy()))
        owner.changed("generation")
        assertEquals("one", assertNotNull(owner.redraw).history)
    }

    @Test fun aNewerCheckedEditDuringTheFadeReplacesTheWaitingRedrawWithoutAnotherCut() {
        val owner = debugOwner()
        var cuts = 0
        val output = owner.bindOutput { cuts++ }
        val first = prepareCopy(original.replace("one", "two"))
        assertNotNull(install(first))
        owner.changed("generation")
        output(DRAINED)
        resolve(first)
        assertNotNull(install(prepareCopy(original.replace("one", "three"))))
        owner.changed("generation")
        assertNull(owner.redraw)
        assertEquals(1, cuts)
        output(TERMINAL)
        assertEquals("three", assertNotNull(owner.redraw).history)
    }

    @Test fun synchronousCutCannotPublishBeforeTheOwnerSeesWithdrawalOnReturn() {
        val owner = debugOwner()
        val first = prepareCopy()
        assertNotNull(install(first))
        lateinit var report: (ReloadOwner.Signal) -> Unit
        report = owner.bindOutput {
            report(DRAINED)
            report(TERMINAL)
            assertNull(owner.redraw)
            changeGrant(null)
        }
        owner.changed("generation")
        assertNull(owner.redraw)
        assertNull(installation.current)
        assertSame(first, watch.pending)
    }

    @Test fun reattachRecoversOnlyTheMissingEvidenceForTheRetiringRequest() {
        val owner = debugOwner()
        var evidence = emptySet<ReloadOwner.Signal>()
        val old = owner.bindOutput({ evidence }) {}
        val first = prepareCopy(original.replace("one", "two"))
        assertNotNull(install(first))
        owner.changed("generation")
        owner.setAttached(false)
        old(TERMINAL)
        owner.setAttached(true)
        assertNull(owner.redraw)
        owner.setAttached(false)
        evidence = setOf(DRAINED)
        owner.setAttached(true)
        val shown = assertNotNull(owner.redraw)
        assertEquals("two", shown.history)

        resolve(first)
        val next = owner.bindOutput {}
        assertNotNull(install(prepareCopy(original.replace("one", "three"))))
        owner.changed("generation")
        next(TERMINAL)
        owner.setAttached(false)
        owner.setAttached(true)
        assertSame(shown, owner.redraw)
        owner.setAttached(false)
        next(DRAINED)
        assertSame(shown, owner.redraw)
        owner.setAttached(true)
        assertEquals("three", assertNotNull(owner.redraw).history)
    }

    @Test fun inlineCompletionDuringRecoveryCannotOutrunSelectionWithdrawal() {
        val owner = debugOwner()
        lateinit var report: (ReloadOwner.Signal) -> Unit
        report = owner.bindOutput({
            report(TERMINAL)
            report(DRAINED)
            assertNull(owner.redraw)
            changeGrant(null)
            setOf(TERMINAL, DRAINED)
        }) {}
        assertNotNull(install(prepareCopy()))
        owner.changed("generation")
        owner.setAttached(false)
        owner.setAttached(true)
        assertNull(owner.redraw)
        assertNull(installation.current)
    }

    @Test fun lostCutAndProbeRepliesKeepTheRequestUntilTheSinkReportsDrain() {
        val owner = debugOwner()
        var cuts = 0
        var probes = 0
        lateinit var report: (ReloadOwner.Signal) -> Unit
        report = owner.bindOutput({
            if (++probes == 1) throw java.io.IOException("status unavailable")
            setOf(DRAINED)
        }) {
            cuts++
            report(TERMINAL)
            throw java.io.IOException("cut reply lost")
        }
        assertNotNull(install(prepareCopy(original.replace("one", "two"))))
        owner.changed("generation")
        assertNull(owner.redraw)
        owner.setAttached(false)
        owner.setAttached(true)
        assertNull(owner.redraw)
        owner.setAttached(false)
        owner.setAttached(true)
        assertEquals("two", assertNotNull(owner.redraw).history)
        assertEquals(1, cuts)
        assertEquals(2, probes)
    }

    @Test fun inlineReattachmentRecoversTheDrainLostByTheDepartingSurface() {
        val owner = debugOwner()
        var probes = 0
        var cuts = 0
        val report = owner.bindOutput({
            check(++probes <= 2)
            owner.setAttached(false)
            owner.setAttached(true)
            assertNull(owner.redraw)
            if (probes == 1) throw java.io.IOException("old surface gone")
            setOf(DRAINED)
        }) { cuts++ }
        assertNotNull(install(prepareCopy(original.replace("one", "two"))))
        owner.changed("generation")
        report(TERMINAL)
        owner.setAttached(false)
        owner.setAttached(true)
        assertEquals(2, probes)
        assertEquals(1, cuts)
        assertEquals("two", assertNotNull(owner.redraw).history)
    }

    @Test fun withdrawalAtFinalSelectionAfterSecondProbeDefersBothRowAndHistory() {
        lateinit var owner: ReloadOwner<Snapshot, Int, Int, String>
        var withdraw = false
        owner = debugOwner {
            if (withdraw) {
                withdraw = false
                owner.setAttached(false)
            }
            current()
        }
        var probes = 0
        val report = owner.bindOutput({
            if (++probes == 1) {
                owner.setAttached(false)
                owner.setAttached(true)
                emptySet()
            } else {
                withdraw = true
                setOf(DRAINED)
            }
        }) {}
        assertNotNull(install(prepareCopy(original.replace("one", "two"))))
        owner.changed("generation")
        report(TERMINAL)
        owner.setAttached(false)
        owner.setAttached(true)
        assertEquals(2, probes)
        assertNull(owner.redraw)
        owner.setAttached(true)
        val shown = assertNotNull(owner.redraw)
        assertEquals("two", shown.history)
        owner.setAttached(true)
        assertSame(shown, owner.redraw)
        assertEquals(2, probes)
    }

    @Test fun replacementInsideFinalSelectionCannotPublishTheDepartedSurfacesHistory() {
        lateinit var owner: ReloadOwner<Snapshot, Int, Int, String>
        val first = prepareCopy(original.replace("one", "two"))
        val old = assertNotNull(install(first))
        var replace = false
        owner = debugOwner {
            val captured = current()
            if (replace) {
                replace = false
                owner.setAttached(false)
                resolve(first)
                assertNotSame(old, assertNotNull(install(prepareCopy(original.replace("one", "three")))))
                owner.setAttached(true)
            }
            captured
        }
        val report = owner.bindOutput {}
        owner.changed("generation")
        report(DRAINED)
        replace = true
        report(TERMINAL)
        assertFalse(replace)
        assertNull(owner.redraw)
        owner.changed("generation")
        val shown = assertNotNull(owner.redraw)
        assertEquals("three", shown.history)
        assertEquals("three", shown.active.frame.rows.last().words)
    }

    @Test fun repeatedSurfaceChangesDeferUntilAStableSelectionRead() {
        lateinit var owner: ReloadOwner<Snapshot, Int, Int, String>
        var swaps = 0
        var unstable = false
        owner = debugOwner {
            if (unstable) {
                check(++swaps <= 2)
                owner.setAttached(false)
                owner.setAttached(true)
            }
            current()
        }
        val report = owner.bindOutput {}
        assertNotNull(install(prepareCopy(original.replace("one", "two"))))
        owner.changed("generation")
        report(TERMINAL)
        unstable = true
        report(DRAINED)
        assertEquals(2, swaps)
        assertNull(owner.redraw)
        unstable = false
        owner.setAttached(true)
        val shown = assertNotNull(owner.redraw)
        assertEquals("two", shown.history)
        owner.setAttached(true)
        assertSame(shown, owner.redraw)
    }

    @Test fun detachedEditSupersedesDeferredHistoryEvenWhenTheDepartingSurfaceReportsNoPin() {
        lateinit var owner: ReloadOwner<Snapshot, Int, Int, String>
        var interrupts = 0
        owner = debugOwner {
            if (interrupts > 0) {
                interrupts--
                owner.setAttached(false)
                owner.setAttached(true)
                null
            } else current()
        }
        val first = prepareCopy(original.replace("one", "two"))
        assertNotNull(install(first))
        owner.changed("generation")
        val visible = assertNotNull(owner.redraw)
        assertEquals("two", visible.history)
        resolve(first)

        val report = owner.bindOutput {}
        val second = prepareCopy(original.replace("one", "three"))
        assertNotNull(install(second))
        owner.changed("generation")
        report(TERMINAL)
        interrupts = 2
        report(DRAINED)
        assertEquals(0, interrupts)
        assertSame(visible, owner.redraw)

        owner.setAttached(false)
        resolve(second)
        assertNotNull(install(prepareCopy(original.replace("one", "four"))))
        owner.changed("generation")
        assertSame(visible, owner.redraw)
        interrupts = 1
        owner.setAttached(true)
        val latest = assertNotNull(owner.redraw)
        assertEquals("four", latest.history)
        assertEquals("four", latest.active.frame.rows.last().words)
        assertEquals(visible.active.journal, latest.active.journal)
        owner.setAttached(true)
        assertSame(latest, owner.redraw)
    }

    @Test fun unavailableSelectionDefersUntilAStableDifferentPinRetiresTheEdit() {
        lateinit var owner: ReloadOwner<Snapshot, Int, Int, String>
        var probe: () -> Snapshot? = ::current
        owner = debugOwner { probe() }
        val first = prepareCopy(original.replace("one", "two"))
        val previous = assertNotNull(install(first))
        owner.changed("generation")
        val visible = assertNotNull(owner.redraw)
        resolve(first)

        val report = owner.bindOutput {}
        val waiting = assertNotNull(install(prepareCopy(original.replace("one", "three"))))
        owner.changed("generation")
        report(TERMINAL)
        probe = { throw java.io.IOException("selection unavailable") }
        report(DRAINED)
        assertSame(visible, owner.redraw)

        var reads = 0
        probe = {
            if (++reads == 1) {
                owner.setAttached(false)
                owner.setAttached(true)
                waiting
            } else previous
        }
        owner.setAttached(true)
        assertEquals(2, reads)
        assertSame(visible, owner.redraw)
        probe = { error("The superseded edit must not be probed again") }
        owner.setAttached(false)
        owner.setAttached(true)
        assertSame(visible, owner.redraw)
        assertEquals("two", visible.history)
    }

    @Test fun returningSurfaceRecoversLostReadOnceAndUsesOnlyItsOwnSelection() {
        lateinit var owner: ReloadOwner<Snapshot, Int, Int, String>
        var probe: () -> Snapshot? = ::current
        owner = debugOwner { probe() }
        var reads = 0
        fun loseRead(): Nothing {
            reads++
            owner.setAttached(false)
            owner.setAttached(true)
            throw java.io.IOException("old surface closed")
        }

        val first = prepareCopy(original.replace("one", "two"))
        val pin = assertNotNull(install(first))
        val report = owner.bindOutput {}
        owner.changed("generation")
        report(TERMINAL)
        probe = { if (reads == 0) loseRead() else pin }
        report(DRAINED)
        val visible = assertNotNull(owner.redraw)
        assertEquals("two", visible.history)
        assertEquals("two", visible.active.frame.rows.last().words)
        resolve(first)

        probe = ::current
        val second = prepareCopy(original.replace("one", "three"))
        assertNotNull(install(second))
        val next = owner.bindOutput {}
        owner.changed("generation")
        next(DRAINED)
        probe = {
            if (reads == 1) loseRead()
            // Same bytes, different installation during the retry.
            assertNotNull(install(second))
        }
        next(TERMINAL)
        assertEquals(2, reads)
        assertSame(visible, owner.redraw)
        probe = { error("Replacement must retire the old edit") }
        owner.setAttached(true)
        assertSame(visible, owner.redraw)
    }

    @Test fun newerEditLosingSelectionDuringReplayCannotReleaseDeferredHistory() {
        lateinit var owner: ReloadOwner<Snapshot, Int, Int, String>
        var select: () -> Snapshot? = ::current
        owner = debugOwner { select() }
        val first = prepareCopy(original.replace("one", "two"))
        assertNotNull(install(first))
        owner.changed("generation")
        val shown = assertNotNull(owner.redraw)
        resolve(first)

        val deferred = prepareCopy(original.replace("one", "three"))
        assertNotNull(install(deferred))
        val report = owner.bindOutput {}
        owner.changed("generation")
        report(DRAINED)
        var departures = 0
        select = {
            check(++departures <= 2)
            owner.setAttached(false)
            owner.setAttached(true)
            throw java.io.IOException("surface closed")
        }
        report(TERMINAL)
        assertEquals(2, departures)
        assertSame(shown, owner.redraw)
        resolve(deferred)

        val overtaking = prepareCopy(original.replace("one", "four"))
        val pin = assertNotNull(install(overtaking))
        var loaded = false
        select = {
            if (loaded) throw java.io.IOException("selection unavailable after load")
            loaded = true
            pin
        }
        owner.changed("generation")
        assertTrue(loaded)
        select = { error("Neither interrupted edit is ready for attachment") }
        owner.setAttached(true)
        assertSame(shown, owner.redraw)
        assertEquals("two", shown.history)
        resolve(overtaking)

        select = ::current
        assertNotNull(install(prepareCopy(original.replace("one", "five"))))
        owner.changed("generation")
        val latest = assertNotNull(owner.redraw)
        assertEquals("five", latest.history)
        assertEquals("five", latest.active.frame.rows.last().words)
    }

    @Test fun unavailableObservationLeavesTheMarkerRetryableAndTheCurrentOutputAlone() {
        var unavailable = false
        val owner = debugOwner(observed = {
            if (unavailable) throw java.io.IOException("folder selection unavailable")
            current()
        })
        val first = prepareCopy(original.replace("one", "two"))
        assertNotNull(install(first))
        owner.changed("generation")
        val shown = assertNotNull(owner.redraw)
        resolve(first)

        val next = prepareCopy(original.replace("one", "three"))
        assertNotNull(install(next))
        var cuts = 0
        val report = owner.bindOutput { cuts++ }
        unavailable = true
        owner.changed("generation")
        assertSame(shown, owner.redraw)
        assertEquals(0, cuts)

        unavailable = false
        owner.changed("generation")
        assertEquals(1, cuts)
        report(TERMINAL)
        assertSame(shown, owner.redraw)
        report(DRAINED)
        val latest = assertNotNull(owner.redraw)
        assertEquals("three", latest.history)
        assertEquals("three", latest.active.frame.rows.last().words)
        owner.changed("generation")
        assertSame(latest, owner.redraw)
    }

    @Test fun failedObservationCannotRetryADeferredRedrawOrSpendANewerMarker() {
        var unavailable = false
        var probes = 0
        var loseFinal = false
        val owner = debugOwner(observed = {
            if (unavailable) throw java.io.IOException("observation unavailable")
            current()
        }, selection = {
            probes++
            if (loseFinal) throw java.io.IOException("selection unavailable")
            current()
        })
        val first = prepareCopy(original.replace("one", "two"))
        assertNotNull(install(first))
        owner.changed("generation")
        val shown = assertNotNull(owner.redraw)
        resolve(first)

        val second = prepareCopy(original.replace("one", "three"))
        assertNotNull(install(second))
        val report = owner.bindOutput {}
        owner.changed("generation")
        report(TERMINAL)
        loseFinal = true
        report(DRAINED)
        val before = probes
        loseFinal = false
        unavailable = true
        owner.changed("generation")
        owner.changed("index.json")
        assertEquals(before, probes)
        assertSame(shown, owner.redraw)
        assertSame(second, watch.pending)
        unavailable = false
        owner.changed("generation") // Already accepted, no new redraw.
        assertEquals(before, probes)
        owner.setAttached(true)
        assertEquals(before + 1, probes)
        val latest = assertNotNull(owner.redraw)
        assertEquals("three", latest.history)
        assertEquals("three", latest.active.frame.rows.last().words)
        resolve(second)

        val third = prepareCopy(original.replace("one", "four"))
        assertNotNull(install(third))
        unavailable = true
        owner.changed("generation")
        assertSame(latest, owner.redraw)
        assertSame(third, watch.pending)
        unavailable = false
        owner.changed("generation")
        val last = assertNotNull(owner.redraw)
        assertEquals("four", last.history)
        owner.changed("generation")
        assertSame(last, owner.redraw)
    }

    @Test fun inlineDrainAndReattachmentCanReleaseAnAlreadyCheckedEditDuringAnEmptyObservation() {
        lateinit var owner: ReloadOwner<Snapshot, Int, Int, String>
        var duringRead: () -> Unit = {}
        owner = debugOwner(observed = {
            duringRead()
            current()
        })
        val first = prepareCopy(original.replace("one", "two"))
        assertNotNull(install(first))
        val report = owner.bindOutput {}
        owner.changed("generation")
        report(TERMINAL)
        duringRead = {
            report(DRAINED)
            assertNull(owner.redraw)
        }
        owner.changed("generation")
        val visible = assertNotNull(owner.redraw)
        assertEquals("two", visible.history)
        resolve(first)

        duringRead = {}
        assertNotNull(install(prepareCopy(original.replace("one", "three"))))
        owner.setAttached(false)
        owner.changed("generation")
        duringRead = {
            owner.setAttached(true)
            assertSame(visible, owner.redraw)
        }
        owner.changed("generation")
        assertEquals("three", assertNotNull(owner.redraw).history)
    }

    @Test fun interruptedStatusTraversalKeepsTerminalWhileANewerMarkerWaitsForRetry() {
        var unavailable = false
        val owner = debugOwner(observed = {
            if (unavailable) throw java.io.IOException("folder unavailable")
            current()
        })
        val first = prepareCopy(original.replace("one", "two"))
        assertNotNull(install(first))
        owner.changed("generation")
        val shown = assertNotNull(owner.redraw)
        resolve(first)

        var cuts = 0
        val report = owner.bindOutput({
            object : AbstractSet<ReloadOwner.Signal>() {
                override val size = 2
                override fun iterator() = sequence {
                    yield(TERMINAL)
                    throw java.io.IOException("drain still unknown")
                }.iterator()
            }
        }) { cuts++ }
        val deferred = prepareCopy(original.replace("one", "three"))
        assertNotNull(install(deferred))
        owner.changed("generation")
        owner.setAttached(false)
        resolve(deferred)
        assertNotNull(install(prepareCopy(original.replace("one", "four"))))
        unavailable = true
        owner.changed("generation")
        owner.setAttached(true)
        assertSame(shown, owner.redraw)
        unavailable = false
        owner.changed("generation")
        assertSame(shown, owner.redraw)
        assertEquals(1, cuts)
        report(DRAINED)
        val latest = assertNotNull(owner.redraw)
        assertEquals("four", latest.history)
        assertEquals("four", latest.active.frame.rows.last().words)
    }

    @Test fun reattachInsidePartialStatusRetiresWithdrawnEditBeforeTheDrainReturns() {
        val owner = debugOwner()
        val first = prepareCopy(original.replace("one", "two"))
        assertNotNull(install(first))
        owner.changed("generation")
        val shown = assertNotNull(owner.redraw)
        resolve(first)
        var probes = 0
        var cuts = 0
        val waiting = prepareCopy(original.replace("one", "three"))
        owner.bindOutput({
            if (++probes == 1) object : AbstractSet<ReloadOwner.Signal>() {
                override val size = 2
                override fun iterator() = sequence {
                    yield(TERMINAL)
                    owner.setAttached(false)
                    owner.setAttached(true)
                    resolve(waiting)
                    throw java.io.IOException("surface changed before drain")
                }.iterator()
            } else {
                assertSame(shown, owner.redraw)
                setOf(DRAINED)
            }
        }) { cuts++ }
        assertNotNull(install(waiting))
        owner.changed("generation")
        owner.setAttached(false)
        owner.setAttached(true)
        assertEquals(2, probes)
        assertEquals(1, cuts)
        assertSame(shown, owner.redraw)
        assertNotNull(install(prepareCopy(original.replace("one", "four"))))
        owner.changed("generation")
        assertEquals("four", assertNotNull(owner.redraw).history)
        assertEquals("four", assertNotNull(owner.redraw).active.frame.rows.last().words)
        assertEquals(1, cuts)
    }

    // A finished replay must fit every recorded decision before replacing the last good view.
    private fun withFinishedHistory(bytes: ByteArray, prior: List<Row>): Pack<Int, Int, List<Row>> {
        val pack = decode(bytes)
        return Pack(pack.edition, pack.start, pack.advance, history@{
            var frame = pack.start() ?: return@history prior
            for (entry in journal) {
                val step = pack.advance(frame.world, entry.input) ?: return@history prior
                if (step.site != entry.site || step.result != entry.result) return@history prior
                frame = step.frame
            }
            frame.rows.take(frame.shown)
        })
    }

    @Test fun divergentFinishedReplayKeepsThePriorRowsEvenWhenLaterWordingChanges() {
        val prior = assertNotNull(withFinishedHistory(original.encodeToByteArray(), emptyList()).history())
        val edit = original.replace("one", "two")
        val updated = assertNotNull(withFinishedHistory(edit.encodeToByteArray(), prior).history())
        assertEquals(listOf("A", "B", "two"), updated.map { it.words })
        val changed = edit.replace("q2=B", "q2=C").replace("two", "unreached")
        assertSame(updated, withFinishedHistory(changed.encodeToByteArray(), updated).history())
        assertEquals("one", prior.last().words)
        assertEquals(listOf("A", "B"), journal.map { it.result })
    }

    @Test fun threeSuccessiveSavesThroughTheFakeFolder() {
        val root = temp.root
        val script = temp.newFolder("editor").resolve("demo.ops").apply { writeText(original) }
        val source = EpisodeSource(episode, script, temp.newFile("bindings"))
        val manifest = temp.newFile("manifest")
        val cast = temp.newFile("cast")
        val cache = CompileCache(root.resolve("packs"), "synthetic-v1")
        val incoming = temp.newFolder("incoming")
        check(incoming.resolve("s1").mkdir())
        val phone = temp.newFolder("phone").resolve("files/titles/demo")
        val observer = DevPacks(::current, { phone.resolve(it).readBytes() }, { snapshot, name ->
            when (name) {
                "title.pack" -> snapshot.file(name).decodeToString() == "demo"
                "index.json" -> snapshot.file(name).decodeToString() == "[\"$episode\"]"
                episode -> snapshot.file(name).decodeToString().startsWith("q1=")
                else -> false
            }
        }, { generation, name -> error("Rejected $generation/$name") })

        val first = decode(script.readBytes())
        var active = Active(first.edition, journal, assertNotNull(first.advance(1, 2)).frame)
        var finished = active.frame.rows
        var observed = 0L
        val owner = ReloadOwner(active, { name ->
            val accepted = assertNotNull(observer.changed(name))
            assertSame(current(), accepted)
            observed = System.nanoTime()
            accepted
        }, ::current) { withFinishedHistory(it.file(episode), finished) }
        val report = File(System.getProperty("java.io.tmpdir"), "loop.csv")
        report.writeText("edit,watch_ns,compile_ns,push_ns,observe_ns,reload_ns,total_ns\n")
        FileSystems.getDefault().newWatchService().use { events ->
            script.parentFile.toPath().register(events, ENTRY_MODIFY)
            fun edit(label: String, before: String, after: String): String {
                val text = script.readText()
                check(before in text)
                script.writeText(text.replace(before, after))
                val saved = System.nanoTime()
                var compiling = 0L
                var compiledOnce = false
                watchSaves({ delay ->
                    if (compiledOnce) Event.CLOSED else {
                        val key = events.poll(delay ?: 5000L, MILLISECONDS)
                        if (key == null) {
                            check(delay != null) { "Missed save" }
                            Event.QUIET
                        } else {
                            val file = script.toPath().fileName
                            check(key.pollEvents().all { it.kind() == ENTRY_MODIFY && it.context() == file })
                            check(key.reset())
                            Event.SAVE
                        }
                    }
                }, {
                    compiling = System.nanoTime()
                    val packs = cache.build(manifest, cast, listOf(source), {
                        CompiledEpisode(it.script.bytes(), EpisodeSummary())
                    }, { check(it.keys == setOf(episode)) })
                    compiledOnce = true
                    built(packs)
                }, {}, System::nanoTime)
                val compiled = System.nanoTime()
                val attempt = assertNotNull(watch.prepare())
                val snapshot = assertNotNull(install(attempt))
                assertSame(snapshot, current())
                snapshot.names.forEach { incoming.resolve(it).writeBytes(snapshot.file(it)) }
                val push = ProcessBuilder("bash", System.getProperty("studio.fakePush"), "--fake", "demo",
                    snapshot.generation.toString(), "title.pack", episode)
                    .directory(root).redirectErrorStream(true).start()
                val log = push.inputStream.bufferedReader().use { it.readText() }
                assertEquals(0, push.waitFor(), log)
                val pushed = System.nanoTime()
                val previous = owner.redraw
                owner.changed("generation")
                val redraw = assertNotNull(owner.redraw)
                assertNotSame(previous, redraw)
                assertSame(snapshot, current())
                active = redraw.active
                val shown = System.nanoTime()
                val stages = listOf(saved, compiling, compiled, pushed, observed, shown).zipWithNext { a, b -> b - a }
                assertTrue(stages.all { it >= 0L })
                report.appendText("$label,${stages.joinToString(",")},${shown - saved}\n")
                if (label == "option") assertSame(finished, redraw.history)
                finished = redraw.history
                assertEquals(listOf("A", "B", "two") + if (label == "word") emptyList() else listOf("three"),
                    finished.map { it.words })
                // The fake observer only inspected a copy. No receiver or real dispatch exists.
                evict()
                assertNull(current())
                resolve(attempt)
                return redraw.notice
            }

            val oldHash = active.frame.hash
            assertEquals("Updated wording at line 3.", edit("word", "one", "two"))
            assertEquals("two", active.frame.rows[active.frame.shown - 1].words)
            assertEquals(oldHash, active.frame.hash)
            assertEquals(journal, active.journal)
            assertEquals("Replayed 2 inputs at line 3.", edit("insert", "row=two", "row=two\nextra=three"))
            assertEquals(3, active.frame.shown)
            assertEquals("three", active.frame.rows[active.frame.shown].words)
            assertEquals(journal, active.journal)
            assertEquals("Stopped before input 2 at line 2.", edit("option", "q2=B", "q2=C"))
            assertEquals(journal.take(1), active.journal)
            assertEquals(1, active.frame.world)
            assertEquals("q2", active.frame.rows[active.frame.shown - 1].anchor)
            assertEquals(4, report.readLines().size)
        }
    }
}
