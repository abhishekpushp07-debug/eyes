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
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.sim.Campaign
import studio.sim.Coverage
import studio.sim.FailedRun
import studio.sim.OptionKey
import studio.sim.Policy
import studio.sim.PolicyMix
import studio.sim.Stop
import studio.sim.VmMoves
import studio.sim.WaitPolicyTest
import studio.sim.policy.Expiry
import studio.sim.policy.VmDeadlines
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
        val reached = coverage.report()
        check(reached.total == 4 && reached.executed == 3 && reached.unreachable.single().lines == 2..2)
        check(reached.options.size == 4 && reached.options.getValue(OptionKey(0, 0)) == 200)
        println("Vm.run/apply seed=31 runs=200 timeouts=${waitsBySite.hits} missed=${waitsBySite.missedDeadlines}")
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
        val episode = EpisodePack(listOf(question), ops = listOf(Op.Ask(0)), direction = mapOf("choice.0" to binding(0)))
        val active = VmDeadlines(episode)
        val trace = active.play(clean, WaitPolicy(100, expiry = active::expiry), Rng(1), timer = { 0 to 1L })
        check(trace.stop == Stop.FAULTED && trace.world.status == Status.FAULTED)
        check(trace.journal == listOf(timeout) && trace.world.lastGood?.pending?.interaction == 0)
        val waits = WaitCoverage(active.domain, active::expiry)
        waits.record(trace)
        assertThrows(IllegalStateException::class.java) { waits.report() }
    }

    private val before = StoryInstant(100)
    private data class SavedStep(val save: DeadlineSave, val step: Step, val accepted: Input? = null)

    /** One blocking Ask per run. Only this in-module fixture accesses the director and World.clock. */
    private inner class VmStore(val episode: EpisodePack) : DeadlineStore {
        val active = VmDeadlines(episode)
        var saved = open()
            private set
        override val current get() = saved.save
        var refuse = false
        var staged = 0
            private set

        private fun open(): SavedStep {
            val first = Vm.run(episode, clean.copy(clock = before))
            val index = (first.block as Block.NeedsChoice).interaction
            val profile = DeadlineProfile { error("Explicit seconds bypass the curve") }
            val wait = profile.bind(index, before, closes, seconds = active.boundSeconds(index))
            return SavedStep(DeadlineSave(1, 0, wait), first)
        }

        override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
            if (expected != current) return false
            check(next.occurrence == expected.occurrence && next.revision == expected.revision + 1)
            val wait = checkNotNull(expected.wait)
            if (input == null) {
                check(at == null && next.wait != null && next.wait.remainingMs <= wait.remainingMs)
                saved = saved.copy(save = next)
                return true
            }
            check(next.wait == null && saved.accepted == null)
            check((input is Input.Timeout) == (wait.remainingMs == 0L))
            check(at == wait.closesAt.takeIf { input is Input.Timeout })
            val world = saved.step.world
            val timed = if (at == null) world else world.copy(clock = at)
            val candidate = Vm.apply(episode, timed, input).getOrNull() ?: return false
            staged++
            if (refuse) return false
            saved = SavedStep(next, candidate, input)
            return true
        }

        fun play(policy: Policy<Input>, rng: Rng) = active.play(
            saved.step, policy, rng,
            timer = { checkNotNull(current.wait).run { interaction to remainingMs } },
        ) { pack, world, input ->
            check(pack === episode && world === saved.step.world)
            val wait = checkNotNull(current.wait)
            val timer = checkNotNull(DeadlineTimer.restore(current, this))
            val now = 3_600_000L
            timer.lifecycle(now, emptySet()) // A restored zero dispatches here.
            when (input) {
                is Input.Choose -> timer.choose(now, timer.run, input.option)
                is Input.Timeout -> if (wait.remainingMs > 0) timer.tick(now + wait.remainingMs, timer.run)
                else -> error("Unexpected move")
            }
            if (saved.accepted == input) Outcome.Ok(saved.step) else Outcome.Err(emptyList())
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
            check(trace.journal == twin.journal && trace.journal.single() == store.saved.accepted)
            check(trace.picks == twin.picks && trace.ops == twin.ops && trace.counts == twin.counts)
            check(trace.world === store.saved.step.world && store.current.wait == null && store.staged == 1)
            check(trace.world.clock == if (store.saved.accepted == timeout) closes else before)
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
            check(retry.stop == Stop.ENDED && retry.journal == listOf(timeout) && store.saved.accepted == timeout)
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
        check(store.current.wait?.remainingMs == 1L && store.saved.accepted == null)
        val retry = store.play(ordinary, Rng(8))
        check(retry.stop == Stop.ENDED && retry.journal == listOf(manual) && retry.world.clock == before)
        check(retry.world.flags == setOf(marked) && retry.picks == mapOf(OptionKey(0, 0) to 1))
        check(store.current.wait == null && store.saved.accepted == manual && store.staged == 2)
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
