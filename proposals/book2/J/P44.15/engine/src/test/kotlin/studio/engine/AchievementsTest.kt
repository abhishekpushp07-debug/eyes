package studio.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.engine.query.HelpStats
import studio.engine.query.earnedFirstUses
import studio.script.model.Skill
import studio.script.model.guidance.Interaction

class AchievementsTest {
    private val stats = HelpStats(1)
    private val visit = HelpStats.Visit(2, 1)
    private val shown = Interaction(Interaction.Kind.Clock, staging = setOf(Interaction.Stage.Deadline))
    private val offers = mapOf(visit to shown)
    private val rules = mapOf("a" to Skill.Clock, "b" to Skill.Deadline, "c" to Skill.Search)
    private val prior = setOf("prior")

    @Test fun seeingAndAcceptingHelpAreNotAnswers() {
        check(stats.open(visit, 4))
        check(stats.accept(visit, 0, HelpStats.Kind.Options))
        check(!stats.answer(visit.copy(occurrence = 2), 5, 0, true, false))
        assertEquals(prior, earnedFirstUses(1, rules, offers, stats, prior))
    }

    @Test fun primaryAndSecondarySkillsAreEarnedOnce() {
        check(stats.open(visit, 4))
        check(stats.answer(visit, 5, 1, false, false))
        val before = stats.questions()
        val earned = earnedFirstUses(1, rules, offers, stats, prior)
        assertEquals(prior + setOf("a", "b"), earned)
        assertEquals(earned, earnedFirstUses(1, rules, offers, stats, earned))
        assertEquals(before, stats.questions())
    }

    @Test fun anotherOccurrenceOrEpisodeCannotClaimAnAnswer() {
        check(stats.open(visit, 4))
        check(stats.answer(visit, 5, 0, false, false))
        val newer = mapOf(visit.copy(occurrence = 2) to shown)
        assertEquals(prior, earnedFirstUses(1, rules, newer, stats, prior))
        assertEquals(prior, earnedFirstUses(2, rules, offers, stats, prior))
    }

    @Test fun unboundCallCannotBorrowTheSameVisitFromABoundRun() {
        val other = HelpStats(1, HelpStats.Run())
        check(other.open(visit, 4) && other.answer(visit, 5, 0, false, false))
        assertEquals(prior, earnedFirstUses(1, rules, offers, other, prior))
    }

    @Test fun anOpenVisitDefersEarlierAnswersUntilTheReplayIsComplete() {
        check(stats.open(visit, 4) && stats.answer(visit, 5, 0, false, false))
        check(stats.open(visit.copy(occurrence = 2), 6))
        assertEquals(prior, earnedFirstUses(1, rules, offers, stats, prior))
    }

    @Test fun onlyTheMatchingRunAndOrderCanEarn() {
        val run = HelpStats.Run()
        val live = HelpStats(1, run)
        val next = visit.copy(occurrence = 2)
        check(live.open(visit, 4) && live.answer(visit, 5, 0, false, false))
        check(live.open(next, 6) && live.answer(next, 7, 0, false, false))
        val order = listOf(visit, next)
        val both = offers + (next to Interaction(Interaction.Kind.Search))
        assertEquals(prior, earnedFirstUses(1, rules, both, live, prior, HelpStats.Run(), order))
        assertEquals(prior, earnedFirstUses(1, rules, both, live, prior, run, order.reversed()))
        assertEquals(prior, earnedFirstUses(1, rules, both, live, prior, run, listOf(visit)))
        assertEquals(prior, earnedFirstUses(1, rules, offers, live, prior, run, order))
        val earned = earnedFirstUses(1, rules, both, live, prior, run, order)
        assertEquals(prior + setOf("a", "b", "c"), earned)
        assertEquals(earned, earnedFirstUses(1, rules, both, live, earned, run, order))
    }

    @Test fun replacementDuringRuleIterationCannotPublishThePreviousAnswers() {
        val run = HelpStats.Run()
        val live = HelpStats(1, run)
        val pending = visit.copy(occurrence = 2)
        check(live.open(visit, 4) && live.answer(visit, 5, 0, false, false))
        lateinit var successor: HelpStats
        val delayed = object : Map<String, Skill> by rules {
            override val entries: Set<Map.Entry<String, Skill>>
                get() {
                    check(live.open(pending, 6))
                    successor = checkNotNull(live.replace(run, pending))
                    return rules.entries
                }
        }
        val order = listOf(visit)
        assertEquals(prior, earnedFirstUses(1, delayed, offers, live, prior, run, order))
        assertEquals(prior, earnedFirstUses(1, rules, offers, live, prior, run, order))
        check(successor.answer(pending, 7, 0, false, false))
        val both = offers + (pending to shown)
        assertEquals(prior + setOf("a", "b"),
            earnedFirstUses(1, rules, both, successor, prior, run, order + pending))
    }
}
