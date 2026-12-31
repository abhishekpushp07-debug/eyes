package studio.engine.social

import studio.engine.world.PlayerPin
import studio.kernel.StoryInstant
import studio.script.model.story.Comment
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.Watcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Posted at 22.10 for ten hours: there last night, gone at 08.10. */
@Suppress("MagicNumber")
class StoryLifeTest {
    private val table =
        SocialTable(story = listOf(Story("sleeve", pc(0), minutes = 600), Story("lamp", pc(1), minutes = 30)))
    private val sleeve = line(1, day(1, 22, 10), "Look at this sleeve")
    private val lamp = line(2, day(1, 22, 10), "And the lamp")

    private fun ring(
        minute: StoryInstant?,
        kept: Set<PlayerPin> = emptySet(),
    ) = source(listOf(sleeve), minute, table, kept = kept).feed()

    @Test
    fun itIsThereOneMinuteBeforeItsEndAndGoneAtIt() {
        assertEquals(1, ring(day(2, 8, 9)).stories.single().left)
        assertTrue(ring(day(2, 8, 9)).stories.single().up)
        assertFalse(ring(day(2, 8, 10)).stories.single().up)
        assertEquals(day(2, 8, 10), ring(day(2, 8, 10)).stories.single().endsAt)
    }

    @Test
    fun theEmptyRingStandsForOneStoryDay() {
        assertEquals(1, ring(day(3, 8, 9)).stories.size)
        assertTrue(ring(day(3, 8, 10)).stories.isEmpty())
    }

    @Test
    fun anEmptyRingHoldsNoWordThatCouldBeReadAloud() {
        assertFalse("Look at" in ring(day(2, 8, 10)).toString())
        assertTrue("Look at" in ring(day(2, 8, 9)).toString())
    }

    @Test
    fun anEmptyRingNamesNobodyWhoWatchedOrAnswered() {
        val row = Story("sleeve", pc(0), minutes = 600, watchers = listOf(Watcher(bo, day(1, 23))))
        val social = SocialTable(story = listOf(row), comment = listOf(Comment(pc(1), "sleeve")))
        val lines = listOf(sleeve, line(2, day(1, 23, 5), "Whose is it?", bo))
        val up = source(lines, day(2, 8, 9), social).feed().stories.single()
        assertEquals(listOf(bo) to listOf("Whose is it?"), up.watchers.map { it.who } to up.comments.map { it.words })
        val empty = source(lines, day(2, 8, 10), social).feed().stories.single()
        assertEquals(emptyList(), empty.watchers + empty.comments)
    }

    @Test
    fun itEndsInTheNextEpisodeBeforeThatEpisodeSaysAnything() =
        assertFalse(
            source(listOf(sleeve), day(2, 9), table, SocialTable())
                .feed()
                .stories
                .single()
                .up,
        )

    @Test
    fun whatThePlayerKeptOutlivesItsRing() {
        val kept = ring(day(9, 12), setOf(sleeve.place)).kept.single()
        assertEquals("Look at this sleeve", kept.words)
        assertFalse((kept as Social.StoryView).up)
        assertTrue(ring(day(9, 12)).kept.isEmpty())
        assertTrue(ring(day(9, 12), setOf(sleeve.place)).stories.isEmpty(), "it stands nowhere else in the world")
    }

    @Test
    fun theOneThatIsAboutToGoStandsFirstAndTheEmptyOnesLast() {
        fun order(
            minute: StoryInstant,
            vararg lines: FeedLine = arrayOf(sleeve, lamp),
        ) = source(lines.toList(), minute, table).feed().stories.map { it.id }
        assertEquals(listOf("lamp", "sleeve"), order(day(1, 22, 39)))
        assertEquals(listOf("sleeve", "lamp"), order(day(1, 22, 40)))
        assertEquals(
            listOf("sleeve", "lamp"),
            order(day(2, 8, 10), lamp, sleeve),
            "the one that has just gone out first",
        )
    }

    @Test
    fun withoutAMinuteNothingEnds() {
        assertEquals(600, ring(null).stories.single().left)
        val undated = source(listOf(line(1, null, "When?")), day(9, 12), table).feed().stories.single()
        assertEquals(600, undated.left)
        val seen = SocialTable(story = listOf(Story("sleeve", pc(0), 600, listOf(Watcher(bo, day(1, 23))))))
        val watched =
            source(listOf(sleeve), null, seen)
                .feed()
                .stories
                .single()
                .watchers
        assertEquals(emptyList(), watched.toList(), "nobody knows yet whether Bo has looked")
    }

    @Test
    fun aClockSetBackShowsWhatWasUpAtThatMinuteAndNeverMoreThanAWholeLife() {
        assertTrue(ring(day(2, 7)).stories.single().up)
        assertEquals(600, ring(day(1, 20)).stories.single().left)
    }
}
