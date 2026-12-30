package check

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.apps.chat.media.WaitingPhoto
import studio.apps.chat.media.WaitingPhoto.Effect
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineProfile
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.engine.director.DeadlineStore
import studio.engine.director.DeadlineTimer
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Attempt
import studio.engine.world.AttemptState
import studio.engine.world.EpisodeKey
import studio.engine.world.Inventory
import studio.engine.world.Pending
import studio.engine.world.Stats
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Sources
import studio.script.model.Cast
import studio.script.model.ProofRules
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Header
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.sim.Bot
import studio.sim.Campaign
import studio.sim.Coverage
import studio.sim.FailedRun
import studio.sim.MoveKind
import studio.sim.OptionKey
import studio.sim.Policy
import studio.sim.PolicyMix
import studio.sim.Stop
import studio.sim.VmMoves
import studio.sim.WaitPolicyTest
import studio.sim.policy.Expiry
import studio.sim.policy.Publication
import studio.sim.policy.StoredRun
import studio.sim.policy.VmDeadlines
import studio.sim.policy.VmDeadlines.AskReach
import studio.sim.policy.WaitCampaign
import studio.sim.policy.WaitCoverage
import studio.sim.policy.WaitPolicy

internal class WaitBindingTest {
    @Test fun acceptedExpiriesAdvanceAtTheBoundaryThroughExistingControllers() {
        WaitPolicyTest().campaign(::elapse)
    }

