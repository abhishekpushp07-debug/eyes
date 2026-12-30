package studio.script.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import studio.kernel.EndingId
import studio.kernel.FlagExpr
import studio.script.model.pack.PackReader
import studio.script.model.story.EndingTable
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a table of the whole title may give away, and what the writer is asked about. */
internal class ReleasedEndingsTest {
    private val whole = PracticeTitle.folder

    private fun endings(
        after: Int,
        row: EndingTable.Row,
    ) = EndingTable.TABLE.name to
        EndingTable.TABLE.encode(EndingTable(after, listOf(EndingTable.Ending(EndingId("last"), NAME, listOf(row)))))

    private fun released(
        through: String,
        vararg tables: Pair<String, JsonObject>,
    ) = whole.with(whole.pack.copy(tables = tables.toMap())).releasedThrough(through)

    /** What stands in the file itself, read as the phone reads it. */
    private fun ReleasedTitle.title() =
        checkNotNull(PackReader.readTitle(folder.files.getValue(TITLE_PACK), whole.pack.manifest.id).getOrNull())

    private fun ReleasedTitle.asked() = notes.filter { "rows of" in it && "Left out" !in it }

    /** An ending is told by a flag, by an answer of the first evening, by one of the second, or it always holds. */
    private val rows =
        listOf(
            EndingTable.Row(FlagExpr.parse("LAMP").getOrNull()),
            EndingTable.Row(chose = listOf(EndingTable.Settled(EARLY, NONE, NONE))),
            EndingTable.Row(chose = listOf(EndingTable.Settled(LATE, NONE, NONE))),
            EndingTable.Row(),
        )

    @Test
    fun theEndingsOfTheSeasonAreInNoBuildBeforeItsLastEpisode() {
        for (row in rows) {
            val cut = released(PracticeTitle.FIRST, endings(LATE, row))
            assertFalse(NAME in cut.title().json().toString(), "$row")
            assertNull(EndingTable.TABLE.of(cut.title()))
            assertTrue(cut.notes.first().endsWith(ONE_ROW), cut.notes.first())
            assertEquals(emptyList(), cut.asked())
        }
    }

    @Test
    fun theyStandInTheBuildThatEndsTheSeason() {
        for (row in rows) {
            val table = endings(LATE, row)
            val all = released(PracticeTitle.SECOND, table)
            assertContentEquals(whole.pack.copy(tables = mapOf(table)).encode(), all.folder.files[TITLE_PACK])
            assertEquals(emptyList(), all.notes)
        }
        val early = released(PracticeTitle.FIRST, endings(EARLY, rows.first()), "songs" to SONGS)
        assertEquals(
            NAME,
            EndingTable.TABLE
                .of(early.title())
                ?.endings
                ?.single()
                ?.name,
        )
        assertEquals(
            ONE,
            early
                .title()
                .tables
                .getValue("songs")
                .getValue("rows")
                .let {
                    it as List<*>
                }.size,
            "the others are cut as ever",
        )
        assertEquals(ONE, early.asked().size)
    }

    @Test
    fun endingsOfAnEpisodeThatIsNotWrittenYetGoToo() {
        val cut = released(PracticeTitle.SECOND, endings(UNWRITTEN, rows.first()))
        assertNull(EndingTable.TABLE.of(cut.title()))
        assertTrue(cut.notes.single().endsWith(ONE_ROW), cut.notes.toString())
    }

    @Test
    fun aRowThatTellsNothingOfItsEpisodeIsNeverSilent() {
        val cut =
            released(
                PracticeTitle.FIRST,
                "songs" to SONGS,
                "endings" to JsonObject(endings(LATE, rows.first()).second - "after"),
            )
        val expected =
            listOf("songs" to ONE, "endings" to ONE).map { (table, count) ->
                "Please look: $count rows of $table name no episode, and they are in the build"
            }
        assertEquals(expected, cut.asked())
        assertTrue(cut.notes.first().endsWith(ONE_ROW), cut.notes.first())
    }

    @Test
    fun aSeasonStillToComeWithAsManyEpisodesKeepsThemBack() {
        val table =
            checkNotNull(EndingTable.TABLE.of(released(PracticeTitle.SECOND, endings(LATE, rows.last())).title()))
        assertTrue(table.areReached(kept = listOf(EARLY, LATE), gone = listOf(EARLY)))
        assertFalse(table.areReached(kept = listOf(EARLY, LATE), gone = listOf(EARLY, LATE)))
    }

    @Test
    fun aNameNobodyKnowsAmongTheKnownOnesIsARowToo() {
        val rows = LaterRows(Names(setOf("s1/e01"), setOf("s1/e02")), Names(setOf("nell", "ash"), setOf("porter")))
        val people = listOf("nell", "ash", "vane", "vale").joinToString { "\"$it\": {\"bio\": \"Nobody saw.\"}" }
        val table =
            """{"people": {$people}, "count": 4, "none": [""],
                "seats": {"at": "s1/e01", "row": "One", "room-9": ["He sits there.", "Alone."]}}"""
        assertEquals(UNKNOWN, rows.unsure(Json.parseToJsonElement(table)), "vane, vale and room-9")
    }

    private companion object {
        const val NAME = "The door stays shut"
        const val ONE_ROW = "rows of tables 1"
        const val NONE = 0
        const val ONE = 1
        const val EARLY = 1
        const val LATE = 2
        const val UNWRITTEN = 3
        const val UNKNOWN = 3
        val SONGS =
            Json
                .parseToJsonElement(
                    """{"rows": [{"text": "Who knows?"}, {"text": "Late.", "at": "s1/e02"}]}""",
                ).jsonObject
    }
}
