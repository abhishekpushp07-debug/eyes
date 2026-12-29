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
}
