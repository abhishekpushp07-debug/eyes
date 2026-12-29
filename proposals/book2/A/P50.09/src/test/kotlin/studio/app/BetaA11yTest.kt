package studio.app

import java.security.MessageDigest
import java.util.HexFormat
import org.junit.Assert.*
import org.junit.Test
import studio.app.audit.beta.*
import studio.app.audit.beta.Target

private fun hash(label: String) =
    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(label.toByteArray()))
private fun beta(label: String) = Artifact(Variant.BETA, hash(label))
private val target = Target(Snapshot(), beta("build"), mapOf("p" to beta("first"), "q" to beta("second")))
private fun Target.copy(
    snapshot: Snapshot = this.snapshot, build: Artifact = this.build, packs: Map<String, Artifact> = this.packs
) = Target(snapshot, build, packs)
private val site = Check(":ui:phone", "shared", "one", "name")
private val checks = listOf(site, site.copy(module = ":ui:hub"), site.copy(scene = "other"),
    site.copy(node = "two"), site.copy(rule = "focus"))
private val exception = Suppression(site, "Synthetic label pending", 3, 2)
private val samples = listOf(Sample("alpha", "one"), Sample("alpha", "two"), Sample("alpha", "three"),
    Sample("beta", "one"), Sample("beta", "two"), Sample("gamma", "one"))
private val plan = Plan(target, List(6) { hash("episode-$it") }, checks, listOf(exception),
    samples.zip(listOf(1, 2, 8, 2, 3, 1), ::Baseline))
private val good = Receipts(
    Season.entries.map { Run(target, "run${it.ordinal}", it, true, plan.twins.toList()) },
    checks.map { Finding(target, it, it == site) },
    ExceptionFile(target, plan.exceptions),
    samples.zip(listOf(3, 2, 1, 2, 5, 1)) { sample, n -> Trace(target, "run0", sample, List(n) { "step" }) },
    listOf(Cause(target, samples[0], 1, 3, "Two extra focus moves"),
        Cause(target, samples[4], 3, 5, "Another confirmation"))
)
private fun reject(error: String, input: Receipts = good, expected: Plan = plan) {
    val result = compare(expected, input)
    assertNull(result.statement)
    assertTrue("Expected $error in ${result.errors}", error in result.errors)
}
private fun Receipts.changeRun(index: Int, transform: (Run) -> Run) =
    copy(runs = runs.mapIndexed { i, run -> if (index == i) transform(run) else run })

class BetaA11yTest {
    @Test fun matchingExamplesDisplayMedianWorstAndEveryIncrease() {
        assertEquals(17, plan.phase41.sumOf { it.count })
        assertEquals(14, good.traces.sumOf { it.actions.size })
        val expected = """
            Synthetic beta build ${hash("build")}
            Pack p ${hash("first")}
            Pack q ${hash("second")}
            Synthetic seasons 4/4 with six episode hashes each
            Audit of 3 scenes, 4 nodes and 5 checks
            Open exceptions (1)
            Pending :ui:phone/shared/one/name in Book 3 phase 2. Synthetic label pending

            | Kind | Samples | Phase 41 median | Beta median | Phase 41 worst | Beta worst |
            | --- | ---: | ---: | ---: | ---: | ---: |
            | alpha | 3 | 2 | 2 | 8 | 3 |
            | beta | 2 | 2.5 | 3.5 | 3 | 5 |
            | gamma | 1 | 1 | 1 | 1 | 1 |

            - alpha/one rose from 1 to 3. Two extra focus moves
            - beta/two rose from 3 to 5. Another confirmation
        """.trimIndent() + "\n"
        val result = compare(plan, good)
        assertTrue(result.errors.isEmpty())
        assertEquals(expected, result.statement)
        print(result.statement)
    }

    @Test fun reportOrderDoesNotDependOnProducerOrder() {
        val reordered = good.copy(runs = good.runs.reversed(), audit = good.audit.reversed(),
            traces = good.traces.reversed(), causes = good.causes.reversed())
        val changed = plan.copy(audit = checks.reversed(), phase41 = plan.phase41.reversed())
        assertEquals(compare(plan, good).statement, compare(changed, reordered).statement)
    }

