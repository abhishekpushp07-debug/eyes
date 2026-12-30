package studio.apps.social.profile

import studio.apps.social.SocialWords
import studio.apps.social.feed.Change
import studio.apps.social.feed.Person
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.Said
import studio.apps.social.feed.SmallPrint
import studio.apps.social.feed.Stamp
import studio.kernel.StoryDate
import studio.script.model.Words
import kotlin.test.Test
import kotlin.test.assertEquals

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
internal class PageRowsTest {
    private val words = SocialWords(Words.of("en"))

    @Test
    fun aDiaryNamesItsMonthsAndDaysAndCountsTheDaysBetween() {
        val posts = listOf(post("e", 14), post("d", 14), post("c", 13), post("b", 9), post("a", 27, month = 2))
        assertEquals(
            listOf("Mar 2030", "14: e d", "13: c", "gap 3", "9: b", "gap 9", "Feb 2030", "27: a"),
            told(posts),
        )
    }

    @Test
    fun aPostWithoutADayHasThatOfTheOneItCameAfter() {
        val lost = post("lost", 1).copy(date = null)
        assertEquals(
            listOf("Mar 2030", "14: b", "gap 1", "12: lost a"),
            told(listOf(post("b", 14), lost, post("a", 12))),
        )
        assertEquals(listOf("Mar 2030", "12: lost a"), told(listOf(lost, post("a", 12))))
        assertEquals(listOf("Mar 2030", "12: a", ": lost"), told(listOf(post("a", 12), lost)), "nothing came before it")
        assertEquals(emptyList(), told(emptyList()))
    }

    @Test
    fun aDayThatStandsInTheWrongPlaceNeitherCountsBackwardsNorRepeatsAKey() {
        val rows = pageRows(listOf(post("c", 9), post("b", 2, month = 4), post("a", 9)))
        assertEquals(0, rows.count { it is PageRow.Gap && it.days < 1 })
        assertEquals(rows.map(PageRow::key).distinct(), rows.map(PageRow::key))
    }

    @Test
    fun followersAreOnlyCountedWhenSomebodyHasCountedThem() {
        val ann = Person("ann", "Ann")
        assertEquals("0 posts", words.counts(About(ann)))
        assertEquals("41 posts · 212 followers", words.counts(About(ann, posts = 41, followers = 212)))
        assertEquals("1 post · 0 followers", words.counts(About(ann, posts = 1, followers = 0)))
    }

    @Test
    fun theShelfSaysWhatHasBecomeOfAThingSince() {
        val print = SmallPrint(gone = Change("00:14", "Today"), kept = true)
        assertEquals("Taken down at 00:14 · Today. Kept", words.spoken(KeptFace("a", Said(""), print)))
        assertEquals("At home. Kept", words.spoken(KeptFace("a", Said("At home."))))
    }

    private fun told(posts: List<DatedPost>): List<String> =
        pageRows(posts).map { row ->
            when (row) {
                is PageRow.Month -> row.label
                is PageRow.Gap -> "gap ${row.days}"
                is PageRow.Day -> row.number + ": " + row.posts.joinToString(" ") { it.id }
            }
        }

    private fun post(
        id: String,
        day: Int,
        month: Int = 3,
    ) = DatedPost(PostFace(id, Stamp("", "10:00"), Person("ann", "Ann"), Said(id)), StoryDate(2030, month, day))
}
