package studio.ui.phone

import studio.engine.query.AppEvent.Answered
import studio.engine.query.AppEvent.Installed
import studio.engine.query.AppEvent.Requested
import studio.engine.query.AppNotice
import studio.engine.query.AppReveal
import studio.engine.query.appFacts
import studio.engine.query.revealedAppFacts
import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.AppDef
import studio.script.model.ir.Details
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.ui.phone.shell.AppInfoHost
import studio.ui.phone.shell.AppInfoPage
import studio.ui.phone.shell.AppInfoPage.Attempt
import studio.ui.phone.shell.AppInfoPage.Frame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class AppInfoPageTest {
    private val id = AppId("notebook")
    private val app = AppDef(id, "notes", "Notebook", AssetId("book"))
    private val other = AppId("other")
    private val start = StoryInstant(StoryDate(2024, 2, 29), StoryClock(1438))
    private val permissions = listOf("Keyboard", "Files", "Calendar")
    private val install = Installed(id, 1, start, "Owner")
    private val request = Requested(id, 2, start + 1, permissions)
    private val allow = Answered(id, 3, start + 4, 2, true)
    private val timeline = listOf(install, request, allow)
    private val labels =
        AppInfoPage.Labels(
            "App info", "Installed by", "Installed on", "Permissions", "None", "Storage", "Use as answer",
        ) {
            it.date.format() + " " + it.clock.format()
        }
    private val attempt = Attempt(10, 3)
    private val target = Details(Target.App(id))
    private val search = question(target)
    private val sent = mutableListOf<Pair<Attempt, Details>>()
    private var current: Frame? = null

    private fun question(item: Target, mode: Presentation = Presentation.TOOL) =
        InteractionDef(mode, "search", Resolution.RETRY, "Find", null, listOf(OptionDef("A", targets = listOf(item))))

    private fun facts(through: Long, question: InteractionDef? = search) =
        assertNotNull(appFacts(app, "12 MB", timeline, through, question))

    private fun show(frame: Frame): AppInfoPage {
        current = frame
        return AppInfoPage(frame, labels, { current }) { owner, item -> sent.add(owner to item) }
    }

    @Test
    fun onlyTheVisibleDecisionRevealsPermissionsEvenAcrossMidnightAndRewind() {
        assertNull(facts(0).install)
        for (through in listOf(1L, 2L, 3L, 2L)) {
            val page = show(Frame(facts(through), attempt))
            assertEquals("App info", page.menuLabel)
            assertEquals("Notebook", page.app.label)
            assertEquals(AssetId("book"), page.app.icon)
            val rows = page.rows.map { it.label to it.value }
            assertEquals(listOf("Installed by" to "Owner", "Installed on" to "29 Feb 2024"), rows.take(2))
            assertEquals("Storage" to "12 MB", rows.last())
            val expected =
                if (through == 3L) permissions.map { it to "1 Mar 2024 00:02" } else listOf("Permissions" to "None")
            assertEquals(expected, rows.drop(2).dropLast(1))
        }
        assertTrue(sent.isEmpty())
    }

    private val notice = SysEvent("app.notice", mapOf("app" to app.label, "text" to "Installed"))
    private val dialog = SysEvent("perm.request", mapOf("app" to app.label, "perms" to permissions.joinToString()))
    private val bindings = mapOf(
        4 to AppNotice.Install(id, notice, "Owner"),
        7 to AppNotice.Permission(id, dialog, 5, 1, permissions),
    )

    private fun pill(index: Long, pc: Int?, event: SysEvent, at: StoryInstant? = start) =
        AppReveal(index, Emit.ItemAdded(OpContext.InScene, Item.Pill(index.toInt(), at, event), pc))

    private val opening = listOf(pill(1, 4, notice), pill(2, 7, dialog), AppReveal(3, Emit.Opened(5)))
    private val choose = Input.Choose(5, 1)
    private val closed = Emit.Closed(5, CloseReason.CHOSEN)
    private val decision = AppReveal(4, closed, choose, start + 4)
    private fun project(events: List<AppReveal>, through: Long = 10) =
        revealedAppFacts(app, "12 MB", events, through, bindings, search)

    @Test
    fun visiblePillsAndTheAcceptedDialogChoiceDriveThePageAcrossRewind() {
        for (through in listOf(1L, 2L, 3L, 4L, 2L)) {
            val visible = assertNotNull(project(opening + decision, through))
            current = Frame(visible, attempt)
            val page = host().open()
            assertEquals("Owner", page.rows.first().value)
            assertEquals("Use as answer", page.answer?.label)
            val expected = if (through == 4L) permissions.map { it to "1 Mar 2024 00:02" }
                else listOf("Permissions" to "None")
            assertEquals(expected, page.rows.drop(2).dropLast(1).map { it.label to it.value })
        }
        assertTrue(sent.isEmpty())
    }

    @Test
    fun anUnmatchedOrRejectedChoiceCannotAuthorizeALaterDuplicateClose() {
        val late = AppReveal(6, closed, choose, start + 5)
        for (rejected in listOf(
            AppReveal(4, closed, Input.Choose(5, 0), start),
            AppReveal(4, closed, Input.Choose(6, 1), start),
            AppReveal(4, closed, null, start),
            AppReveal(4, closed, choose, null),
            AppReveal(4, Emit.Closed(5, CloseReason.TIMED_OUT), choose, start),
        )) {
            assertTrue(assertNotNull(project(opening + rejected + late)).grants.isEmpty())
        }
    }

    @Test
    fun theExactBoundRequestAndOneRevealedOpeningMustPrecedeTheDecision() {
        val opened = opening.last()
        for (prefix in listOf(
            listOf(opened),
            opening.dropLast(1),
            listOf(pill(1, null, dialog), opened),
            listOf(pill(1, 7, dialog), AppReveal(2, Emit.Opened(6)), opened),
            listOf(pill(1, 7, dialog), AppReveal(2, Emit.Opened(5)), opened),
            listOf(pill(1, 7, dialog), pill(2, 99, dialog), opened),
            listOf(pill(1, 7, dialog), pill(2, 4, notice), opened),
        )) {
            assertTrue(assertNotNull(project(prefix + decision)).grants.isEmpty())
        }
        assertNull(project(opening + opened + decision))
        assertNull(project(listOf(pill(1, 7, notice), opened, decision)))
        assertNull(project(opening + decision + pill(5, 4, notice, null)))
        assertTrue(assertNotNull(project(opening + decision + pill(5, 4, notice))).grants.isEmpty())
    }

    @Test
    fun unansweredOrDeniedOrUnrelatedRequestsNeverAuthorizeGrants() {
        val events =
            listOf(
                install,
                request,
                Answered(other, 3, start, 2, true),
                Answered(id, 4, start, 2, false),
                Answered(id, 5, start, 2, true),
                Requested(other, 6, start, permissions),
                Answered(id, 7, start, 6, true),
                Answered(id, 8, start, 9, true),
                Requested(id, 9, start, permissions),
            )
        assertTrue(assertNotNull(appFacts(app, null, events, 9, null)).grants.isEmpty())
        assertNull(appFacts(app, null, listOf(install, request, request, allow), 3, null))
        assertNull(appFacts(null, null, events, 9, search))
    }

    @Test
    fun grantsKeepTheirFirstDecisionTimeAndReinstallClearsBothGrantsAndOpenRequests() {
        val names = mutableListOf("Files", "Location", "Location")
        val events =
            timeline +
                listOf(
                    Requested(id, 4, start, names),
                    Answered(id, 5, start, 4, true),
                    Requested(id, 6, start, permissions),
                    Installed(id, 7, start + 5, "Guest"),
                    Answered(id, 8, start + 6, 6, true),
                )
        names.clear()
        val before = assertNotNull(appFacts(app, null, events, 6, null))
        assertEquals(permissions + "Location", before.grants.map { it.permission })
        assertEquals(listOf(start + 4, start + 4, start + 4, start), before.grants.map { it.at })
        val after = assertNotNull(appFacts(app, null, events, 8, null))
        assertEquals("Guest", after.install?.by)
        assertTrue(after.grants.isEmpty())
    }

    @Test
    fun everyRowAndThePageShareOneExplicitPanelAnswerIncludingForAMiss() {
        val frame = Frame(facts(3, question(Details(Target.App(other)))), attempt)
        val page = show(frame)
        val answer = assertNotNull(page.answer)
        assertEquals("Use as answer", answer.label)
        for (row in page.rows) assertSame(answer, row.answer)
        assertTrue(sent.isEmpty())
        assertTrue(assertNotNull(page.rows.first().answer).confirm())
        assertFalse(answer.confirm())
        assertEquals(listOf(attempt to target), sent)
    }

    @Test
    fun missingOrIncompatibleQuestionsNeverOfferConfirmation() {
        for (question in listOf(null, question(Target.App(id)), question(target, Presentation.ACTION))) {
            val page = show(Frame(facts(3, question), attempt))
            assertNull(page.answer)
            assertTrue(page.rows.all { it.answer == null })
        }
        assertNull(show(Frame(facts(3), null)).answer)
    }

    @Test
    fun stalePressCannotAnswerAfterClosingRewindingOrRetryingTheSameQuestion() {
        val frame = Frame(facts(3), attempt)
        for (replacement in listOf(null, Frame(facts(2), attempt), Frame(facts(3), Attempt(10, 3)))) {
            val action = assertNotNull(show(frame).answer)
            current = replacement
            assertFalse(action.confirm())
            current = frame
            assertFalse(action.confirm())
        }
        assertTrue(sent.isEmpty())
    }

    @Test
    fun failedDispatchCannotReenterThroughAnotherRow() {
        val frame = Frame(facts(2), attempt)
        lateinit var page: AppInfoPage
        page = AppInfoPage(frame, labels, { frame }) { owner, item ->
            sent.add(owner to item)
            assertFalse(assertNotNull(page.rows.last().answer).confirm())
            false
        }
        assertFalse(assertNotNull(page.answer).confirm())
        assertEquals(listOf(attempt to target), sent)
    }

    @Test
    fun remountDuringDispatchAndAfterSuccessCannotSendTwice() {
        val frame = Frame(facts(3), attempt)
        current = frame
        val page = AppInfoPage(frame, labels, { current }) { owner, item ->
            assertFalse(assertNotNull(show(frame).answer).confirm())
            sent.add(owner to item)
        }
        assertTrue(assertNotNull(page.answer).confirm())
        assertFalse(assertNotNull(show(frame).answer).confirm())
        assertEquals(listOf(attempt to target), sent)
        assertTrue(assertNotNull(show(Frame(frame.facts, Attempt(10, 3))).answer).confirm())
    }

    @Test
    fun failedSendReleasesTheAttemptForANewPress() {
        val frame = Frame(facts(3), attempt)
        current = frame
        val page = AppInfoPage(frame, labels, { current }) { _, _ -> false }
        assertFalse(assertNotNull(page.answer).confirm())
        assertTrue(assertNotNull(show(frame).answer).confirm())
    }

    private val journal = AppInfoHost.Journal()
    private val frame = Frame(facts(3), attempt)
    private fun AppInfoHost.Journal.start(edit: Any): (Boolean) -> Boolean {
        lateinit var complete: (Boolean) -> Boolean
        assertTrue(begin(edit) { complete = it })
        return complete
    }

    private fun host(read: () -> Frame? = { current }) =
        AppInfoHost(labels, journal, read) { owner, input ->
            assertEquals(Input.Submit(owner.question, target), input)
            sent.add(owner to target)
        }

    private fun AppInfoHost.open(): AppInfoPage {
        val menu = longPress(assertNotNull(current))
        assertEquals("App info", menu.label)
        val placement = assertNotNull(menu.open())
        assertNull(menu.open())
        return assertNotNull(placement.mount())
    }

    @Test
    fun confirmedRowJournalsTheDisplayedAppEvenWhenItIsAMiss() {
        val builtin = AppDef.defaults.first()
        assertNull(builtin.icon)
        val visible = assertNotNull(appFacts(builtin, null, emptyList(), 0, search))
        current = Frame(visible, attempt)
        val initial = Journal()
        var recorded = initial
        val slot = AppInfoHost(labels, journal, { current }) { owner, input ->
            assertSame(attempt, owner)
            recorded = recorded.append(input)
            true
        }
        val page = slot.open()
        assertEquals(builtin.kind, page.app.kind)
        assertSame(initial, recorded)
        assertTrue(assertNotNull(page.rows.single().answer).confirm())
        assertFalse(assertNotNull(page.answer).confirm())
        assertTrue(initial.inputs.isEmpty())
        assertEquals(Input.Submit(attempt.question, Details(Target.App(builtin.id))), recorded.inputs.single())
    }

    @Test
    fun onlyTheLastVisibleIconCanOpenEvenIfReplacedInsideLookup() {
        current = frame
        lateinit var slot: AppInfoHost
        var inside = false
        slot = host {
            if (!inside) {
                inside = true
                slot.longPress(frame).dismiss()
            }
            current
        }
        assertNull(slot.longPress(frame).open())
        val stale = slot.longPress(frame)
        current = frame.copy()
        assertNull(stale.open())
        val old = assertNotNull(slot.open().answer)
        val page = slot.open()
        assertFalse(old.confirm())
        for (row in page.rows) assertSame(page.answer, row.answer)
        assertTrue(assertNotNull(page.rows.last().answer).confirm())
        assertEquals(listOf(attempt to target), sent)
    }

    @Test
    fun delayedPlacementCannotRevealOldGrantsAfterRewindOrDeparture() {
        val slot = host()
        for (held in listOf(false, true)) {
            if (held) journal.lost()
            for (replacement in listOf(null, Frame(facts(2), attempt), frame.copy())) {
                current = frame
                val placement = assertNotNull(slot.longPress(frame).open())
                current = replacement
                assertNull(placement.mount())
            }
        }
    }

    @Test
    fun grantFormatterCannotReturnAnObsoletePage() {
        for (replaceAfter in listOf(1, permissions.size)) {
            var formatted = 0
            current = frame
            val changing = with(labels) {
                AppInfoPage.Labels(appInfo, installedBy, installedOn, permissions, none, storage, useAsAnswer) {
                    if (++formatted == replaceAfter) current = Frame(facts(2), attempt)
                    grantTime(it)
                }
            }
            val slot = AppInfoHost(changing, journal, { current }) { _, _ -> error("unexpected answer") }
            assertNull(assertNotNull(slot.longPress(frame).open()).mount())
            assertEquals(replaceAfter, formatted)
        }
    }

    @Test
    fun receiptRequiresAcknowledgementAndReopeningEvenAcrossOwnerReplacement() {
        for (applied in listOf(false, true)) {
            val owner = Attempt(10, 3)
            current = frame.copy(attempt = owner)
            val old = assertNotNull(host().open().answer)
            val edit = Any()
            val complete = journal.start(edit)
            assertFalse(journal.begin(Any()) { error("unexpected dispatch") })
            assertFalse(journal.acknowledge(edit))
            assertFalse(journal.acknowledge(Any()))
            assertTrue(complete(applied))
            assertTrue(complete(applied))
            val replacement = host()
            assertNull(replacement.open().answer)
            assertTrue(journal.acknowledge(edit))
            assertFalse(old.confirm())
            val fresh = assertNotNull(replacement.open().answer)
            assertTrue(journal.acknowledge(edit))
            assertTrue(fresh.confirm())
            assertEquals(owner to target, sent.last())
        }
        assertEquals(2, sent.size)
    }

    @Test
    fun earlyParentAckCannotReleaseTheWriterOrReplayAnOldAnswer() {
        current = frame
        var reads = 0
        val first = host { reads++; current }
        val action = assertNotNull(first.open().answer)
        val menu = host { reads++; current }.longPress(frame)
        val before = reads
        val edit = Any()
        lateinit var finish: (Boolean) -> Boolean
        assertTrue(journal.begin(edit) {
            finish = it
            assertFalse(journal.acknowledge(edit))
            assertFalse(journal.begin(Any()) { error("overlap") })
        })
        assertNull(menu.open())
        assertFalse(action.confirm())
        assertEquals(before, reads)
        current = frame.copy(attempt = Attempt(11, 3))
        val replacement = host()
        assertNull(replacement.open().answer)
        assertTrue(finish(false))
        assertFalse(journal.acknowledge(Any()))
        assertNull(replacement.open().answer)
        assertTrue(sent.isEmpty())
        assertTrue(journal.acknowledge(edit))
        val next = Any()
        val second = journal.start(next)
        assertFalse(finish(true))
        assertFalse(journal.acknowledge(edit))
        assertFalse(journal.acknowledge(next))
        assertNull(replacement.open().answer)
        assertTrue(second(true))
        assertTrue(journal.acknowledge(next))
        assertTrue(sent.isEmpty())
        assertTrue(assertNotNull(replacement.open().answer).confirm())
        assertEquals(1, sent.size)
    }

    @Test
    fun throwingChildCannotUseALateCallbackToUnlockAnotherOwner() {
        current = frame
        val edit = Any()
        lateinit var complete: (Boolean) -> Boolean
        assertFailsWith<IllegalStateException> {
            journal.begin(edit) {
                complete = it
                error("outcome unknown")
            }
        }
        assertFalse(complete(true))
        assertFalse(journal.acknowledge(edit))
        assertNull(host().open().answer)
    }

    @Test
    fun conflictingTerminalReceiptsHoldBothBeforeAndAfterAcknowledgement() {
        for (acknowledged in listOf(false, true)) {
            val shared = AppInfoHost.Journal()
            val slot = AppInfoHost(labels, shared, { frame }) { _, _ -> error("unexpected answer") }
            val edit = Any()
            val complete = shared.start(edit)
            assertTrue(complete(true))
            if (acknowledged) assertTrue(shared.acknowledge(edit))
            assertFalse(complete(false))
            assertFalse(shared.acknowledge(edit))
            assertFalse(shared.begin(Any()) { error("unexpected dispatch") })
            assertNull(assertNotNull(slot.longPress(frame).open()?.mount()).answer)
        }
    }

    @Test
    fun losingTheJournalDuringLookupBlocksTheStaleActionAndLeavesThePageReadable() {
        current = frame
        var lose = false
        val slot = host {
            if (lose) journal.lost()
            frame
        }
        val old = assertNotNull(slot.open().answer)
        lose = true
        assertFalse(old.confirm())
        val page = host().open()
        assertNull(page.answer)
        assertTrue(page.rows.all { it.answer == null })
        assertEquals(permissions, page.rows.drop(2).dropLast(1).map { it.label })
        assertTrue(sent.isEmpty())
    }

    @Test
    fun aLateReceiptCannotRepairTheLostJournal() {
        current = frame
        val edit = Any()
        val complete = journal.start(edit)
        assertTrue(complete(true))
        journal.lost()
        assertFalse(complete(true))
        assertFalse(journal.acknowledge(edit))
        assertFalse(journal.begin(Any()) { error("unexpected dispatch") })
        assertNull(host().open().answer)
    }

    @Test
    fun throwAfterWriteDoesNotEnableAnotherAnswerOnRemount() {
        current = frame
        val fault = IllegalStateException("unknown outcome")
        val slot = AppInfoHost(labels, journal, { current }) { owner, input ->
            assertFalse(journal.begin(Any()) { error("unexpected dispatch") })
            assertEquals(Input.Submit(owner.question, target), input)
            sent.add(owner to target)
            throw fault
        }
        val action = assertNotNull(slot.open().answer)
        assertSame(fault, assertFailsWith<IllegalStateException> { action.confirm() })
        assertFalse(assertNotNull(show(frame).answer).confirm())
        current = frame.copy(attempt = Attempt(10, 3))
        assertNull(host().open().answer)
        assertEquals(listOf(attempt to target), sent)
    }
}
