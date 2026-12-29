package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@Suppress("MagicNumber")
class SocialTableTest {
    private val noon = StoryInstant(30_000_720)
    private val ann = ContactId("ann")
    private val table =
        SocialTable(
            post = listOf(Post("gate", at(0), listOf(Tally(noon, 12)))),
            story = listOf(Story("sleeve", at(1), watchers = listOf(Watcher(ann, noon + 4)))),
            reel = listOf(Reel("cart", at(2), AssetId("cart-clip"), AssetId("cart-poster"), "The cart rolls past.")),
            comment = listOf(Comment(at(3), on = "gate")),
            account = listOf(Account(ann, "Night desk", followers = listOf(Tally(noon, 90)))),
        )

    private fun at(pc: Int) = StoryLine(SeasonId("winter"), 1, pc)

    @Test
    fun everyKindComesBackEqual() {
        assertEquals(table, SocialTable.TABLE.decode(SocialTable.TABLE.encode(table)))
        assertEquals(Story.ONE_DAY, table.story.single().minutes)
        assertEquals(4, table.rows.size)
    }

    @Test
    fun aDamagedTableIsAbsentAndNotACrash() {
        assertNull(SocialTable.TABLE.decode(JsonObject(mapOf("post" to JsonPrimitive(1)))))
        val raw = SocialTable.TABLE.encode(table).toString()
        val broken = raw.replace("\"count\":12", "\"count\":-1")
        assertNull(SocialTable.TABLE.decode(Json.parseToJsonElement(broken) as JsonObject))
    }

    @Test
    fun aRowThatCannotStandIsRefusedWithAReason() {
        fun refused(row: () -> Any) = assertFailsWith<IllegalArgumentException> { row() }.message
        assertEquals("count cannot be less than 0", refused { Tally(noon, -1) })
        assertEquals(
            "A story stays up for 30 minutes or more, or hardly anybody meets it",
            refused { Story("sleeve", at(1), minutes = 29) },
        )
        assertEquals(30, Story("sleeve", at(1), minutes = 30).minutes)
        assertEquals(
            "words: what somebody reads who cannot see or hear the clip",
            refused { table.reel.single().copy(words = " ") },
        )
    }
}