    private val closes = StoryInstant(120)
    private val site = Expiry.Deadline(0, 0)
    private val skip = Expiry.Deadline(1, null)
    private val sites = setOf(site, skip)
    private val pack = EpisodePack(List(2) {
        InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "", null, listOf(OptionDef("0"), OptionDef("1")))
    })
    private val deadlines = VmDeadlines(pack, sites)
    private val start = World(
        episode = EpisodeKey(TitleId("test"), SeasonId("test"), 1),
        cast = Cast(),
        player = ContactId("me"),
        proof = ProofRules(),
        lexicon = emptyMap(),
        showActions = false,
        meterDefs = emptyMap(),
        flags = emptySet(),
        meters = emptyMap(),
        inventory = Inventory(),
        threads = emptyMap(),
        patience = emptyMap(),
        cards = emptySet(),
        counters = Stats(),
        rng = Rng(8),
        pending = Pending(0),
    )
    private val step = Step(start, emptyList(), Block.NeedsChoice(0), listOf(0, 2))
    private val timeout = Input.Timeout(0)
    private val manual = Input.Choose(0, 0)

    private val clean = start.copy(pending = Pending())
    private val marked = FlagId("marked")
    private val other = FlagId("other")
    private val question = InteractionDef(
        Presentation.REPLY, null, Resolution.COMMIT, "", null,
        listOf(OptionDef("0", flags = listOf(marked)), OptionDef("1", flags = listOf(other))),
    )
    private val endOp = Op.Lock("", true)
    private fun binding(option: Int?, seconds: Int = 25) = JsonObject(buildMap {
        put("deadline", JsonPrimitive(seconds))
        if (option != null) put("onTimeout", JsonPrimitive(option))
    })

    private fun jumpingEpisode(option: Int? = 0, seconds: Int = 25) = EpisodePack(
        listOf(question, question),
        ops = listOf(Op.Jump(2), Op.Ask(1), Op.Ask(0), endOp),
        direction = mapOf("choice.1" to binding(null), "choice.2" to binding(option, seconds)),
    )

    @Test fun vmCampaignReadsAskAddressesAndKeepsEverySourceAndUnvisitedQuestion() {
        val episode = jumpingEpisode()
        val active = VmDeadlines(episode)
        check(active.domain == sites)
        val refs = List(episode.ops.size) { SourceRef("test", it + 1) }
        val coverage = Coverage(LoweredEpisode(episode, Sources(refs)), emptySet())
        val waits = WaitCampaign(listOf(active.domain), active::expiry)
        val campaign = Campaign<World, Input>(1, { run, number, trace ->
            waits.observe(run, number, trace)
            coverage.record(trace.ops, trace.picks, trace.world.flags)
            val result = checkNotNull(trace.world.result)
            check(result.attempts.single().settled == 0 && result.flags == setOf(marked))
            check(result.stats.inputs == 1 && result.stats.choices == 1)
            check(trace.journal.single() == manual || trace.journal.single() == timeout)
        }) { _, _, _, policy, rng ->
            active.play(clean, policy, rng, timer = {
                check(it.block == Block.NeedsChoice(0) && it.visited == listOf(0, 2))
                0 to 25_000L
            })
        }
        val mix = PolicyMix<Input> { _, _ -> WaitPolicy(40, expiry = active::expiry) }
        val report = campaign.run(200, 31, mix, 2).report
        val waitsBySite = waits.report(report).single()
        check(report.stops.single() == mapOf(Stop.ENDED to 200))
        check(waitsBySite.hits == mapOf(site to 66, skip to 0) && waitsBySite.missedDeadlines == listOf(1))
        check(active.missedAsks(waitsBySite, report) == mapOf(1 to AskReach.NO_PATH))
        val reached = coverage.report()
        check(reached.total == 4 && reached.executed == 3 && reached.unreachable.single().lines == 2..2)
        check(reached.options.size == 4 && reached.options.getValue(OptionKey(0, 0)) == 200)
        println("Vm.run/apply seed=31 runs=200 timeouts=${waitsBySite.hits} missed=${waitsBySite.missedDeadlines}")
    }

    @Test fun everyLegalInputAfterTheOpeningJumpEndsWithoutOfferingQuestionOne() {
        val episode = jumpingEpisode()
        val active = VmDeadlines(episode)
        val opening = Vm.run(episode, clean)
        check(opening.visited == listOf(0, 2) && opening.block == Block.NeedsChoice(0))
        val inputs = active.valid(opening, Rng(31), 0, 25_000).map { it.input }
        check(inputs == listOf(timeout, manual, Input.Choose(0, 1)))
        check(Vm.apply(episode, opening.world, secondTimeout).getOrNull() == null)
        for (input in inputs) {
            val end = checkNotNull(Vm.apply(episode, opening.world, input).getOrNull())
            check(end.visited == listOf(3) && end.block == Block.Ended && end.world.status == Status.ENDED)
        }
    }

    @Test fun untriedBranchAndDeclinedTimeoutRemainDistinctFromAnUnconditionalBypass() {
        val condition = FlagExpr(listOf(FlagExpr.Term(other, false)))
        val episode = EpisodePack(
            listOf(question, question),
            ops = listOf(Op.Ask(0), Op.JumpUnless(condition, 3), Op.Ask(1), endOp),
            direction = mapOf("choice.0" to binding(0), "choice.2" to binding(null)),
        )
        val active = VmDeadlines(episode)
        fun run(first: Int, wait: Boolean): Map<Int, AskReach> {
            val waits = WaitCampaign(listOf(active.domain), active::expiry)
            val campaign = Campaign<World, Input>(1, waits::observe) { _, _, _, policy, rng ->
                active.play(clean, policy, rng, timer = { (it.block as Block.NeedsChoice).interaction to 25_000L })
            }
            val mix = PolicyMix<Input> { _, _ ->
                Policy { moves, history, draw ->
                    if (history.isEmpty()) moves.single { it.input == Input.Choose(0, first) }
                    else {
                        check(moves.first().input == secondTimeout)
                        WaitPolicy(if (wait) 100 else 0, expiry = active::expiry).choose(moves, history, draw)
                    }
                }
            }
            val report = campaign.run(1, 31, mix, 1).report
            val summary = waits.report(report).single()
            val taken = first == 1 && wait
            check(summary.hits == mapOf(site to 0, skip to if (taken) 1 else 0))
            check(summary.missedDeadlines == if (taken) listOf(0) else listOf(0, 1))
            return active.missedAsks(summary, report)
        }
        val bypass = run(0, true)
        val declined = run(1, false)
        val accepted = run(1, true)
        check(bypass == mapOf(0 to AskReach.VISITED, 1 to AskReach.UNVISITED))
        check(declined == mapOf(0 to AskReach.VISITED, 1 to AskReach.VISITED))
        check(accepted == mapOf(0 to AskReach.VISITED))
        println("Conditional seed=31 bypass=$bypass declined=$declined accepted=$accepted")
    }

    @Test fun bindingOnASkippedAskStillAppliesAtTheRepeatedAskAndEndsAtTheFirstFinalLock() {
        val episode = EpisodePack(
            listOf(question, question),
            ops = listOf(Op.Jump(2), Op.Ask(0), Op.Lock("", false), Op.Ask(0), endOp, Op.Ask(1), endOp),
            direction = mapOf("choice.1" to binding(0), "choice.5" to binding(null)),
        )
        val active = VmDeadlines(episode)
        val waits = WaitCampaign(listOf(active.domain), active::expiry)
        val campaign = Campaign<World, Input>(1, waits::observe) { _, _, _, policy, rng ->
            active.play(clean, policy, rng, timer = {
                check(it.visited == listOf(0, 2, 3))
                0 to 25_000L
            })
        }
        val mix = PolicyMix<Input> { _, _ -> WaitPolicy(0, expiry = active::expiry) }
        val report = campaign.run(1, 31, mix, 1).report
        val summary = waits.report(report).single()
        check(summary.missedDeadlines == listOf(0, 1))
        check(active.missedAsks(summary, report) == mapOf(0 to AskReach.VISITED, 1 to AskReach.NO_PATH))
    }

    @Test fun vmCommitsTheMarkedOptionOrSkipsWithoutInventingAChoice() {
        for (option in listOf(0, 1, null)) {
            val episode = EpisodePack(
                listOf(question), ops = listOf(Op.Ask(0), endOp), direction = mapOf("choice.0" to binding(option)),
            )
            val active = VmDeadlines(episode)
            val policy = WaitPolicy(0, expiry = active::expiry)
            val due = active.play(clean, policy, Rng(1), timer = { 0 to 0L })
            val result = checkNotNull(due.world.result)
            check(due.stop == Stop.ENDED && due.journal == listOf(timeout))
            val record = result.attempts.single()
            check(record.settled == option && result.stats.inputs == 1)
            if (option == null) {
                check(record.state == AttemptState.TIMED_OUT && record.tries == 0 && result.stats.choices == 0)
                check(due.picks.isEmpty() && result.flags.isEmpty())
            } else {
                check(record.state == AttemptState.RESOLVED && record.tries == 1 && result.stats.choices == 1)
                check(due.picks == mapOf(OptionKey(0, option) to 1))
                check(result.flags == setOf(if (option == 0) marked else other))
            }
            val early = active.play(clean, policy, Rng(1), timer = { 0 to 1L })
            check(early.journal == listOf(manual) && early.world.flags == setOf(marked))
        }
    }

    @Test fun vmRefusesWrongCoverageBeforeItCanCreditAnUnrelatedOption() {
        val ops = listOf(Op.Ask(0), endOp)
        val episode = EpisodePack(listOf(question), ops = ops, direction = mapOf("choice.0" to binding(1)))
        val wrong = VmDeadlines(episode, listOf(site))
        assertThrows(IllegalArgumentException::class.java) { wrong.boundSeconds(0) }
        assertThrows(IllegalArgumentException::class.java) {
            wrong.play(clean, WaitPolicy(100, expiry = wrong::expiry), Rng(1), timer = { 0 to 0L })
        }
        for (invalid in listOf(binding(2), binding(null, 0), binding(-1))) {
            assertThrows(IllegalArgumentException::class.java) {
                VmDeadlines(EpisodePack(listOf(question), ops = ops, direction = mapOf("choice.0" to invalid)))
            }
        }
        val untimed = VmDeadlines(EpisodePack(listOf(question), ops = ops))
        val ordinary = untimed.play(clean, WaitPolicy(100, expiry = untimed::expiry), Rng(1), timer = { null })
        check(ordinary.stop == Stop.ENDED && ordinary.journal == listOf(manual) && untimed.domain.isEmpty())
    }

    @Test fun missingLockAfterVmTimeoutRetainsTheAcceptedJournalAndFailsCoverage() {
        val episode = EpisodePack(
            listOf(question), ops = listOf(Op.Ask(0)), direction = mapOf("choice.0" to binding(0)),
        )
        val active = VmDeadlines(episode)
        val trace = active.play(clean, WaitPolicy(100, expiry = active::expiry), Rng(1), timer = { 0 to 1L })
        check(trace.stop == Stop.FAULTED && trace.world.status == Status.FAULTED)
        check(trace.journal == listOf(timeout) && trace.world.lastGood?.pending?.interaction == 0)
        val waits = WaitCoverage(active.domain, active::expiry)
        waits.record(trace)
        assertThrows(IllegalStateException::class.java) { waits.report() }
    }

    private val before = StoryInstant(100)
    private data class SavedStep(
        val save: DeadlineSave,
        val step: Step,
        val journal: List<Input>,
        val timeoutClocks: List<StoryInstant?>,
    )

    /** One blocking Ask at a time. Only this in-module fixture accesses the director and World.clock. */
    private inner class VmStore(val episode: EpisodePack, restored: SavedStep? = null) : DeadlineStore {
        val active = VmDeadlines(episode)
        private var replayed = restored
        private lateinit var offered: DeadlineSave
        private var claimed: DeadlineTimer? = null
        private var rejected = false
        @get:Synchronized
        @set:Synchronized
        var saved = restored ?: open(Vm.run(episode, clean.copy(clock = before)), emptyList(), emptyList())
        override val current get() = saved.save
        var refuse = false
        var staged = 0
            private set
        var offers = 0
            private set
        var claims = 0
            private set

        private fun open(step: Step, journal: List<Input>, timeoutClocks: List<StoryInstant?>): SavedStep {
            val index = (step.block as Block.NeedsChoice).interaction
            val profile = DeadlineProfile { error("Explicit seconds bypass the curve") }
            val at = StoryInstant(closes.epochMinute + 20L * journal.size)
            val wait = profile.bind(index, step.world.clock, at, seconds = active.boundSeconds(index))
            return SavedStep(DeadlineSave(journal.size + 1L, 0, wait), step, journal, timeoutClocks)
        }

        @Synchronized
        override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
            if (expected != current) return false
            check(next.occurrence == expected.occurrence && next.revision == expected.revision + 1)
            val wait = checkNotNull(expected.wait)
            if (input == null) {
                check(at == null && next.wait != null && next.wait.remainingMs <= wait.remainingMs)
                saved = saved.copy(save = next)
                return true
            }
            check(next.wait == null && wait.interaction == saved.step.world.pending.interaction)
            check((input is Input.Timeout) == (wait.remainingMs == 0L))
            check(at == wait.closesAt.takeIf { input is Input.Timeout })
            val world = saved.step.world
            val timed = if (at == null) world else world.copy(clock = at)
            val candidate = Vm.apply(episode, timed, input).getOrNull() ?: return false
            staged++
            if (refuse) {
                rejected = true
                return false
            }
            val journal = saved.journal + input
            val clocks = if (input is Input.Timeout) saved.timeoutClocks + timed.clock else saved.timeoutClocks
            saved = if (candidate.block is Block.NeedsChoice) open(candidate, journal, clocks)
            else SavedStep(next, candidate, journal, clocks)
            return true
        }

        fun restart(duringReplay: (Input.Timeout) -> Unit = {}): VmStore {
            val checkpoint = saved
            val journal = checkpoint.journal.map {
                when (it) {
                    is Input.Choose -> it.copy()
                    is Input.Timeout -> it.copy()
                    else -> error("Unexpected saved input")
                }
            }
            val clocks = checkpoint.timeoutClocks.toList()
            require(clocks.size == journal.count { it is Input.Timeout })
            val times = clocks.iterator()
            val step = active.rebuild(clean.copy(clock = before), journal, { saved == checkpoint }) { world, input ->
                duringReplay(input)
                world.copy(clock = times.next())
            }
            val save = checkpoint.save.copy(wait = checkNotNull(checkpoint.save.wait).copy())
            return VmStore(episode, SavedStep(save, step, journal, clocks))
        }

        fun begin(
            policy: Policy<Input>,
            rng: Rng,
            budget: Int = Bot.DEFAULT_BUDGET,
            beforeOffer: (Step) -> Unit = {},
        ) = active.playStored(saved.step, policy, rng, { step ->
            beforeOffer(step)
            timer(step)
        }, budget = budget, advance = ::advance)

        fun play(policy: Policy<Input>, rng: Rng) = begin(policy, rng).trace

        fun resume(
            previous: StoredRun,
            policy: Policy<Input>,
            rng: Rng,
            budget: Int = previous.budget,
            afterCommit: (SavedStep) -> Unit = {},
        ): StoredRun {
            var checkpoint = replayed ?: saved
            try {
                return active.resume(
                    checkpoint.step, checkpoint.journal, previous, policy, rng, ::timer,
                    claim = { claim(checkpoint) }, budget = budget,
                ) { pack, world, input ->
                    val result = synchronized(this) {
                        advance(pack, world, input).also { if (it is Publication.Committed) checkpoint = saved }
                    }
                    if (result is Publication.Committed) afterCommit(checkpoint)
                    result
                }
            } finally {
                // An invalid policy move can end the run without ever calling advance.
                claimed = null
            }
        }

        @Synchronized
        private fun claim(checkpoint: SavedStep): Boolean {
            claims++
            if (saved != checkpoint) return false
            claimed = DeadlineTimer.restore(checkpoint.save, this) ?: return false
            replayed = null
            return true
        }

        private fun timer(step: Step): Pair<Int, Long> {
            check(step === saved.step)
            offers++
            offered = current
            return checkNotNull(claimed?.snapshot ?: offered.wait).run { interaction to remainingMs }
        }

        @Synchronized
        private fun advance(pack: EpisodePack, world: World, input: Input): Publication {
            check(pack === episode)
            // Another controller may already have committed the very input our policy chose.
            if (world !== saved.step.world) return Publication.Fault
            val count = saved.journal.size
            val timer = claimed ?: DeadlineTimer.restore(offered, this) ?: return Publication.Fault
            claimed = null
            val wait = checkNotNull(timer.snapshot)
            rejected = false
            val now = 3_600_000L
            timer.lifecycle(now, emptySet()) // A restored zero dispatches here.
            when (input) {
                is Input.Choose -> timer.choose(now, timer.run, input.option)
                is Input.Timeout -> if (wait.remainingMs > 0) timer.tick(now + wait.remainingMs, timer.run)
                else -> error("Unexpected move")
            }
            return when {
                rejected -> Publication.Refused
                saved.journal.size == count + 1 && saved.journal.last() == input -> Publication.Committed(saved.step)
                else -> Publication.Fault
            }
        }
    }

    @Test fun storedCampaignMatchesTheDirectVmAndKeepsTheSkippedQuestionUnvisited() {
        val episode = jumpingEpisode()
        val active = VmDeadlines(episode)
        val waits = WaitCampaign(listOf(active.domain), active::expiry)
        val campaign = Campaign<World, Input>(1, waits::observe) { _, _, _, policy, rng ->
            val store = VmStore(episode)
            check(store.current.wait == DeadlineState(0, 25_000, 25_000, closes))
            val trace = store.play(policy, rng)
            val twin = active.play(clean, policy, rng, timer = { 0 to 25_000L })
            check(trace.journal == twin.journal && trace.journal == store.saved.journal)
            check(trace.picks == twin.picks && trace.ops == twin.ops && trace.counts == twin.counts)
            check(trace.world === store.saved.step.world && store.current.wait == null && store.staged == 1)
            check(trace.world.clock == if (store.saved.journal.single() == timeout) closes else before)
            val result = checkNotNull(trace.world.result)
            val direct = checkNotNull(twin.world.result)
            check(result.stats == direct.stats && result.attempts == direct.attempts && result.carry == direct.carry)
            trace
        }
        val mix = PolicyMix<Input> { _, _ -> WaitPolicy(40, expiry = active::expiry) }
        val report = campaign.run(200, 31, mix, 2).report
        val outcomes = waits.report(report).single()
        check(report.stops.single() == mapOf(Stop.ENDED to 200))
        check(report.ops.single().stream().toArray().toList() == listOf(0, 2, 3))
        check(report.visits.single() == mapOf(OptionKey(0, 0) to 200))
        check(outcomes.hits == mapOf(site to 66, skip to 0) && outcomes.missedDeadlines == listOf(1))
        println("VM + store seed=31 runs=200 timeouts=${outcomes.hits} missed=${outcomes.missedDeadlines}")
    }

    @Test fun interruptedRestoredWaitPublishesOneEndingAndMatchesTheUninterruptedVm() {
        for (option in listOf(0, null)) {
            val episode = jumpingEpisode(option, 7)
            val active = VmDeadlines(episode)
            val waits = WaitCampaign(listOf(active.domain), active::expiry)
            val campaign = Campaign<World, Input>(1, waits::observe) { _, _, _, policy, rng ->
                val control = VmStore(episode).play(policy, rng)
                val first = VmStore(episode)
                val opening = checkNotNull(DeadlineTimer.restore(first.current, first))
                opening.lifecycle(0, emptySet())
                opening.tick(2_000, opening.run)
                val store = first.restart()
                val timer = checkNotNull(DeadlineTimer.restore(store.current, store))
                val restored = checkNotNull(timer.lifecycle(0, emptySet()))
                val preCall = checkNotNull(timer.run)
                check(restored.remainingMs == 5_000L)
                check(timer.lifecycle(0, setOf(DeadlinePause.CALL)) == restored)
                check(timer.lifecycle(10, setOf(DeadlinePause.CALL, DeadlinePause.SETTINGS)) == null)
                check(timer.lifecycle(20, setOf(DeadlinePause.SETTINGS)) == null)
                val frozen = store.saved
                timer.tick(7_000, preCall)
                check(timer.lifecycle(3_600_000, emptySet()) == restored)
                val fresh = checkNotNull(timer.run)
                check(timer.lifecycle(3_600_000, emptySet()) == null)
                val run = active.playStored(store.saved.step, policy, rng, timer = {
                    val wait = checkNotNull(timer.snapshot)
                    wait.interaction to wait.remainingMs
                }) { _, world, input ->
                    check(input == timeout && world === frozen.step.world && world.clock == before)
                    timer.tick(3_605_000, preCall)
                    check(store.saved == frozen && store.staged == 0)
                    timer.tick(3_605_000, fresh)
                    timer.tick(3_605_001, fresh)
                    check(store.staged == 1 && store.saved.journal == listOf(timeout) && store.current.wait == null)
                    check(store.saved.timeoutClocks == listOf(closes))
                    Publication.Committed(store.saved.step)
                }.trace
                check(run.journal == control.journal && run.journal == store.saved.journal)
                check(run.ops == control.ops && run.counts == control.counts && run.picks == control.picks)
                checkEnding(run.world, control.world)
                run
            }
            val mix = PolicyMix<Input> { _, _ -> WaitPolicy(100, expiry = active::expiry) }
            val report = campaign.run(1, 31, mix, 1).report
            check(report.stops.single() == mapOf(Stop.ENDED to 1))
            check(report.visits.single() == if (option == null) emptyMap() else mapOf(OptionKey(0, option) to 1))
            check(waits.report(report).single().hits == mapOf(Expiry.Deadline(0, option) to 1, skip to 0))
        }
    }

    @Test fun refusedVmExpiryPreservesZeroAndThePriorWorldUntilOneRestoredCommit() {
        for (option in listOf(0, 1, null)) {
            val store = VmStore(jumpingEpisode(option, 7))
            val first = store.saved
            check(first.save.wait == DeadlineState(0, 7_000, 7_000, closes))
            store.refuse = true
            val failed = store.play(WaitPolicy(100, expiry = store.active::expiry), Rng(8))
            val zero = store.current
            check(zero.wait == DeadlineState(0, 7_000, 0, closes) && store.staged == 1)
            check(store.saved == first.copy(save = zero) && failed.world === first.step.world)
            check(failed.world.clock == before && failed.world.result == null && failed.world.flags.isEmpty())
            check(failed.stop == Stop.FAULTED && failed.journal.isEmpty() && failed.picks.isEmpty())
            check(failed.ops.stream().toArray().toList() == listOf(0, 2))
            check(DeadlineTimer.restore(first.save, store) == null)
            store.refuse = false
            val retry = store.play(WaitPolicy(0, expiry = store.active::expiry), Rng(8))
            check(retry.stop == Stop.ENDED && retry.journal == listOf(timeout) && store.saved.journal == retry.journal)
            check(store.staged == 2 && retry.world.clock == closes && store.current.wait == null)
            check(DeadlineTimer.restore(zero, store) == null && DeadlineTimer.restore(store.current, store) == null)
            val result = checkNotNull(retry.world.result)
            check(result.stats.inputs == 1 && result.attempts.single().settled == option)
            val expectedFlags = when (option) {
                0 -> setOf(marked)
                1 -> setOf(other)
                else -> emptySet()
            }
            check(result.flags == expectedFlags)
            check(retry.picks == if (option == null) emptyMap() else mapOf(OptionKey(0, option) to 1))
            val counts = WaitCoverage(store.active.domain, store.active::expiry)
            counts.record(retry)
            check(counts.report() == mapOf(Expiry.Deadline(0, option) to 1, skip to 0))
        }
    }

    @Test fun refusedManualZeroRetainsTheLastMillisecondAndNeverSetsTheClosingClock() {
        val store = VmStore(jumpingEpisode(1))
        val old = checkNotNull(DeadlineTimer.restore(store.current, store))
        old.lifecycle(0, emptySet())
        val run = old.run
        old.tick(24_999, run)
        val one = store.saved
        val ordinary = WaitPolicy(0, expiry = store.active::expiry)
        store.refuse = true
        val rejected = store.play(ordinary, Rng(8))
        check(rejected.stop == Stop.FAULTED && rejected.journal.isEmpty() && store.saved.step === one.step)
        check(store.current.wait?.remainingMs == 1L && store.staged == 1)
        store.refuse = false
        old.tick(25_000, run)
        check(store.current.wait?.remainingMs == 1L && store.saved.journal.isEmpty())
        val retry = store.play(ordinary, Rng(8))
        check(retry.stop == Stop.ENDED && retry.journal == listOf(manual) && retry.world.clock == before)
        check(retry.world.flags == setOf(marked) && retry.picks == mapOf(OptionKey(0, 0) to 1))
        check(store.current.wait == null && store.saved.journal == listOf(manual) && store.staged == 2)
    }

    private val prefixFlag = FlagId("prefix")
    private val secondClose = StoryInstant(140)
    private val secondTimeout = Input.Timeout(1)

    private fun checkEnding(actual: World, expected: World) {
        // The harness's empty Replay placeholder has referential equality. Compare every other field.
        val result = checkNotNull(actual.result)
        val twin = checkNotNull(expected.result)
        check(actual == expected.copy(result = twin.copy(replay = result.replay)))
    }

    private fun twoAsks(option: Int?) = EpisodePack(
        listOf(
            InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "", null,
                listOf(OptionDef("0", flags = listOf(prefixFlag)))),
            question,
        ),
        ops = listOf(Op.Ask(0), Op.Ask(1), endOp),
        direction = mapOf("choice.0" to binding(0, 7), "choice.1" to binding(option, 11)),
    )

    @Test fun consecutiveAsksCoverBothTimersWithoutCreditingALegacySkipAsOptionZero() {
        val episode = twoAsks(null)
        val active = VmDeadlines(episode)
        val waits = WaitCampaign(listOf(active.domain), active::expiry)
        val campaign = Campaign<World, Input>(1, waits::observe) { _, _, _, policy, rng ->
            val store = VmStore(episode)
            val run = store.play(policy, rng)
            val twin = active.play(clean.copy(clock = before), policy, rng, timer = {
                val index = (it.block as Block.NeedsChoice).interaction
                index to if (index == 0) 7_000L else 11_000L
            })
            check(run.journal == twin.journal && run.journal == store.saved.journal && run.journal.size == 2)
            check(run.ops == twin.ops && run.picks == twin.picks && run.counts == twin.counts)
            val clock = when {
                secondTimeout in run.journal -> secondClose
                timeout in run.journal -> closes
                else -> before
            }
            checkEnding(run.world, twin.world.copy(clock = clock))
            check(store.staged == 2 && store.current.wait == null)
            run
        }
        val mix = PolicyMix<Input> { _, _ -> WaitPolicy(40, expiry = active::expiry) }
        val report = campaign.run(200, 31, mix, 2).report
        val outcomes = waits.report(report).single()
        val skipped = outcomes.hits.getValue(skip)
        check(report.stops.single() == mapOf(Stop.ENDED to 200) && outcomes.missedDeadlines.isEmpty())
        check(outcomes.hits.getValue(site) == 66 && skipped in 1..199)
        check(report.visits.single() == mapOf(OptionKey(0, 0) to 200, OptionKey(1, 0) to 200 - skipped))
        check(report.ops.single().stream().toArray().toList() == listOf(0, 1, 2))
        println("Two Asks seed=31 runs=200 timeouts=${outcomes.hits} missed=${outcomes.missedDeadlines}")
    }

    @Test fun rejectedSecondExpiryRetainsOneCommittedPrefixAndFencesBothOldTimers() {
        for (first in listOf(manual, timeout)) for (option in listOf(0, 1, null)) {
            val episode = twoAsks(option)
            val store = VmStore(episode)
            val rng = Rng(8)
            val old = checkNotNull(DeadlineTimer.restore(store.current, store))
            old.lifecycle(0, emptySet())
            val firstRun = checkNotNull(old.run)
            val firstSave = store.current
            lateinit var second: SavedStep
            lateinit var displaced: DeadlineTimer
            lateinit var secondRun: Any
            var refusedDraw: Rng? = null
            val policy = Policy<Input> { moves, history, draw ->
                if (history.isEmpty()) moves.single { it.input == first }
                else {
                    check(history == listOf(first))
                    check(second.save.wait == DeadlineState(1, 11_000, 11_000, secondClose))
                    old.tick(7_000, firstRun)
                    check(old.run == null && store.saved === second && store.staged == 1)
                    check(DeadlineTimer.restore(firstSave, store) == null)
                    store.refuse = true
                    refusedDraw = draw
                    moves.single { it.input == secondTimeout }
                }
            }
            val refusal = store.begin(policy, rng) { step ->
                if (step.block == Block.NeedsChoice(1)) {
                    displaced = checkNotNull(DeadlineTimer.restore(store.current, store))
                    displaced.lifecycle(0, emptySet())
                    secondRun = checkNotNull(displaced.run)
                    second = store.saved
                }
            }
            val failed = refusal.trace
            val zero = store.saved
            check(zero.save.wait == DeadlineState(1, 11_000, 0, secondClose) && store.staged == 2)
            check(zero == second.copy(save = zero.save) && zero.journal == listOf(first))
            check(failed.stop == Stop.FAULTED && failed.world === second.step.world && failed.journal == zero.journal)
            check(failed.world.clock == if (first == timeout) closes else before)
            check(failed.world.flags == setOf(prefixFlag) && failed.world.result == null)
            check(failed.world.stats.inputs == 1 && failed.world.pending.interaction == 1)
            check(failed.picks == mapOf(OptionKey(0, 0) to 1) && failed.counts == mapOf(MoveKind.CHOOSE to 1))
            check(failed.ops.stream().toArray().toList() == listOf(0, 1))
            store.refuse = false
            displaced.tick(11_000, secondRun)
            check(!displaced.choose(11_000, secondRun, 0) && !displaced.letTimePass(11_000, secondRun))
            check(DeadlineTimer.restore(second.save, store) == null && store.saved === zero && store.staged == 2)
            val retry = Policy<Input> { moves, history, draw ->
                check(history == listOf(first) && draw == refusedDraw && moves.single().input == secondTimeout)
                WaitPolicy(0, expiry = store.active::expiry).choose(moves, history, draw)
            }
            val recovered = store.resume(refusal, retry, rng, 2).trace
            val twin = VmStore(episode).play(Policy { moves, history, _ ->
                moves.single { it.input == if (history.isEmpty()) first else secondTimeout }
            }, rng)
            check(recovered.stop == Stop.ENDED && recovered.world.clock == secondClose)
            checkEnding(recovered.world, twin.world)
            check(recovered.journal == listOf(first, secondTimeout) && recovered.journal == store.saved.journal)
            check(recovered.picks == twin.picks && recovered.ops == twin.ops && recovered.counts == twin.counts)
            check(recovered.picks[OptionKey(1, 0)] == if (option == 0) 1 else null)
            val result = checkNotNull(recovered.world.result)
            check(result.stats.inputs == 2 && result.stats.choices == if (option == null) 1 else 2)
            check(result.attempts.map { it.settled } == listOf(0, option))
            val coverage = WaitCoverage(store.active.domain, store.active::expiry)
            coverage.record(recovered)
            check(coverage.report() == mapOf(site to (if (first == timeout) 1 else 0), Expiry.Deadline(1, option) to 1))
            check(!failed.ops[2] && recovered.ops[2] && store.current.wait == null && store.staged == 3)
            check(DeadlineTimer.restore(zero.save, store) == null)
        }
    }

    @Test fun resumeRejectsMismatchedHistoryAndWorldAndDebitsTheCommittedMove() {
        val store = VmStore(twoAsks(0))
        val rng = Rng(12)
        val refusal = store.begin(Policy { moves, history, _ ->
            store.refuse = history.isNotEmpty()
            moves.single { it.input == if (history.isEmpty()) manual else secondTimeout }
        }, rng)
        val failed = refusal.trace
        val zero = store.saved
        store.refuse = false
        val never = Policy<Input> { _, _, _ -> error("No draw before validating the prefix and budget") }
        fun reject(step: Step, journal: List<Input>) {
            assertThrows(IllegalArgumentException::class.java) {
                store.active.resume(
                    step, journal, refusal, never, rng, { error("No timer") }, { error("No claim") },
                ) { _, _, _ ->
                    error("No write")
                }
            }
        }
        reject(zero.step, listOf(timeout))
        reject(zero.step.copy(world = zero.step.world.copy(clock = closes)), zero.journal)
        reject(zero.step.copy(visited = listOf(2)), zero.journal)
        reject(zero.step.copy(visited = emptyList()), zero.journal)
        reject(zero.step.copy(block = Block.NeedsChoice(0)), zero.journal)
        reject(zero.step.copy(emits = emptyList()), zero.journal)
        assertThrows(IllegalArgumentException::class.java) { store.resume(refusal, never, rng, 0) }
        val stopped = store.resume(refusal, never, rng, 1).trace
        check(stopped.stop == Stop.BUDGET && stopped.journal == listOf(manual) && stopped.picks == failed.picks)
        check(stopped.ops == failed.ops && stopped.counts == failed.counts && store.saved === zero && store.staged == 2)
        val coverage = WaitCoverage(store.active.domain, store.active::expiry)
        coverage.record(failed)
        assertThrows(IllegalStateException::class.java) { coverage.report() }
    }

    @Test fun rebuiltSecondZeroCanBeRefusedAgainWithoutReplayingItsPrefix() {
        for (first in listOf(manual, timeout)) for (option in listOf(0, 1, null)) {
            val episode = twoAsks(option)
            val rng = Rng(8)
            val original = VmStore(episode)
            var refusedDraw: Rng? = null
            val refusal = original.begin(Policy { moves, history, draw ->
                original.refuse = history.isNotEmpty()
                if (original.refuse) refusedDraw = draw
                moves.single { it.input == if (history.isEmpty()) first else secondTimeout }
            }, rng)
            val zero = original.saved
            check(zero.save.wait == DeadlineState(1, 11_000, 0, secondClose))
            check(refusal.refused === zero.step && zero.journal == listOf(first) && original.staged == 2)
            val old = checkNotNull(DeadlineTimer.restore(zero.save, original))
            val claimed = original.current
            check(claimed == zero.save.copy(revision = zero.save.revision + 1))
            val restored = original.restart()
            val fresh = restored.saved
            check(fresh == original.saved && fresh.step !== zero.step && fresh.step.world !== zero.step.world)
            check(fresh.journal !== zero.journal && fresh.journal.single() !== first && fresh.save !== claimed)
            check(DeadlineTimer.restore(zero.save, restored) == null && restored.staged == 0)
            val retry = Policy<Input> { moves, history, draw ->
                check(history == listOf(first) && draw == refusedDraw && moves.single().input == secondTimeout)
                WaitPolicy(0, expiry = restored.active::expiry).choose(moves, history, draw)
            }
            restored.refuse = true
            val again = restored.resume(refusal, retry, rng, 2)
            check(again.trace.stop == Stop.FAULTED && again.refused === fresh.step)
            check(restored.current == claimed.copy(revision = claimed.revision + 1))
            check(restored.saved == fresh.copy(save = restored.current) && restored.staged == 1)
            check(again.trace.journal == fresh.journal && again.trace.world === fresh.step.world)
            check(again.trace.ops == refusal.trace.ops && again.trace.ops !== refusal.trace.ops)
            check(again.trace.picks == refusal.trace.picks && again.trace.counts == refusal.trace.counts)
            restored.refuse = false
            checkNotNull(DeadlineTimer.restore(claimed, original))
            old.lifecycle(9_000_000, emptySet())
            check(original.staged == 2 && DeadlineTimer.restore(claimed, restored) == null && restored.staged == 1)
            val recoveredStore = restored.restart()
            check(recoveredStore.saved == restored.saved && recoveredStore.saved.step !== restored.saved.step)
            val recovered = recoveredStore.resume(again, retry, rng, 2)
            val trace = recovered.trace
            val twin = VmStore(episode).play(Policy { moves, history, _ ->
                moves.single { it.input == if (history.isEmpty()) first else secondTimeout }
            }, rng)
            check(recovered.refused == null && trace.stop == Stop.ENDED && trace.world.clock == secondClose)
            check(trace.journal == listOf(first, secondTimeout) && trace.journal == recoveredStore.saved.journal)
            check(trace.picks == twin.picks && trace.counts == twin.counts && trace.ops == twin.ops)
            check(trace.picks[OptionKey(1, 0)] == if (option == 0) 1 else null)
            checkEnding(trace.world, twin.world)
            check(recoveredStore.staged == 1 && recoveredStore.current.wait == null)
            check(!again.trace.ops[2] && !refusal.trace.ops[2])
            val coverage = WaitCoverage(recoveredStore.active.domain, recoveredStore.active::expiry)
            coverage.record(trace)
            check(coverage.report() == mapOf(site to (if (first == timeout) 1 else 0), Expiry.Deadline(1, option) to 1))
        }
    }

    @Test fun aRefusedFirstMoveCannotRestartWithAnotherSeedEvenWithAnEmptyJournal() {
        val store = VmStore(twoAsks(0))
        val seed = Rng(31)
        store.refuse = true
        val refused = store.begin(WaitPolicy(0, expiry = store.active::expiry), seed, budget = 2)
        check(refused.refused === store.saved.step && refused.trace.journal.isEmpty() && store.staged == 1)
        val restored = store.restart()
        val saved = restored.saved
        assertThrows(IllegalArgumentException::class.java) {
            restored.resume(refused, WaitPolicy(0, expiry = restored.active::expiry), seed.nextLong().second)
        }
        check(restored.saved === saved && restored.staged == 0)
    }

    @Test fun committingARefusedFirstMoveBeforeASecondRefusalConsumesExactlyOneDrawAndMove() {
        for (first in listOf(manual, timeout)) for (option in listOf(0, 1, null)) {
            val episode = twoAsks(option)
            val seed = Rng(31)
            val journal = listOf(first, secondTimeout)
            val draws = mutableListOf<Rng>()
            val twin = VmStore(episode).begin(Policy { moves, history, draw ->
                draws += draw
                moves.single { it.input == journal[history.size] }
            }, seed, budget = 2).trace
            check(twin.stop == Stop.ENDED && draws.size == 2 && draws[0] != draws[1])
            var store = VmStore(episode)
            var reject: Input? = first
            val policy = Policy<Input> { moves, history, draw ->
                check(history == store.saved.journal && history == journal.take(history.size))
                check(draw == draws[history.size])
                val input = journal[history.size]
                store.refuse = input == reject
                moves.single { it.input == input }
            }
            val empty = store.begin(policy, seed, budget = 2)
            check(empty.trace.stop == Stop.FAULTED && empty.refused === store.saved.step && store.staged == 1)
            check(empty.trace.journal.isEmpty() && empty.trace.picks.isEmpty() && empty.trace.counts.isEmpty())
            check(store.current.wait?.remainingMs == if (first == timeout) 0L else 7_000L)
            store = store.restart()
            reject = secondTimeout
            val prefix = store.resume(empty, policy, seed)
            val trace = prefix.trace
            check(trace.stop == Stop.FAULTED && prefix.refused === store.saved.step && store.staged == 2)
            check(trace.journal == listOf(first) && trace.journal == store.saved.journal && prefix.budget == 2)
            check(trace.world.stats.inputs == 1 && trace.world.flags == setOf(prefixFlag))
            check(trace.picks == mapOf(OptionKey(0, 0) to 1) && trace.counts == mapOf(MoveKind.CHOOSE to 1))
            check(trace.ops.stream().toArray().toList() == listOf(0, 1) && !empty.trace.ops[1])
            check(store.current.wait == DeadlineState(1, 11_000, 0, secondClose))
            store = store.restart()
            val saved = store.saved
            assertThrows(IllegalArgumentException::class.java) {
                store.resume(prefix, WaitPolicy(0, expiry = store.active::expiry), seed.nextLong().second)
            }
            check(store.saved === saved && store.staged == 0)
            reject = null
            val done = store.resume(prefix, policy, seed).trace
            check(done.stop == Stop.ENDED && done.journal == journal && store.saved.journal == journal)
            check(store.staged == 1 && store.current.wait == null && done.world.stats.inputs == 2)
            check(done.picks == twin.picks && done.counts == twin.counts && done.ops == twin.ops && !trace.ops[2])
            checkEnding(done.world, twin.world)
        }
    }

    private fun moreAsks(vararg outcomes: Int?): EpisodePack {
        val pair = twoAsks(1)
        return EpisodePack(
            pair.interactions + outcomes.map { question },
            ops = pair.ops.dropLast(1) + outcomes.indices.map { Op.Ask(it + 2) } + endOp,
            direction = pair.direction + outcomes.mapIndexed { i, option -> "choice.${i + 2}" to binding(option) },
        )
    }

    @Test fun replayUsesTheCommittedClockWhenAJumpChangesTheFirstQuestion() {
        val seed = Rng(31)
        for (firstClose in listOf(closes, StoryInstant(127))) for (option in listOf(0, 1, null)) {
            val episode = EpisodePack(
                List(3) { question },
                ops = listOf(Op.Jump(2), Op.Ask(0), Op.Ask(1), Op.Ask(2), endOp),
                direction = mapOf("choice.1" to binding(0), "choice.2" to binding(0), "choice.3" to binding(option)),
            )
            val original = VmStore(episode)
            val wait = checkNotNull(original.current.wait).copy(closesAt = firstClose)
            original.saved = original.saved.copy(save = original.current.copy(wait = wait))
            val refused = original.begin(Policy { moves, history, _ ->
                original.refuse = history.isNotEmpty()
                moves.single { it.input is Input.Timeout }
            }, seed, budget = 2)
            val prefix = original.saved
            check(prefix.journal == listOf(secondTimeout) && prefix.step.world.clock == firstClose)
            check(prefix.save.wait == DeadlineState(2, 25_000, 0, secondClose))
            val restored = original.restart()
            check(restored.saved.step.world.clock == firstClose) {
                "Committed ${firstClose.epochMinute}, replayed ${restored.saved.step.world.clock?.epochMinute}"
            }
            check(restored.saved == prefix && restored.saved.step !== prefix.step)
            val trace = restored.resume(refused, WaitPolicy(0, expiry = restored.active::expiry), seed).trace
            check(trace.stop == Stop.ENDED && trace.world.clock == secondClose && restored.staged == 1)
            check(trace.journal == listOf(secondTimeout, Input.Timeout(2)) && trace.journal == restored.saved.journal)
            check(trace.picks == buildMap {
                put(OptionKey(1, 0), 1)
                if (option != null) put(OptionKey(2, option), 1)
            })
            val coverage = WaitCoverage(restored.active.domain, restored.active::expiry)
            coverage.record(trace)
            check(coverage.missedDeadlines() == listOf(0))
        }
    }

    @Test fun replayRejectsMissingOrExtraTimeoutClocksBeforeReplayingAnyInput() {
        val original = VmStore(twoAsks(0))
        original.begin(Policy { moves, history, _ ->
            original.refuse = history.isNotEmpty()
            moves.single { it.input is Input.Timeout }
        }, Rng(31))
        val prefix = original.saved
        check(prefix.timeoutClocks == listOf(closes))
        for (clocks in listOf(emptyList(), listOf(closes, secondClose))) {
            val broken = VmStore(original.episode, prefix.copy(timeoutClocks = clocks))
            assertThrows(IllegalArgumentException::class.java) { broken.restart { error("No replay") } }
            check(broken.claims == 0 && broken.offers == 0 && broken.staged == 0)
        }
    }

    @Test fun reconstructionRejectsAChangedTimerBeforeRetryingTheThirdExpiry() {
        val seed = Rng(31)
        val original = VmStore(moreAsks(0))
        val refusal = original.begin(Policy { moves, history, _ ->
            original.refuse = history.size == 2
            moves.single { it.input is Input.Timeout }
        }, seed, budget = 3)
        val prefix = original.saved
        val timer = prefix.save
        val wait = checkNotNull(timer.wait)
        check(prefix.journal == listOf(timeout, secondTimeout))
        check(wait == DeadlineState(2, 25_000, 0, StoryInstant(160)))
        val later = wait.copy(closesAt = StoryInstant(161))
        for (changed in listOf(
            timer.copy(revision = timer.revision + 1),
            timer.copy(wait = later),
            timer.copy(revision = timer.revision + 1, wait = later),
        )) {
            val live = VmStore(original.episode, prefix)
            assertThrows(IllegalArgumentException::class.java) {
                live.restart { input ->
                    if (input == secondTimeout) live.saved = prefix.copy(save = changed)
                }
            }
            check(live.saved == prefix.copy(save = changed) && live.offers == 0 && live.staged == 0)
        }
        val recovered = original.restart()
        val trace = recovered.resume(refusal, WaitPolicy(0, expiry = recovered.active::expiry), seed).trace
        check(trace.stop == Stop.ENDED && trace.world.clock == wait.closesAt)
        check(trace.journal == prefix.journal + Input.Timeout(2) && trace.picks[OptionKey(2, 0)] == 1)
        check(recovered.offers == 1 && recovered.staged == 1 && recovered.current.wait == null)
    }

    @Test fun aReplayedTimerCannotBeReplacedBeforeItsFirstOffer() {
        val seed = Rng(31)
        val original = VmStore(moreAsks(0))
        val refused = original.begin(Policy { moves, history, _ ->
            original.refuse = history.size == 2
            moves.single { it.input is Input.Timeout }
        }, seed, budget = 3)
        val timer = original.current
        val due = checkNotNull(timer.wait)
        check(due == DeadlineState(2, 25_000, 0, StoryInstant(160)))
        for (changed in listOf(
            timer.copy(revision = timer.revision + 1),
            timer.copy(occurrence = timer.occurrence + 1),
            timer.copy(wait = due.copy(remainingMs = 1)),
            timer.copy(wait = due.copy(closesAt = StoryInstant(161))),
        )) {
            val retry = original.restart()
            val replacement = retry.saved.copy(save = changed)
            retry.saved = replacement
            assertThrows(IllegalArgumentException::class.java) {
                retry.resume(refused, WaitPolicy(0, expiry = retry.active::expiry), seed)
            }
            check(retry.saved === replacement && retry.offers == 0 && retry.staged == 0)
        }
    }

    @Test fun retryCannotRetargetAnAlreadyDueQuestionAfterTwoCommittedInputs() {
        val seed = Rng(31)
        val original = VmStore(moreAsks(1))
        val refused = original.begin(Policy { moves, history, _ ->
            original.refuse = history.size == 2
            moves.single { it.input is Input.Timeout }
        }, seed, budget = 3)
        val saved = original.saved
        check(saved.journal == listOf(timeout, secondTimeout) && saved.save.wait?.remainingMs == 0L)
        val pack = original.episode
        val changedTime = pack.direction + ("choice.2" to binding(1, 26))
        for (replacement in listOf(
            moreAsks(null), moreAsks(0),
            EpisodePack(pack.interactions, ops = pack.ops, direction = changedTime),
            EpisodePack(pack.interactions, ops = pack.ops, direction = pack.direction, header = Header("changed")),
        )) {
            val store = VmStore(replacement, saved).restart()
            val copy = store.saved
            check(copy == saved && copy.step !== saved.step)
            assertThrows(IllegalArgumentException::class.java) {
                store.resume(refused, WaitPolicy(0, expiry = store.active::expiry), seed)
            }
            check(store.saved === copy && store.offers == 0 && store.staged == 0)
        }
        val store = VmStore(moreAsks(1), saved).restart()
        val done = store.resume(refused, WaitPolicy(0, expiry = store.active::expiry), seed)
        check(done.trace.stop == Stop.ENDED && done.trace.picks[OptionKey(2, 1)] == 1)
        check(store.offers == 1 && store.staged == 1)
    }

    @Test fun retryCannotReplaceTheHostsExpiryDomainWhileKeepingTheSamePack() {
        val seed = Rng(31)
        val store = VmStore(twoAsks(1))
        store.refuse = true
        val run = store.begin(WaitPolicy(100, expiry = store.active::expiry), seed)
        val restored = store.restart()
        val saved = restored.saved
        val replacement = VmDeadlines(store.episode, listOf(Expiry.Deadline(0, null), Expiry.Deadline(1, 1)))
        val policy = WaitPolicy(0, expiry = replacement::expiry)
        assertThrows(IllegalArgumentException::class.java) {
            replacement.resume(
                saved.step, saved.journal, run, policy, seed, { error("No timer") }, { error("No claim") },
            ) { _, _, _ ->
                error("No publication")
            }
        }
    }

    @Test fun chainedRefusalsReuseEachDrawAndStopBeforeOfferingAFourthMove() {
        val seed = Rng(31)
        val advanced = seed.nextLong().second
        for (first in listOf(manual, timeout)) for (option in listOf(0, 1, null)) for (extra in listOf(false, true)) {
            val pack = if (extra) moreAsks(option, 0) else moreAsks(option)
            val inputs = listOf(first, secondTimeout, Input.Timeout(2))
            val draws = mutableListOf<Rng>()
            val twin = VmStore(pack).begin(Policy { moves, history, draw ->
                draws += draw
                moves.single { it.input == inputs[history.size] }
            }, seed, budget = 3).trace
            check(draws.distinct().size == 3 && twin.stop == if (extra) Stop.BUDGET else Stop.ENDED)
            var store = VmStore(pack)
            var rejectAt = 0
            val policy = Policy<Input> { moves, history, draw ->
                check(history == inputs.take(history.size) && history == store.saved.journal)
                check(draw == draws[history.size])
                store.refuse = history.size == rejectAt
                moves.single { it.input == inputs[history.size] }
            }
            var run = store.begin(policy, seed, budget = 3)
            repeat(3) { size ->
                val failed = run.trace
                check(run.refused === store.saved.step && failed.stop == Stop.FAULTED)
                check(run.episodeSeed == seed && run.budget == 3 && failed.journal == inputs.take(size))
                check(failed.world.stats.inputs == size && failed.journal == store.saved.journal)
                check(failed.ops.stream().toArray().toList() == (0..size).toList())
                check(store.current.wait?.interaction == size && store.staged == if (size == 0) 1 else 2)
                if (size > 0) check(store.current.wait?.remainingMs == 0L)
                store = store.restart()
                val saved = store.saved
                for (wrong in listOf(advanced, advanced.nextLong().second)) {
                    assertThrows(IllegalArgumentException::class.java) { store.resume(run, policy, wrong) }
                    check(store.saved === saved && store.offers == 0 && store.staged == 0)
                }
                rejectAt++
                run = store.resume(run, policy, seed)
                check(!failed.ops[size + 1])
            }
            val trace = run.trace
            check(run.refused == null && run.budget == 3 && run.episodeSeed == seed)
            check(store.offers == 1 && store.staged == 1 && trace.stop == twin.stop)
            check(trace.journal == inputs && trace.journal == store.saved.journal && trace.world.stats.inputs == 3)
            check(trace.ops == twin.ops && trace.picks == twin.picks && trace.counts == twin.counts)
            val coverage = WaitCoverage(store.active.domain, store.active::expiry)
            coverage.record(trace)
            if (extra) {
                check(trace.world == twin.world && store.current.wait?.interaction == 3 && store.current.revision == 0L)
                assertThrows(IllegalStateException::class.java) { coverage.report() }
            } else {
                checkEnding(trace.world, twin.world)
                check(coverage.report() == mapOf(
                    site to (if (first == timeout) 1 else 0),
                    Expiry.Deadline(1, 1) to 1,
                    Expiry.Deadline(2, option) to 1,
                ))
            }
        }
    }

    @Test fun repeatedRefusalsKeepTheOriginalLimitWhenResumeOmitsTheBudget() {
        val episode = moreAsks(0)
        val rng = Rng(8)
        for (first in listOf(manual, timeout)) {
            var store = VmStore(episode)
            var refusedDraw: Rng? = null
            val policy = Policy<Input> { moves, history, draw ->
                if (history.isEmpty()) moves.single { it.input == first }
                else {
                    check(history == listOf(first)) { "The third question exceeds the original two-input budget" }
                    if (refusedDraw == null) {
                        refusedDraw = draw
                        store.refuse = true
                    }
                    check(draw == refusedDraw)
                    moves.single { it.input == secondTimeout }
                }
            }
            var run = store.begin(policy, rng, budget = 2)
            repeat(4) { attempt ->
                check(run.trace.stop == Stop.FAULTED && run.refused === store.saved.step)
                check(run.trace.journal == listOf(first) && store.saved.journal == run.trace.journal)
                check(run.trace.world.stats.inputs == 1 && store.current.wait?.remainingMs == 0L)
                check(run.trace.picks == mapOf(OptionKey(0, 0) to 1) && !run.trace.ops[2])
                store = store.restart()
                store.refuse = attempt < 3
                run = store.resume(run, policy, rng)
                check(store.staged == 1)
            }
            check(run.trace.stop == Stop.BUDGET && run.refused == null)
            check(run.trace.journal == listOf(first, secondTimeout) && run.trace.journal == store.saved.journal)
            check(run.trace.world.stats.inputs == 2 && store.current.wait?.interaction == 2)
            check(run.trace.picks == mapOf(OptionKey(0, 0) to 1, OptionKey(1, 1) to 1) && !run.trace.ops[3])
        }
    }

    @Test fun aReducedRetryBudgetCannotBeRaisedAfterAnotherRestore() {
        val store = VmStore(twoAsks(null))
        val rng = Rng(8)
        val refusal = store.begin(Policy { moves, history, _ ->
            store.refuse = history.isNotEmpty()
            moves.single { it.input == if (history.isEmpty()) manual else secondTimeout }
        }, rng)
        val restored = store.restart()
        restored.refuse = true
        val reduced = restored.resume(refusal, WaitPolicy(0, expiry = restored.active::expiry), rng, 2)
        val fresh = restored.restart()
        val never = Policy<Input> { _, _, _ -> error("No offer above the saved limit") }
        assertThrows(IllegalArgumentException::class.java) { fresh.resume(reduced, never, rng, 3) }
        check(fresh.saved == restored.saved && fresh.staged == 0)
        val done = fresh.resume(reduced, WaitPolicy(0, expiry = fresh.active::expiry), rng)
        check(done.trace.stop == Stop.ENDED && done.trace.journal == listOf(manual, secondTimeout))
        check(done.trace.picks == mapOf(OptionKey(0, 0) to 1) && fresh.staged == 1)
    }

    @Test fun aNewOwnerBetweenRetryCommitsKeepsTheNextVisitAndTheAcceptedPrefix() {
        val seed = Rng(31)
        for (first in listOf(manual, timeout)) {
            val original = VmStore(twoAsks(1))
            original.refuse = true
            val choose = Policy<Input> { moves, history, _ ->
                moves.single { it.input == if (history.isEmpty()) first else secondTimeout }
            }
            val refusal = original.begin(choose, seed, budget = 2)
            val shared = original.restart()
            lateinit var replacement: SavedStep
            lateinit var owner: DeadlineTimer
            val lost = shared.resume(refusal, choose, seed) { committed ->
                if (committed.journal.size == 1) {
                    check(committed.journal.single() == first && committed.save.revision == 0L)
                    owner = checkNotNull(DeadlineTimer.restore(committed.save, shared))
                    replacement = shared.saved
                }
            }
            val trace = lost.trace
            check(trace.stop == Stop.FAULTED && lost.refused == null)
            check(shared.saved === replacement && shared.staged == 1 && shared.offers == 1)
            check(trace.journal == listOf(first) && trace.world === replacement.step.world)
            check(trace.world.clock == if (first == timeout) closes else before)
            check(trace.picks == mapOf(OptionKey(0, 0) to 1) && trace.ops.stream().toArray().toList() == listOf(0, 1))
            check(replacement.save.wait == DeadlineState(1, 11_000, 11_000, secondClose))
            assertThrows(IllegalArgumentException::class.java) { shared.resume(lost, choose, seed) }
            owner.lifecycle(0, emptySet())
            owner.tick(11_000, owner.run)
            check(shared.saved.journal == listOf(first, secondTimeout) && shared.staged == 2)
            check(shared.current.wait == null && shared.saved.step.world.clock == secondClose)
            check(trace.journal == listOf(first) && !trace.ops[2])
        }
    }

    @Test fun theLastBudgetedCommitDoesNotClaimOrCreditTheNextOwnersEnding() {
        val seed = Rng(31)
        for (first in listOf(manual, timeout)) for (limit in listOf(2, 3)) {
            val original = VmStore(moreAsks(0))
            val refusal = original.begin(Policy { moves, history, _ ->
                original.refuse = history.isNotEmpty()
                moves.single { it.input == if (history.isEmpty()) first else secondTimeout }
            }, seed, budget = 3)
            val shared = original.restart()
            val wait = WaitPolicy(0, expiry = shared.active::expiry)
            lateinit var prefix: SavedStep
            val result = shared.resume(refusal, wait, seed, limit) { committed ->
                prefix = committed
                val owner = checkNotNull(DeadlineTimer.restore(committed.save, shared))
                owner.lifecycle(0, emptySet())
                owner.tick(25_000, owner.run)
            }
            val trace = result.trace
            check(trace.stop == if (limit == 2) Stop.BUDGET else Stop.FAULTED)
            check(shared.claims == limit - 1 && shared.offers == 1 && shared.staged == 2)
            check(result.refused == null && trace.journal == listOf(first, secondTimeout))
            check(trace.world === prefix.step.world && trace.world.clock == secondClose)
            check(trace.picks == mapOf(OptionKey(0, 0) to 1, OptionKey(1, 1) to 1))
            check(trace.ops.stream().toArray().toList() == listOf(0, 1, 2))
            check(shared.saved.journal == trace.journal + Input.Timeout(2))
            check(shared.saved.step.block == Block.Ended && shared.current.wait == null)
            val coverage = WaitCoverage(shared.active.domain, shared.active::expiry)
            coverage.record(trace)
            assertThrows(IllegalStateException::class.java) { coverage.report() }
        }
    }

    @Test fun anotherOwnerFinishingTheOfferedLastMoveCannotCrashOrCreditTheRetry() {
        val seed = Rng(31)
        val original = VmStore(twoAsks(1))
        val refusal = original.begin(Policy { moves, history, _ ->
            original.refuse = history.isNotEmpty()
            moves.single { it.input is Input.Timeout }
        }, seed, budget = 2)
        val shared = original.restart()
        val previous = shared.saved
        val lost = shared.resume(refusal, Policy { moves, _, _ ->
            val owner = checkNotNull(DeadlineTimer.restore(shared.current, shared))
            owner.lifecycle(0, emptySet())
            check(shared.saved.step.block == Block.Ended)
            moves.single()
        }, seed)
        val trace = lost.trace
        check(trace.stop == Stop.FAULTED && lost.refused == null && trace.world === previous.step.world)
        check(trace.journal == listOf(timeout) && trace.picks == refusal.trace.picks)
        check(trace.ops == refusal.trace.ops && trace.counts == refusal.trace.counts)
        check(shared.claims == 1 && shared.offers == 1 && shared.staged == 1)
        check(shared.saved.journal == listOf(timeout, secondTimeout) && shared.current.wait == null)
    }

    @Test fun anInvalidRetryMoveCannotLeaveItsClaimOnTheSharedController() {
        val seed = Rng(31)
        val original = VmStore(twoAsks(0))
        original.refuse = true
        val wait = WaitPolicy(100, expiry = original.active::expiry)
        val refusal = original.begin(wait, seed, budget = 2)
        val shared = original.restart()
        val invalid = shared.resume(refusal, Policy { moves, _, _ -> moves.single().copy(input = Input.Send) }, seed)
        check(invalid.trace.stop == Stop.FAULTED && invalid.refused == null && invalid.trace.journal.isEmpty())
        check(shared.offers == 1 && shared.staged == 0 && shared.current.wait?.remainingMs == 0L)
        checkNotNull(DeadlineTimer.restore(shared.current, shared))
        val fresh = shared.begin(wait, seed, budget = 2).trace
        check(fresh.stop == Stop.ENDED && fresh.journal == listOf(timeout, secondTimeout))
        check(shared.staged == 2 && shared.current.wait == null)
    }

    @Test fun losingTheOfferedRevisionDuringRetryIsAFaultAndCannotWriteToTheNewVisit() {
        val store = VmStore(twoAsks(null))
        val rng = Rng(8)
        val refusal = store.begin(Policy { moves, history, _ ->
            store.refuse = history.isNotEmpty()
            moves.single { it.input == if (history.isEmpty()) manual else secondTimeout }
        }, rng)
        val restored = store.restart()
        val offered = restored.saved
        val lost = restored.resume(refusal, Policy { moves, _, _ ->
            check(restored.current == offered.save.copy(revision = offered.save.revision + 1))
            checkNotNull(DeadlineTimer.restore(restored.current, restored))
            moves.single()
        }, rng, 2)
        check(lost.trace.stop == Stop.FAULTED && lost.refused == null)
        check(lost.trace.journal == listOf(manual) && lost.trace.ops == refusal.trace.ops)
        check(restored.saved == offered.copy(save = offered.save.copy(revision = offered.save.revision + 2)))
        val never = Policy<Input> { _, _, _ -> error("Stale attempt cannot retry") }
        assertThrows(IllegalArgumentException::class.java) { restored.resume(lost, never, rng, 2) }
        check(restored.staged == 0 && restored.saved.journal == listOf(manual))
    }

    @Test fun invalidMovesRejectedInputsAndUnchangedWorldsNeverAuthorizeResume() {
        val store = VmStore(twoAsks(0))
        val active = store.active
        val rng = Rng(8)
        val saved = store.saved
        val wrong = store.begin(Policy { moves, _, _ -> moves.first().copy(input = Input.Send) }, rng)
        val due = WaitPolicy(100, expiry = active::expiry)
        val invalid = active.playStored(saved.step, due, rng, { 0 to 0L }) { episode, world, _ ->
            check(Vm.apply(episode, world, Input.Send) is Outcome.Err)
            Publication.Fault
        }
        val unchanged = active.playStored(saved.step, due, rng, { 0 to 0L }) { _, _, _ ->
            Publication.Committed(saved.step.copy(world = saved.step.world.copy()))
        }
        for (run in listOf(wrong, invalid, unchanged)) {
            check(run.trace.stop == Stop.FAULTED && run.refused == null && run.trace.journal.isEmpty())
            assertThrows(IllegalArgumentException::class.java) { store.resume(run, due, rng, 2) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            active.rebuild(clean, listOf(Input.Send), { true }) { _, _ -> error("Not a timeout") }
        }
        check(store.saved === saved && store.staged == 0)
    }

    private inner class Store : DeadlineStore {
        override var current = DeadlineSave(1, 0, DeadlineState(0, 25_000, 25_000, closes))
        val accepted = mutableListOf<Input>()
        var refuse = false

        override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
            if (expected != current || (refuse && input != null)) return false
            check(at == closes.takeIf { input == timeout })
            if (input != null) accepted.add(input)
            current = next
            return true
        }
    }

    private fun play(store: Store, percent: Int) = play(store, WaitPolicy(percent, expiry = deadlines::expiry), Rng(8))

    private fun play(
        store: Store,
        policy: Policy<Input>,
        seed: Rng,
        bindings: VmDeadlines = deadlines,
    ) = bindings.play(
        step, policy, seed,
        timer = {
            val timer = checkNotNull(store.current.wait)
            timer.interaction to timer.remainingMs
        },
    ) { episode, world, input ->
        check(episode === pack && world === start)
        val save = store.current
        val timer = checkNotNull(DeadlineTimer.restore(save, store))
        val now = 3_600_000L
        timer.lifecycle(now, emptySet())
        if (input is Input.Choose) {
            timer.choose(now, timer.run, input.option)
        } else {
            check(input == timeout)
            timer.tick(now + checkNotNull(save.wait).remainingMs, timer.run)
        }
        if (store.accepted.singleOrNull() == input) {
            val end = world.copy(status = Status.ENDED, pending = Pending())
            Outcome.Ok(Step(end, emptyList(), Block.Ended, listOf(3)))
        } else {
            Outcome.Err(emptyList())
        }
    }

    @Test fun vmMovesAndCoverageSeparateTimeoutFromManualZeroAndListAnUnvisitedDeadline() {
        val outcomes = WaitCampaign(listOf(sites), deadlines::expiry)
        val keys = pack.interactions.flatMapIndexed { index, question ->
            question.options.indices.map { OptionKey(index, it) }
        }.toSet()
        val sources = List(4) { SourceRef("test", it + 1) }
        val coverage = Coverage(sources, emptySet(), keys, emptySet())
        val campaign = Campaign<World, Input>(1, { run, episode, trace ->
            outcomes.observe(run, episode, trace)
            coverage.record(trace.ops, trace.picks, emptySet())
        }) { _, _, _, policy, rng -> play(Store(), policy, rng) }
        val mix = PolicyMix<Input> { _, _ -> WaitPolicy(40, expiry = deadlines::expiry) }
        val result = campaign.run(200, 31, mix, 2).report
        val report = outcomes.report(result).single()
        check(result.ops.single().stream().toArray().toList() == listOf(0, 2, 3))
        val timed = report.hits.getValue(site)
        check(timed in 1..199 && report.hits.getValue(skip) == 0 && report.missedDeadlines == listOf(1))
        check(result.stops.single() == mapOf(Stop.ENDED to 200))
        check(result.visits.single() == mapOf(OptionKey(0, 0) to 200))
        val reached = coverage.report()
        check(reached.executed == 3 && reached.total == 4 && reached.unreachable.single().lines == 2..2)
        check(!reached.full && reached.options == keys.associateWith { if (it == OptionKey(0, 0)) 200 else 0 })
        println("VmMoves seed=31 runs=200 timeout=$timed manual=${200 - timed} missed=${report.missedDeadlines}")
    }

    @Test fun identicalTimeoutInputsUseTheirOwnEpisodeBindings() {
        val second = Expiry.Deadline(0, null)
        val bindings = listOf(deadlines, VmDeadlines(pack, listOf(second)))
        val outcomes = WaitCampaign<Input>(listOf(sites, setOf(second))) { episode, input ->
            bindings[episode - 1].expiry(input)
        }
        val campaign = Campaign<World, Input>(2, outcomes::observe) { _, episode, _, _, rng ->
            val active = bindings[episode - 1]
            play(Store(), WaitPolicy(100, expiry = active::expiry), rng, active)
        }
        val result = campaign.run(2, 31, threads = 1).report
        val reports = outcomes.report(result)
        check(result.visits == listOf(mapOf(OptionKey(0, 0) to 2), emptyMap()))
        check(reports[0].hits == mapOf(site to 2, skip to 0))
        check(reports[1].hits == mapOf(second to 2))
        check(reports.map { it.missedDeadlines } == listOf(listOf(1), emptyList()))
    }

    @Test fun vmMovesPreservePhysicalIndicesAndKeepTimedSkipsUnkeyed() {
        val rng = Rng(2)
        val pending = Pending(1, attempts = mapOf(1 to Attempt(tried = setOf(0))))
        val open = step.copy(world = start.copy(pending = pending), block = Block.NeedsChoice(1))
        val actions = VmMoves.valid(pack, open, rng)
        check(actions.single().input == Input.Choose(1, 1))
        val active = deadlines.valid(open, rng, 1, 1)
        check(active.drop(1) == actions && active.last().key == OptionKey(1, 1))
        val due = deadlines.valid(open, rng, 1, 0).single()
        check(due == active.first() && due.input == Input.Timeout(1) && due.key == null)
        val optional = step.copy(world = start.copy(pending = Pending(optional = setOf(1))), block = Block.NeedsSend)
        check(deadlines.valid(optional, rng, 1, 1).last().input == Input.Send)
    }

    @Test fun aSavedZeroCannotReopenAClosedOrMismatchedQuestion() {
        val closed = listOf(
            step.copy(world = start.copy(pending = Pending())),
            step.copy(block = Block.NeedsChoice(1)),
            step.copy(block = Block.Ended),
            step.copy(block = Block.Faulted),
            step.copy(world = start.copy(status = Status.ENDED)),
        )
        for (stale in closed) {
            assertThrows(IllegalArgumentException::class.java) { deadlines.valid(stale, Rng(2), 0, 0) }
        }
        for (bad in listOf(Expiry.Deadline(0, 1), Expiry.Deadline(1, 2), Expiry.Deadline(2, null))) {
            assertThrows(IllegalArgumentException::class.java) { VmDeadlines(pack, listOf(site, bad)) }
        }
        assertThrows(IllegalArgumentException::class.java) { VmDeadlines(pack, listOf(skip)).valid(step, Rng(2), 0, 0) }
    }

    @Test fun restoredLastMillisecondStillAllowsManualZeroAndCountsOnlyAcceptedTimeouts() {
        for (percent in listOf(0, 100)) {
            val store = Store()
            val old = checkNotNull(DeadlineTimer.restore(store.current, store))
            old.lifecycle(0, emptySet())
            val run = old.run
            old.lifecycle(24_999, setOf(DeadlinePause.APP))
            check(store.current.wait?.remainingMs == 1L && store.accepted.isEmpty())
            val trace = play(store, percent)
            old.tick(3_600_001, run)
            val chosen = if (percent == 0) manual else timeout
            check(trace.stop == Stop.ENDED && trace.journal == listOf(chosen))
            check(store.accepted == trace.journal && store.current.wait == null)
            check(trace.picks == mapOf(OptionKey(0, 0) to 1))
            val coverage = WaitCoverage(setOf(site), deadlines::expiry)
            coverage.record(trace)
            check(coverage.report()[site] == if (percent == 0) 0 else 1)
        }
    }

    @Test fun refusedExpiryRestoresAtZeroWithoutOfferingAManualAnswerOrDoubleCounting() {
        val store = Store()
        store.refuse = true
        val rejected = play(store, 100)
        check(rejected.stop == Stop.FAULTED && rejected.journal.isEmpty() && rejected.picks.isEmpty())
        check(store.current.wait?.remainingMs == 0L && store.accepted.isEmpty())
        store.refuse = false
        val retried = play(store, 0)
        check(retried.stop == Stop.ENDED && retried.journal == listOf(timeout))
        check(store.accepted == retried.journal && retried.picks == mapOf(OptionKey(0, 0) to 1))
        check(DeadlineTimer.restore(store.current, store) == null)
    }

    @Test fun timeoutToADeadEndRetainsItsJournalSeedAndStopWhileTheNextSeasonFinishes() {
        val outcomes = WaitCampaign(listOf(sites), deadlines::expiry)
        val saved = mutableListOf<FailedRun<Input>>()
        val campaign = Campaign<World, Input>(1, outcomes::observe) { run, _, _, policy, rng ->
            deadlines.play(step, policy, rng, { if (it === step) 0 to 0L else null }) { _, world, input ->
                check(input == timeout)
                if (run == 0) {
                    val stuck = Pending(1, attempts = mapOf(1 to Attempt(tried = setOf(0, 1))))
                    Outcome.Ok(Step(world.copy(pending = stuck), emptyList(), Block.NeedsChoice(1), listOf(4)))
                } else {
                    val end = world.copy(status = Status.ENDED, pending = Pending())
                    Outcome.Ok(Step(end, emptyList(), Block.Ended, listOf(5)))
                }
            }
        }
        val result = campaign.run(2, 31, threads = 2, saveFirst = saved::add).report
        val failure = result.failures.single()
        check(saved.single() == failure && failure.journal == listOf(timeout))
        check(failure.run == 0 && failure.episode == 1 && failure.stop == Stop.SOFT_LOCK)
        check(result.stops.single() == mapOf(Stop.SOFT_LOCK to 1, Stop.ENDED to 1))
        check(result.ops.single().stream().toArray().toList() == listOf(0, 2, 4, 5))
        val error = assertThrows(IllegalStateException::class.java) { outcomes.report(result) }
        check(error.message == "Unfinished runs=1, first SOFT_LOCK in episode 1, run 0, seed ${failure.seed}")
    }

    @Test fun staleOrRejectedTransitionsCannotCreditAnExpiryOrAVisitedOperation() {
        val policy = WaitPolicy(100, expiry = deadlines::expiry)
        val stale = step.copy(visited = listOf(99))
        val copied = stale.copy(world = start.copy())
        for (rejected in listOf(Outcome.Err(emptyList()), Outcome.Ok(stale), Outcome.Ok(copied))) {
            val trace = deadlines.play(step, policy, Rng(1), { 0 to 0L }) { _, _, _ -> rejected }
            check(trace.stop == Stop.FAULTED && trace.world === start)
            check(trace.journal.isEmpty() && trace.picks.isEmpty())
            check(trace.ops.stream().toArray().toList() == listOf(0, 2))
        }
    }

    @Test fun anUntimedStepCanLeadToADeadlineThenReturnItsFinalWorld() {
        val open = Step(start.copy(pending = Pending()), emptyList(), Block.NeedsSend)
        val end = open.world.copy(status = Status.ENDED)
        val policy = WaitPolicy(100, expiry = deadlines::expiry)
        val trace = deadlines.play(open, policy, Rng(1), { if (it === step) 0 to 1L else null }) { _, world, input ->
            when (input) {
                Input.Send -> {
                    check(world === open.world)
                    Outcome.Ok(step)
                }
                timeout -> {
                    check(world === start)
                    Outcome.Ok(Step(end, emptyList(), Block.Ended))
                }
                else -> error("Unexpected move")
            }
        }
        check(trace.stop == Stop.ENDED && trace.world === end && trace.journal == listOf(Input.Send, timeout))
        check(trace.ops.stream().toArray().toList() == listOf(0, 2))
    }

    @Test fun faultsAndBudgetExhaustionRemainUnfinishedEvenAfterAnAcceptedTimeout() {
        val policy = WaitPolicy(100, expiry = deadlines::expiry)
        for (stop in listOf(Stop.FAULTED, Stop.BUDGET)) {
            val trace = deadlines.play(step, policy, Rng(1), { 0 to 0L }, budget = 1) { _, world, _ ->
                val next = if (stop == Stop.BUDGET) {
                    step.copy(world = world.copy(seq = 1))
                } else {
                    step.copy(world = world.copy(status = Status.FAULTED), block = Block.Faulted)
                }
                Outcome.Ok(next)
            }
            check(trace.stop == stop && trace.journal == listOf(timeout))
            val coverage = WaitCoverage(sites, deadlines::expiry)
            coverage.record(trace)
            assertThrows(IllegalStateException::class.java) { coverage.report() }
        }
    }

    private fun elapse(site: Expiry) {
        when (site) {
            is Expiry.Deadline -> {
                val inputs = mutableListOf<Input>()
                val timer = DeadlineTimer(DeadlineState(site.interaction, 25_000, 25_000, null)) { _, input ->
                    inputs.add(input)
                }
                timer.lifecycle(0, emptySet())
                val run = timer.run
                timer.tick(24_999, run)
                check(inputs.isEmpty())
                timer.tick(25_000, run)
                timer.tick(25_001, run)
                check(inputs == listOf(Input.Timeout(site.interaction)))
            }
            is Expiry.Fallback -> {
                val due = 1_000L + site.event
                val photo = WaitingPhoto(WaitingPhoto.MediaOpen(200, due, 100))
                photo.handle(WaitingPhoto.Input.ARRIVE, 0)
                check(Effect.TIMEOUT !in photo.handle(WaitingPhoto.Input.TICK, due - 1))
                check(photo.handle(WaitingPhoto.Input.TICK, due) == listOf(Effect.TIMEOUT, Effect.SHOW_VIEWER))
                check(photo.handle(WaitingPhoto.Input.TICK, due + 100) == listOf(Effect.CONTINUE))
            }
        }
    }
}