    @Test fun requireFourDistinctSuccessfulSeasonRuns() {
        for ((i, run) in good.runs.withIndex()) {
            reject("season coverage", good.copy(runs = good.runs - run))
            reject("duplicate ${run.season}", good.copy(runs = good.runs + run.copy(id = "extra")))
            reject("failed ${run.season}", good.changeRun(i) { it.copy(passed = false) })
        }
        reject("run id", good.changeRun(1) { it.copy(id = "run0") })
        reject("run id", good.changeRun(1) { it.copy(id = "") })
    }

    @Test fun eachOfThe24EpisodeHashesMustMatchItsPositionEvenIfTheEndingMatches() {
        for ((i, run) in good.runs.withIndex()) {
            for (episode in plan.twins.indices) {
                val wrong = plan.twins.toMutableList().apply { this[episode] = hash("different") }
                reject("episode hashes ${run.season}", good.changeRun(i) { it.copy(episodes = wrong) })
            }
            reject("episode hashes ${run.season}", good.changeRun(i) { it.copy(episodes = plan.twins.reversed()) })
            reject("episode hashes ${run.season}", good.changeRun(i) { it.copy(episodes = plan.twins.takeLast(1)) })
        }
        reject("engine twins", expected = plan.copy(twins = plan.twins.drop(1)))
        reject("engine twins", expected = plan.copy(twins = plan.twins.drop(1) + ""))
    }

    @Test fun requireBetaDigestsForBuildAndNamedPacksInTheIndependentPlan() {
        val local = target.build.copy(variant = Variant.LOCAL)
        reject("beta build", expected = plan.copy(target = target.copy(build = local)))
        reject("beta build", expected = plan.copy(target = target.copy(build = beta("b").copy(sha256 = ""))))
        for (bad in listOf(emptyMap(), mapOf("p" to local), mapOf("" to beta("p")),
            mapOf("p" to beta("p").copy(sha256 = "0")))) {
            reject("beta packs", expected = plan.copy(target = target.copy(packs = bad)))
        }
    }

    @Test fun rejectWrongBuildOrNamedPackAndEarlierInvocationAcrossAllSources() {
        val folded = sortedMapOf(String.CASE_INSENSITIVE_ORDER, "P" to beta("first"), "q" to beta("second"))
        for (wrong in listOf(target.copy(snapshot = Snapshot()), target.copy(build = beta("other")),
            target.copy(packs = target.packs - "p"), target.copy(packs = target.packs + ("r" to beta("extra"))),
            target.copy(packs = mapOf("q" to beta("first"), "p" to beta("second"))), target.copy(packs = folded))) {
            for ((i, run) in good.runs.withIndex()) {
                reject("target ${run.season}", good.changeRun(i) { it.copy(target = wrong) })
            }
            reject("audit target", good.copy(audit = good.audit.drop(1) + good.audit.first().copy(target = wrong)))
            reject("exceptions target", good.copy(exceptions = good.exceptions.copy(target = wrong)))
            val trace = good.traces.first().copy(target = wrong)
            reject("trace source ${trace.sample}", good.copy(traces = good.traces.drop(1) + trace))
            val cause = good.causes.first().copy(target = wrong)
            reject("invalid cause ${cause.sample}", good.copy(causes = good.causes.drop(1) + cause))
        }
    }

    @Test fun mutatingASharedPackMapCannotRetagAnEarlierObservation() {
        val shared = target.packs.toMutableMap()
        val first = target.copy(packs = shared)
        shared["p"] = beta("replacement")
        val second = target.copy(packs = shared)
        assertEquals(target.packs, first.packs)
        reject("target SIGHTLESS", good.changeRun(0) { it.copy(target = first) }, plan.copy(target = second))
    }

    @Test fun auditMustBeCompleteIncludingCleanRows() {
        val last = good.audit.last()
        reject("audit coverage", good.copy(audit = good.audit.dropLast(1)))
        reject("duplicate check ${last.check}", good.copy(audit = good.audit + last.copy(violation = true)))
        reject("audit coverage", good.copy(audit = good.audit + last.copy(check = site.copy(node = "new"))))
        for (bad in listOf(emptyList(), checks + site, checks + site.copy(module = ":ui::phone"))) {
            reject("audit manifest", expected = plan.copy(audit = bad))
        }
    }

    @Test fun exemptionsApplyOnlyToTheirExactModuleSceneNodeAndRule() {
        for (other in checks - site) {
            reject("unexcepted $other", good.copy(audit = good.audit.map {
                if (it.check == other) it.copy(violation = true) else it
            }))
        }
    }

