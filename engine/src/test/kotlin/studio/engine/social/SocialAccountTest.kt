package studio.engine.social

import studio.kernel.AssetId
import studio.script.model.story.Account
import studio.script.model.story.SocialTable
import studio.script.model.story.Tally
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class SocialAccountTest {
    private val said = listOf(line(1, day(1, 20), "Home"), line(1, day(2, 9), "Awake", episode = 2))
    private val first =
        SocialTable(
            account =
                listOf(
                    Account(ann, "Late trains", AssetId("face"), listOf(Tally(day(1, 21), 10), Tally(day(1, 23), 12))),
                    Account(bo, "Nobody has heard of him"),
                ),
        )
    private val second =
        SocialTable(account = listOf(Account(ann, "Early trains", followers = listOf(Tally(day(2, 10), 900)))))

    @Test
    fun theNumberOfFollowersIsTheOneOfThisMinute() {
        val counts =
            listOf(day(1, 20), day(1, 21), day(1, 22, 59), day(1, 23), day(2, 9, 59), day(2, 10)).map {
                source(said, it, first, second).account(ann)?.followers
            }
        assertEquals(listOf(null, 10L, 10L, 12L, 12L, 900L), counts)
        assertNull(source(said, null, first).account(ann)?.followers, "without a clock nothing is counted")
    }

    @Test
    fun theLastEpisodeSaysWhatStandsUnderTheName() {
        assertEquals(
            Social.AccountView("Late trains", AssetId("face"), 10),
            source(said.take(1), day(1, 21), first).account(ann),
        )
        assertEquals("Early trains", source(said, day(2, 9), first, second).account(ann)?.about)
    }

    @Test
    fun whoHasSaidNothingYetHasNoPageAndGivesNothingAway() {
        assertNull(source(said, day(2, 9), first).account(bo))
        assertNull(source(emptyList(), day(1, 20), first).account(ann))
        assertNull(source(said, day(2, 9)).account(ann), "without a row there is nothing to say")
    }
}
