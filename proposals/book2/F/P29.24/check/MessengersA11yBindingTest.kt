package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.chat.MessengersA11y.Deadline
import studio.apps.chat.MessengersA11y.Decision
import studio.apps.chat.MessengersA11y.Speech
import studio.apps.chat.live.DeadlineSlot
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.engine.director.DeadlineStore
import studio.engine.director.DeadlineTimer
import studio.engine.query.OptionView
import studio.engine.vm.Input
import studio.kernel.StoryInstant
import studio.ui.phone.shell.QuestionBar

/** The director and chat drafts meet only in this synthetic serial host. */
internal class MessengersA11yBindingTest {
    private val at = StoryInstant(495)
    private val fresh = DeadlineSave(1, 0, DeadlineState(0, 25_000, 25_000, at))

    class Host(
        initial: DeadlineSave,
        restored: Boolean = false,
        options: List<OptionView> = listOf("First", "Second", "Third").mapIndexed { i, label ->
            OptionView(i, label, tried = false)
        },
        val slot: DeadlineSlot = DeadlineSlot(),
        private val store: DeadlineStore? = null,
    ) : DeadlineStore {
        override var current = initial
            get() = store?.current ?: field
        val inputs = mutableListOf<Pair<StoryInstant?, Input>>()
        val heard = mutableListOf<String>()
        val ticks = mutableListOf<String>()
        var exits = 0
        var now = 0L
        var refuse: (Input?) -> Boolean = { false }
        var canSpend: () -> Boolean = { true }
        var onSpeech: (String) -> Unit = {}
        val owner = checkNotNull(DeadlineTimer.restore(initial, this))
        val view = checkNotNull(owner.snapshot).let { state ->
            Deadline(
                slot, current.occurrence, state.interaction, state.totalMs, state.remainingMs, state.closesAt,
                "Let the time pass",
                { Speech(if (it == null) "Timed question" else "Closes at $it", "Half", "Fifth") },
                restored, { heard.add(it); onSpeech(it) }, ::dispatch,
            )
        }
        val initialHeader = header(options)
        val actions get() = checkNotNull(view.actions)

        fun queue(
            site: Site,
            locked: Boolean = false,
            rows: List<OptionView> = emptyList(),
            prompt: String? = "?",
        ): Deadline.Publication {
            val visible = when (site) {
                Site.HEADER -> !locked
                Site.QUESTION_BAR -> QuestionBar.visible(prompt, "clock", locked) != null
            }
            return view.Publication(current.occurrence, current.wait?.interaction?.takeIf { visible }, site, rows)
        }

        fun present(site: Site) = checkNotNull(queue(site).present())

        fun header(rows: List<OptionView>) = checkNotNull(queue(Site.HEADER, rows = rows).present())

        override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
            if (store != null) return store.commit(expected, next, at, input)
            if (expected != current || refuse(input)) return false
            current = next
            if (input != null) inputs.add(at to input)
            return true
        }

        private fun dispatch(run: Any, decision: Decision): Boolean {
            if (!canSpend()) return false
            val accepted = when (decision) {
                is Decision.Choose -> owner.choose(now, run, decision.index)
                Decision.Timeout -> owner.letTimePass(now, run)
            }
            if (owner.run == null) sync()
            return accepted
        }

        private fun sync() {
            val state = owner.snapshot
            if (state == null) view.retire { exits++ } else view.anchor(now, state.remainingMs, owner.run)
        }

        fun lifecycle(ms: Long, vararg blockers: DeadlinePause) {
            now = ms
            owner.lifecycle(now, blockers.toSet())
            sync()
        }