    @Test fun staleWithdrawnOrDuplicateExceptionsCannotPass() {
        val clean = good.copy(audit = checks.map { Finding(target, it, false) })
        reject("stale $site", clean)
        reject("exceptions changed", good.copy(exceptions = ExceptionFile(target, emptyList())))
        reject("exceptions changed", expected = plan.copy(exceptions = emptyList()))
        reject("exceptions changed", good.copy(exceptions = ExceptionFile(target, listOf(exception, exception))))
        reject("duplicate suppression", expected = plan.copy(exceptions = listOf(exception, exception)))
        val result = compare(plan.copy(exceptions = emptyList()),
            clean.copy(exceptions = ExceptionFile(target, emptyList())))
        assertFalse(result.statement!!.contains("Pending"))
        assertTrue(result.statement.contains("Open exceptions (0)"))
    }

    @Test fun everySuppressionNeedsAReasonAndAFuturePhase() {
        for (bad in listOf(exception.copy(phase = 0), exception.copy(book = 2), exception.copy(book = 5),
            exception.copy(reason = " "), exception.copy(reason = "line\nforged"))) {
            reject("invalid suppression $site", good.copy(exceptions = ExceptionFile(target, listOf(bad))),
                plan.copy(exceptions = listOf(bad)))
        }
        val next = listOf(exception.copy(book = 4))
        val updated = compare(plan.copy(exceptions = next), good.copy(exceptions = ExceptionFile(target, next)))
        assertTrue(updated.statement!!.contains("Book 4 phase 2"))
    }

    @Test fun sameNumberOfExamplesCannotHideAnOmissionReplacementOrReclassification() {
        val first = good.traces.first()
        val rest = good.traces.drop(1)
        reject("sample coverage", good.copy(traces = rest))
        reject("sample coverage", good.copy(traces = rest + first.copy(sample = Sample("alpha", "new"))))
        reject("sample coverage", good.copy(traces = rest + first.copy(sample = Sample("other", "one"))))
        reject("duplicate trace ${first.sample}", good.copy(traces = good.traces + first))
        reject("duplicate baseline ${first.sample}",
            expected = plan.copy(phase41 = plan.phase41 + plan.phase41.first()))
        reject("sample coverage", good.copy(traces = emptyList()), plan.copy(phase41 = emptyList()))
    }

    @Test fun actionCountsRequireAnAnswerFromTheSightlessRun() {
        val first = good.traces.first()
        val rest = good.traces.drop(1)
        reject("trace source ${first.sample}", good.copy(traces = rest + first.copy(run = "run1")))
        for (actions in listOf(emptyList(), listOf(""), listOf("tap", " "))) {
            reject("empty action ${first.sample}", good.copy(traces = rest + first.copy(actions = actions)))
        }
        for (count in listOf(-1, 0)) {
            reject("baseline sample",
                expected = plan.copy(phase41 = plan.phase41.drop(1) + Baseline(first.sample, count)))
        }
    }

    @Test fun eachIncreaseRequiresItsOwnMatchingCauseEvenWhenTheKindImprovedOverall() {
        for (cause in good.causes) {
            reject("missing cause ${cause.sample}", good.copy(causes = good.causes - cause))
            reject("duplicate cause ${cause.sample}", good.copy(causes = good.causes + cause))
            for (bad in listOf(cause.copy(before = 0), cause.copy(after = 9), cause.copy(reason = ""),
                cause.copy(reason = "row|forged"), cause.copy(reason = "new\u2028line"), cause.copy(reason = "<b>"))) {
                reject("invalid cause ${cause.sample}", good.copy(causes = good.causes - cause + bad))
            }
        }
        val unchanged = Cause(target, samples.last(), 1, 1, "A reason")
        reject("invalid cause ${unchanged.sample}", good.copy(causes = good.causes + unchanged))
    }

    @Test fun mediansHandleLargeCountsWithoutIntOverflow() {
        val old = plan.phase41.map { it.copy(count = Int.MAX_VALUE) }
        val result = compare(plan.copy(phase41 = old), good.copy(causes = emptyList()))
        assertTrue(result.statement!!.contains("| beta | 2 | 2147483647 | 3.5 | 2147483647 | 5 |"))
    }
}
