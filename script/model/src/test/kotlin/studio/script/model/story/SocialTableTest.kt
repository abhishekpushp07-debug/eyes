package studio.script.model.story

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class SocialTableTest {
    private val noon = StoryInstant(30_000_720)
    private val ann = ContactId("ann")
    private val said = Op.Say(ann, Body.Text("Closing shift"), noon)
    private val ops = listOf(said, said, said, said, Op.Hold(1))
    private val table =
        SocialTable(
            posts = listOf(Post("gate", 0, listOf(Tally(noon, 12)))),
            stories = listOf(Story("sleeve", 1, watchers = listOf(Watcher(ann, noon + 4)))),
            reels = listOf(Reel("cart", 2, AssetId("cart-clip"), AssetId("cart-poster"), "The cart rolls past.")),
            comments = listOf(Comment("first", 3, on = "gate")),
            accounts = listOf(Account(ann, "Night desk", followers = listOf(Tally(noon, 90)))),
        )

    @Test
    fun theFourKindsComeBackEqual() {
        assertEquals(table, SocialTable.TABLE.decode(SocialTable.TABLE.encode(table)))
        assertEquals(Story.ONE_DAY, table.stories.single().minutes)
        assertTrue(table.problems(ops).isEmpty())
    }

    @Test
    fun aStoryMayBeUpForOneMinute() =
        assertTrue(table.copy(stories = listOf(Story("sleeve", 1, minutes = 1))).problems(ops).isEmpty())

    @Test
    fun aDamagedTableIsAProblemAndNotACrash() {
        assertNull(SocialTable.TABLE.decode(JsonObject(mapOf("posts" to JsonPrimitive(1)))))
    }

    @Test
    fun everyRowThatCannotStandIsRefusedOnItsOwn() {
        fun only(changed: SocialTable) = changed.problems(ops).single().message
        assertTrue("called 'gate'" in only(table.copy(stories = listOf(Story("gate", 1)))))
        assertTrue("name line 0" in only(table.copy(stories = listOf(Story("sleeve", 0)))))
        assertTrue("not at line 4" in only(table.copy(stories = listOf(Story("sleeve", 4)))))
        assertTrue("not at line 9" in only(table.copy(stories = listOf(Story("sleeve", 9)))))
        assertTrue("unknown 'nowhere'" in only(table.copy(comments = listOf(Comment("first", 3, on = "nowhere")))))
        assertTrue("last a minute" in only(table.copy(stories = listOf(Story("sleeve", 1, minutes = 0)))))
        assertTrue("needs its words" in only(table.copy(reels = listOf(table.reels.single().copy(words = " ")))))
    }

    @Test
    fun aCommentMayStandUnderAPostOfYesterday() {
        val late = SocialTable(comments = listOf(Comment("late", 0, on = "gate")))
        assertTrue(late.problems(ops, earlier = table.hosts).isEmpty())
        assertEquals(1, late.problems(ops, earlier = setOf("sleeve")).size)
    }

    @Test
    fun aLineFromBeforeTheEpisodeIsNotLookedForInTheScript() =
        assertTrue(SocialTable(posts = listOf(Post("old", -3))).problems(ops).isEmpty())
}