        fun tick(ms: Long, run: Any? = owner.run) {
            now = ms
            owner.tick(ms, run)
            if (owner.run == null) return sync()
            val state = owner.snapshot ?: return
            if (state == current.wait) view.checkpoint(run, state.remainingMs)?.let(ticks::add)
        }
    }

    @Test fun projectedChoicesKeepPhysicalIndicesAfterPauseAndResume() {
        for (index in listOf(2, 0)) {
            val rows = listOf(OptionView(2, "Same", false), OptionView(0, "Same", false))
            val host = Host(fresh, options = rows)
            host.lifecycle(0)
            val old = host.actions
            host.lifecycle(1, DeadlinePause.SETTINGS)
            host.lifecycle(10)
            val position = rows.indexOfFirst { it.index == index }
            assertFalse(old.options[position].invoke())
            assertTrue(host.actions.options[position].invoke())
            assertEquals(null to Input.Choose(0, index), host.inputs.single())
            assertEquals(1, host.exits)
        }
    }

    @Test fun triedOptionsStayInPlaceWithoutDispatchingOrBlockingPass() {
        val rows = listOf(OptionView(0, "Unavailable", true), OptionView(1, "Available", false))
        val host = Host(fresh, options = rows)
        host.lifecycle(0)
        host.lifecycle(1, DeadlinePause.CALL)
        host.lifecycle(2)
        val actions = host.actions
        assertEquals(rows.map { it.label }, actions.options.map { it.label })
        assertEquals(listOf(false, true), actions.options.map { it.enabled })
        assertFalse(actions.options.first().invoke())
        assertTrue(host.inputs.isEmpty())
        assertTrue(actions.letTimePass.invoke())
        assertEquals(at to Input.Timeout(0), host.inputs.single())
    }

    @Test fun everyOptionPassAndBoundaryUseTheSameOwnerExactlyOnce() {
        for (choice in listOf(0, 1, 2, null)) {
            val host = Host(fresh)
            host.lifecycle(0)
            val run = host.owner.run
            val actions = host.actions
            assertEquals(listOf("First", "Second", "Third"), actions.options.map { it.label })
            if (choice == null) {
                assertTrue(actions.letTimePass.invoke())
                assertEquals(at to Input.Timeout(0), host.inputs.single())
            } else {
                host.now = 24_999
                assertTrue(actions.options[choice].invoke())
                assertEquals(null to Input.Choose(0, choice), host.inputs.single())
            }
            host.tick(25_000, run)
            assertFalse(actions.letTimePass.invoke())
            assertFalse(actions.options.first().invoke())
            assertTrue(host.ticks.isEmpty())
            assertNull(host.view.actions)
            assertNull(host.view.strip.titleLabel)
            assertEquals(1, host.exits)
            assertEquals(1, host.inputs.size)
        }
        val boundary = Host(fresh)
        boundary.lifecycle(0)
        boundary.now = 25_000
        assertFalse(boundary.actions.options.first().invoke())
        assertEquals(at to Input.Timeout(0), boundary.inputs.single())
    }

    @Test fun twoSurfacesAndAPauseShareOneCursorAndOnlyThreeAnnouncements() {
        val host = Host(fresh)
        host.lifecycle(0)
        val old = host.actions
        val run = host.owner.run
        for (ms in 0L..12_500 step 10) host.tick(ms)
        assertEquals(listOf("Closes at 08:15", "Half"), host.heard)
        host.lifecycle(12_500, DeadlinePause.APP, DeadlinePause.CALL)
        host.lifecycle(50_000, DeadlinePause.CALL)
        assertNull(host.view.actions)
        assertFalse(old.letTimePass.invoke())
        host.lifecycle(60_000)
        assertFalse(old.options.first().invoke())
        assertNull(host.view.checkpoint(run, 1))
        for (ms in 60_000L..72_500 step 10) {
            host.view.strip.draw(ms % 20 == 0L, true, { ms }) { _, _, _ -> }
            host.tick(ms)
        }
        assertEquals(listOf("Closes at 08:15", "Half", "Fifth"), host.heard)
        assertEquals(listOf("tick", "tick"), host.ticks)
        assertEquals(at to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun firstFreshFrameAnnouncesTheClosingTimeEvenAfterTheClockHasAdvanced() {
        for (elapsed in listOf(1L, 12_500L, 20_000L, 24_999L)) {
            val wait = checkNotNull(fresh.wait).copy(remainingMs = 25_000 - elapsed)
            val host = Host(fresh.copy(wait = wait))
            host.lifecycle(elapsed, DeadlinePause.APP)
            assertTrue(host.heard.isEmpty())
            host.lifecycle(elapsed)
            host.lifecycle(elapsed)
            assertEquals(listOf("Closes at 08:15"), host.heard)
            for (ms in listOf(12_500L, 20_000L, 25_000L)) if (ms > elapsed) host.tick(ms)
            val expected = buildList {
                add("Closes at 08:15")
                if (elapsed < 12_500) add("Half")
                if (elapsed < 20_000) add("Fifth")
            }
            assertEquals(expected, host.heard)
            assertEquals(at to Input.Timeout(0), host.inputs.single())
        }
    }

    @Test fun restorationSkipsElapsedSpeechAndTicksEvenAtTheInitialFrame() {
        for (elapsed in listOf(0L, 12_500L, 20_000L)) {
            val first = Host(fresh)
            first.lifecycle(0)
            first.tick(elapsed)
            val old = first.actions
            first.view.retire()
            val restored = Host(first.current, restored = true)
            restored.lifecycle(0)
            restored.tick(0)
            assertTrue(restored.heard.isEmpty())
            assertTrue(restored.ticks.isEmpty())
            assertFalse(old.letTimePass.invoke())
            restored.tick(20_000 - elapsed)
            assertEquals(listOf("Closes at 08:15", "Half", "Fifth"), first.heard + restored.heard)
            assertEquals(listOf("tick"), first.ticks + restored.ticks)
            assertTrue(restored.actions.letTimePass.invoke())
            assertEquals(0, first.exits)
            assertEquals(1, restored.exits)
        }
    }

    @Test fun refusalLeavesChoiceRetryableButAZeroWaitCannotBeAnswered() {
        val host = Host(fresh)
        host.lifecycle(0)
        val original = host.actions
        host.refuse = {
            assertFalse(original.letTimePass.invoke())
            it is Input.Choose
        }
        assertFalse(original.options.first().invoke())
        host.refuse = { false }
        assertTrue(original.options.first().invoke())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())

        val pass = Host(fresh)
        pass.lifecycle(0)
        val actions = pass.actions
        pass.refuse = { it is Input.Timeout }
        assertFalse(actions.letTimePass.invoke())
        assertEquals(0L, pass.current.wait?.remainingMs)
        assertFalse(actions.options.first().invoke())
        assertNull(pass.view.actions)
        assertEquals(0, pass.exits)
        pass.refuse = { false }
        pass.lifecycle(1)
        assertEquals(at to Input.Timeout(0), pass.inputs.single())
        assertEquals(1, pass.exits)
    }

    @Test fun failedSaveAndPassingDuringSpeechCannotDeliverStaleEffects() {
        val state = checkNotNull(fresh.wait).copy(closesAt = null)
        val host = Host(fresh.copy(wait = state))
        host.lifecycle(0)
        host.refuse = { true }
        host.tick(20_000)
        assertEquals(listOf("Timed question"), host.heard)
        assertTrue(host.ticks.isEmpty())
        host.refuse = { false }
        host.onSpeech = { assertTrue(assertNotNull(host.view.actions).letTimePass.invoke()) }
        host.tick(20_001)
        assertEquals(listOf("Timed question", "Half"), host.heard)
        assertEquals(null to Input.Timeout(0), host.inputs.single())
        assertTrue(host.ticks.isEmpty())
        assertEquals(1, host.exits)
    }

    @Test fun passiveBarRejectsRetainedActionsWithoutPausingSpeechOrTime() {
        val host = Host(fresh)
        host.lifecycle(0)
        val original = host.actions
        val run = host.owner.run
        host.present(Site.QUESTION_BAR)
        assertFalse(original.letTimePass.invoke())
        assertNull(host.view.actions)
        host.tick(12_500)
        host.lifecycle(12_500, DeadlinePause.CALL)
        host.lifecycle(15_000)
        assertNull(host.view.actions)
        host.tick(22_500)
        assertEquals(listOf("Closes at 08:15", "Half", "Fifth"), host.heard)
        assertEquals(listOf("tick"), host.ticks)
        assertTrue(host.inputs.isEmpty())
        assertEquals(0, host.exits)
        val returned = host.header(listOf(OptionView(0, "First", false)))
        assertFalse(original.options.first().invoke())
        assertNull(host.view.checkpoint(run, 1))
        assertTrue(host.actions.options.single().invoke())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
        host.view.publishOptions(returned, listOf(OptionView(0, "First", false)))
        assertNull(host.view.actions)
    }

    @Test fun replacingRowsDuringTheSameRunInvalidatesOldChoicesAndPass() {
        val host = Host(fresh)
        host.lifecycle(0)
        val original = host.actions
        val run = host.owner.run
        val rows = mutableListOf(OptionView(2, "Same", true), OptionView(0, "Same", false))
        host.header(rows)
        rows.clear()
        assertFalse(original.options.last().invoke())
        assertFalse(original.letTimePass.invoke())
        assertTrue(run === host.owner.run)
        val next = host.actions
        assertEquals(listOf(false, true), next.options.map { it.enabled })
        assertFalse(next.options.first().invoke())
        host.present(Site.QUESTION_BAR)
        host.header(listOf(OptionView(0, "Same", false)))
        assertFalse(next.options.last().invoke())
        assertTrue(host.actions.letTimePass.invoke())
        assertEquals(at to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun leavingDuringDelayedSpeechKeepsBothRemindersAndOneExpiry() {
        val host = Host(fresh)
        host.lifecycle(0)
        val original = host.actions
        host.onSpeech = { if (it == "Half") host.present(Site.QUESTION_BAR) }
        host.tick(20_000)
        assertNull(host.view.actions)
        assertFalse(original.options.first().invoke())
        assertEquals(listOf("Closes at 08:15", "Half", "Fifth"), host.heard)
        assertEquals(listOf("tick"), host.ticks)
        host.tick(25_000)
        assertEquals(at to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun lockRevokesPendingTransfersAndConsumesHiddenRemindersAndTicks() {
        val host = Host(fresh)
        host.lifecycle(0)
        val original = host.actions
        val late = host.queue(Site.QUESTION_BAR)
        host.tick(12_500)
        val lock = host.queue(Site.HEADER, locked = true)
        assertNull(late.present())
        assertNull(lock.present())
        assertFalse(original.letTimePass.invoke())
        assertNull(host.view.actions)
        host.tick(20_000)
        host.header(emptyList())
        host.tick(20_000)
        assertEquals(listOf("Closes at 08:15"), host.heard)
        assertTrue(host.ticks.isEmpty())
        host.tick(22_500)
        assertEquals(listOf("tick"), host.ticks)
        assertTrue(host.actions.letTimePass.invoke())
        assertEquals(at to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun aFreshOpeningWaitsForTheFirstVisibleSurfaceButRestoreStaysSilent() {
        for (site in Site.entries) {
            for (restored in listOf(false, true)) {
                val host = Host(fresh, restored)
                assertNull(host.queue(site, locked = true).present())
                host.lifecycle(0)
                host.tick(12_500)
                assertTrue(host.heard.isEmpty())
                host.present(site)
                host.view.announceProgress()
                host.tick(20_000)
                val expected = if (restored) listOf("Fifth") else listOf("Closes at 08:15", "Fifth")
                assertEquals(expected, host.heard)
                assertEquals(listOf("tick"), host.ticks)
                host.tick(25_000)
                assertEquals(at to Input.Timeout(0), host.inputs.single())
                assertEquals(1, host.exits)
            }
        }
    }

    @Test fun lockingDuringDelayedSpeechWithdrawsTheSecondReminderAndTick() {
        val host = Host(fresh)
        host.lifecycle(0)
        val old = host.actions
        host.onSpeech = { if (it == "Half") assertNull(host.queue(Site.QUESTION_BAR, locked = true).present()) }
        host.tick(20_000)
        assertFalse(old.options.first().invoke())
        host.present(Site.QUESTION_BAR)
        host.tick(20_000)
        assertEquals(listOf("Closes at 08:15", "Half"), host.heard)
        assertTrue(host.ticks.isEmpty())
        host.tick(22_500)
        assertEquals(listOf("tick"), host.ticks)
        host.tick(25_000)
        assertEquals(at to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun returningFromTheBarDuringDelayedSpeechTransfersOnlyTheRemainingReminder() {
        val host = Host(fresh)
        host.lifecycle(0)
        val old = host.actions
        host.present(Site.QUESTION_BAR)
        host.onSpeech = { if (it == "Half") host.header(listOf(OptionView(0, "Current", false))) }
        host.tick(20_000)
        assertEquals(listOf("Closes at 08:15", "Half", "Fifth"), host.heard)
        assertEquals(listOf("tick"), host.ticks)
        assertFalse(old.letTimePass.invoke())
        assertTrue(host.actions.options.single().invoke())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun navigationRevokesGesturesBeforeMountAndRejectsLateRows() {
        val host = Host(fresh)
        host.lifecycle(0)
        val original = host.actions
        val pending = assertNotNull(host.slot.route(host.view.strip))
        assertNull(host.view.actions)
        assertFalse(original.letTimePass.invoke())
        assertFalse(original.options.first().invoke())
        val bar = host.present(Site.QUESTION_BAR)
        host.view.publishOptions(bar, emptyList())
        assertNull(host.view.actions)
        assertNull(pending.present(1, 0, Site.HEADER))
        val latest = host.header(listOf(OptionView(2, "Current", false)))
        val current = host.actions
        host.view.publishOptions(host.initialHeader, emptyList())
        host.view.publishOptions(latest, emptyList())
        assertTrue(host.actions === current)
        assertEquals("Current", current.options.single().label)
        latest.dispose()
        assertNull(host.view.actions)
        assertFalse(current.letTimePass.invoke())
        assertFalse(current.options.single().invoke())
        assertTrue(host.inputs.isEmpty())
        host.header(emptyList())
        assertTrue(host.actions.letTimePass.invoke())
        assertEquals(at to Input.Timeout(0), host.inputs.single())
    }

    @Test fun interruptionResumesOnlyTheLatestHeaderAndItsTriedState() {
        val host = Host(fresh)
        host.lifecycle(0)
        val prior = host.actions
        host.lifecycle(12_500, DeadlinePause.CALL, DeadlinePause.APP)
        host.present(Site.QUESTION_BAR)
        host.lifecycle(50_000, DeadlinePause.APP)
        host.header(listOf(OptionView(2, "Same", true), OptionView(0, "Same", false)))
        assertNull(host.view.actions)
        host.view.publishOptions(host.initialHeader, emptyList())
        host.lifecycle(60_000)
        assertFalse(prior.letTimePass.invoke())
        assertFalse(host.actions.options.first().invoke())
        assertEquals(listOf("Closes at 08:15", "Half"), host.heard)
        assertTrue(host.actions.options.last().invoke())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun firstVisiblePublicationFreezesRowsBeforeAnOpeningCanAnswer() {
        val host = Host(fresh)
        val rows = mutableListOf(OptionView(2, "Same", true), OptionView(0, "Same", false))
        val pending = host.queue(Site.HEADER, rows = rows)
        rows.clear()
        host.lifecycle(0)
        assertTrue(host.heard.isEmpty())
        host.onSpeech = {
            val offered = host.actions
            assertEquals(listOf(false, true), offered.options.map { it.enabled })
            assertFalse(offered.options.first().invoke())
            assertTrue(offered.options.last().invoke())
        }
        pending.present()
        assertNull(pending.present())
        assertNull(host.view.actions)
        assertEquals(listOf("Closes at 08:15"), host.heard)
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun aSynchronousRemountDuringSpeechReturnsOnlyTheWinningSurface() {
        for (site in Site.entries) {
            val host = Host(fresh)
            val pending = host.queue(site)
            host.lifecycle(0)
            lateinit var winner: DeadlineSlot.Surface
            host.onSpeech = { winner = host.present(site) }
            assertNull(pending.present())
            pending.dispose()
            assertTrue(winner.isMounted(host.view.strip))
            assertEquals(site == Site.HEADER, winner.isCurrent(host.view.strip))
            assertEquals(listOf("Closes at 08:15"), host.heard)
            assertTrue(host.inputs.isEmpty())
        }
    }

    @Test fun aCancelledOrUnrevealedBarCannotSpeakOnResume() {
        val host = Host(fresh)
        host.lifecycle(0, DeadlinePause.APP)
        val cancelled = host.queue(Site.QUESTION_BAR)
        cancelled.dispose()
        host.lifecycle(1)
        assertNull(cancelled.present())
        for (prompt in listOf(null, "", " \n  ")) {
            assertNull(host.queue(Site.QUESTION_BAR, prompt = prompt).present())
        }
        host.tick(12_500)
        assertTrue(host.heard.isEmpty())
        val shown = host.queue(Site.QUESTION_BAR, rows = listOf(OptionView(0, "First", false)))
        assertNotNull(shown.present())
        cancelled.dispose()
        assertNull(host.view.actions)
        host.tick(12_501)
        assertEquals(listOf("Closes at 08:15", "Half"), host.heard)
        shown.dispose()
        host.tick(20_001)
        assertTrue(host.ticks.isEmpty())
        assertEquals(listOf("Closes at 08:15", "Half"), host.heard)
        host.tick(25_001)
        assertEquals(at to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun aPauseDuringSpeechDefersTheLastReminderAcrossAQueuedReturn() {
        val host = Host(fresh)
        host.lifecycle(0)
        val old = host.actions
        val run = host.owner.run
        host.onSpeech = {
            if (it == "Half") {
                host.lifecycle(host.now, DeadlinePause.CALL, DeadlinePause.APP)
                val late = host.queue(Site.QUESTION_BAR)
                val latest = host.queue(Site.HEADER, rows = listOf(OptionView(2, "Latest", false)))
                assertNotNull(latest.present())
                assertNull(late.present())
                late.dispose()
                assertNull(host.view.actions)
            }
        }
        host.tick(20_000)
        host.lifecycle(50_000, DeadlinePause.APP)
        assertEquals(listOf("Closes at 08:15", "Half"), host.heard)
        assertEquals(5_000L, host.current.wait?.remainingMs)
        assertTrue(host.ticks.isEmpty())
        host.lifecycle(60_000)
        host.tick(60_001, run)
        assertFalse(old.letTimePass.invoke())
        assertEquals(listOf("Closes at 08:15", "Half", "Fifth"), host.heard)
        assertEquals("Latest", host.actions.options.single().label)
        assertTrue(host.actions.options.single().invoke())
        assertEquals(null to Input.Choose(0, 2), host.inputs.single())
        assertTrue(host.ticks.isEmpty())
        assertEquals(1, host.exits)
    }

    @Test fun pendingZeroSurvivesPausedTransfersAndRefusalWithoutAnotherReturnCue() {
        val host = Host(fresh)
        host.lifecycle(0)
        val original = host.actions
        host.lifecycle(25_000, DeadlinePause.CALL)
        host.present(Site.QUESTION_BAR)
        val pending = host.queue(Site.HEADER, rows = listOf(OptionView(0, "First", false)))
        host.lifecycle(50_000, DeadlinePause.CALL)
        assertNotNull(pending.present())
        assertFalse(original.options.first().invoke())
        assertNull(host.view.actions)
        assertEquals(0L, host.current.wait?.remainingMs)
        host.refuse = { it is Input.Timeout }
        host.lifecycle(60_000)
        assertNull(host.view.actions)
        assertTrue(host.inputs.isEmpty())
        assertEquals(0, host.exits)
        host.refuse = { false }
        val late = host.queue(Site.QUESTION_BAR)
        host.lifecycle(70_000)
        assertNull(late.present())
        host.lifecycle(70_001)
        assertEquals(at to Input.Timeout(0), host.inputs.single())
        assertEquals(listOf("Closes at 08:15"), host.heard)
        assertTrue(host.ticks.isEmpty())
        assertEquals(1, host.exits)
    }

    @Test fun delayedTrayAcknowledgementRetiresTheReturnedHeaderEvenWhenExpiryWins() {
        for (ms in listOf(24_999L, 25_000L)) {
            val host = Host(fresh)
            host.lifecycle(0)
            val prior = host.actions
            val source = host.view.strip
            val option = OptionView(0, "First", false)
            lateinit var returned: MessengersA11y
            val picked = host.initialHeader.reply(source, host.owner.run, option) { run, index ->
                host.present(Site.QUESTION_BAR)
                host.header(listOf(option))
                returned = host.actions
                host.owner.choose(ms, run, index)
            }
            assertEquals(ms < 25_000, picked)
            val reveal = host.initialHeader.acknowledge(source, picked, host.owner.snapshot == null) { host.exits++ }
            assertFalse(reveal)
            assertFalse(prior.letTimePass.invoke())
            assertFalse(returned.options.single().invoke())
            assertNull(host.view.actions)
            host.view.retire { host.exits++ }
            assertEquals(1, host.exits)
            val expected = if (picked) null to Input.Choose(0, 0) else at to Input.Timeout(0)
            assertEquals(expected, host.inputs.single())
            assertEquals(listOf("Closes at 08:15"), host.heard)
        }
    }

    @Test fun delayedNavigationCannotReleaseAnotherRunAtTheSameSample() {
        val host = Host(fresh)
        host.lifecycle(0)
        val first = host.owner.run
        val receipt = host.current
        var published = 0
        val late = host.view.PhoneReturn({
            host.lifecycle(0, DeadlinePause.APP)
            host.lifecycle(0)
            "question"
        }) { published++ }
        late.opened("question")
        assertFalse(late.afterNavigation())
        assertTrue(first !== host.owner.run)
        assertEquals(receipt, host.current)
        assertEquals(0, published)
        assertNull(host.queue(Site.HEADER).present())
        val current = host.view.PhoneReturn({ "question" }) { published++ }
        current.opened("question")
        assertTrue(current.afterNavigation())
        assertFalse(late.afterNavigation())
        assertEquals(1, published)
        host.header(emptyList())
        assertTrue(host.actions.letTimePass.invoke())
        assertEquals(at to Input.Timeout(0), host.inputs.single())
    }

    @Test fun onlyTheCurrentReturnCanReleaseAndItStillNeedsFreshRows() {
        val host = Host(fresh)
        host.lifecycle(0)
        val old = host.actions
        val early = host.queue(Site.HEADER)
        val stale = host.view.holdForReturn()
        val release = host.view.holdForReturn()
        assertFalse(stale())
        assertNull(early.present())
        val blocked = host.queue(Site.HEADER)
        assertNull(host.queue(Site.QUESTION_BAR).present())
        assertFalse(old.letTimePass.invoke())
        val direct = assertNotNull(host.slot.route(host.view.strip)?.present(1, 0, Site.HEADER))
        host.view.publishOptions(direct, emptyList())
        assertNull(host.view.actions)
        host.tick(12_500)
        assertTrue(release())
        assertFalse(release())
        host.view.publishOptions(direct, emptyList())
        assertNull(blocked.present())
        assertNull(host.view.actions)
        host.header(listOf(OptionView(0, "Current", false)))
        host.tick(20_000)
        assertEquals(listOf("Closes at 08:15", "Fifth"), host.heard)
        assertEquals(listOf("tick"), host.ticks)
        assertTrue(host.actions.options.single().invoke())
        assertEquals(null to Input.Choose(0, 0), host.inputs.single())
    }

    @Test fun anExpiredOrReplacedOwnerCannotReopenFromTheReturnStack() {
        for (expired in listOf(true, false)) {
            val host = Host(fresh)
            host.lifecycle(0)
            val old = host.actions
            val release = host.view.holdForReturn()
            assertFalse(old.options.first().invoke())
            if (expired) {
                host.tick(25_000)
                assertEquals(at to Input.Timeout(0), host.inputs.single())
                assertEquals(1, host.exits)
            } else {
                val next = Host(host.current, restored = true, slot = host.slot)
                next.lifecycle(1)
                assertTrue(next.actions.letTimePass.invoke())
                assertTrue(host.inputs.isEmpty())
                assertEquals(0, host.exits)
            }
            assertFalse(release())
            assertNull(host.view.actions)
            assertEquals(listOf("Closes at 08:15"), host.heard)
            assertTrue(host.ticks.isEmpty())
        }
    }

    @Test fun holdingDuringSpeechConsumesTheRemainingReminderAndTickSilently() {
        val host = Host(fresh)
        host.lifecycle(0)
        lateinit var release: () -> Boolean
        host.onSpeech = {
            assertEquals("Half", it)
            release = host.view.holdForReturn()
            assertNull(host.view.actions)
            assertNull(host.queue(Site.HEADER).present())
        }
        host.tick(20_000)
        assertTrue(release())
        host.header(emptyList())
        host.tick(20_000)
        assertEquals(listOf("Closes at 08:15", "Half"), host.heard)
        assertTrue(host.ticks.isEmpty())
        assertTrue(host.actions.letTimePass.invoke())
        assertEquals(at to Input.Timeout(0), host.inputs.single())
        assertEquals(1, host.exits)
    }

    @Test fun restoringTheSameVisitInvalidatesTheOldHostWithoutASeparateUnmount() {
        val first = Host(fresh)
        first.lifecycle(0)
        first.tick(12_500)
        val old = first.actions
        val next = Host(first.current, restored = true, slot = first.slot)
        next.lifecycle(0)
        first.view.publishOptions(next.initialHeader, emptyList())
        next.view.publishOptions(first.initialHeader, emptyList())
        assertNull(first.view.actions)
        assertFalse(old.options.first().invoke())
        assertFalse(old.letTimePass.invoke())
        assertNull(first.view.checkpoint(first.owner.run, 5_000))
        first.view.anchor(20_000, 5_000, Any())
        first.view.retire { error("stale exit") }
        assertEquals(listOf("Closes at 08:15", "Half"), first.heard)
        assertTrue(first.inputs.isEmpty())
        assertTrue(next.heard.isEmpty())
        next.tick(7_500)
        assertEquals(listOf("Fifth"), next.heard)
        assertEquals(listOf("tick"), next.ticks)
        assertTrue(next.actions.options[1].invoke())
        assertEquals(null to Input.Choose(0, 1), next.inputs.single())
        assertEquals(1, next.exits)
    }

    @Test fun replacingTheOwnerDuringSpeechCancelsItsQueuedReminderAndTick() {
        val first = Host(fresh)
        first.lifecycle(0)
        lateinit var next: Host
        first.onSpeech = {
            if (it == "Half") next = Host(first.current, restored = true, slot = first.slot)
        }
        first.tick(20_000)
        assertEquals(listOf("Closes at 08:15", "Half"), first.heard)
        assertTrue(first.ticks.isEmpty())
        next.lifecycle(0)
        next.tick(2_500)
        next.tick(5_000)
        assertTrue(next.heard.isEmpty())
        assertEquals(listOf("tick"), next.ticks)
        assertEquals(at to Input.Timeout(0), next.inputs.single())
        assertEquals(1, next.exits)
    }

    @Test fun resolvingGuardsReplacementsAndOnlyRefusalAllowsRetry() {
        for (acceptFirst in listOf(true, false)) {
            val rows = listOf(OptionView(0, "First", false))
            val initial = Any()
            val resumed = Any()
            val calls = mutableListOf<Pair<Any, Decision>>()
            val slot = DeadlineSlot()
            lateinit var view: Deadline
            fun publish() {
                val header = checkNotNull(slot.route(view.strip)?.present(1, 0, Site.HEADER))
                view.publishOptions(header, rows)
            }
            view = Deadline(slot, 1, 0, 25_000, 25_000, at, "Pass", { Speech("Open", "Half", "Fifth") }, false, {}) {
                run, decision ->
                calls.add(run to decision)
                if (calls.size == 1) {
                    publish()
                    assertFalse(checkNotNull(view.actions).letTimePass.invoke())
                    view.anchor(1, 24_999, null)
                    view.anchor(2, 24_999, resumed)
                    assertFalse(checkNotNull(view.actions).options.single().invoke())
                    acceptFirst
                } else true
            }
            publish()
            view.anchor(0, 25_000, initial)
            val original = checkNotNull(view.actions)
            assertEquals(acceptFirst, original.options.single().invoke())
            assertFalse(original.letTimePass.invoke())
            assertEquals(initial to Decision.Choose(0), calls.single())
            if (!acceptFirst) {
                assertTrue(checkNotNull(view.actions).letTimePass.invoke())
                assertEquals(resumed to Decision.Timeout, calls[1])
            }
            assertNull(view.actions)
        }
    }
}
