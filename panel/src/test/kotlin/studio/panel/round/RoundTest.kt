package studio.panel.round

import org.junit.Test
import studio.panel.PanelLanguage
import kotlin.test.assertEquals
import kotlin.test.assertIs

private val FIRST_ROUND =
    """
    {
        "round": 1,
        "story": {
            "title": "mini",
            "season": 1,
            "through": 3,
            "placeholders": [
                {
                    "asset": "lobby-map",
                    "digest": "${"0a".repeat(Int.SIZE_BITS)}"
                }
            ]
        },
        "days": {
            "first": "2027-01-10",
            "last": "2027-01-24"
        },
        "people": {
            "most": 12,
            "languages": [
                "hinglish",
                "english"
            ],
            "finishFirst": 12,
            "finishLast": 6
        }
    }
    """.trimIndent()

private val SECOND_ROUND =
    FIRST_ROUND.replace("\"round\": 1,", "\"round\": 2,\n    \"after\": 1,").replace("\"through\": 3", "\"through\": 6")

/** What is wrong in the file, and the field that has to be named: `old text -> new text -> field`. */
private val BROKEN =
    """
    "round": 1 -> "round": 0 -> round
    "round": 1 -> "round": "1" -> round
    "season": 1 -> "seasons": 1 -> seasons
    "season": 1, ->  -> season
    "title": "mini" -> "title": "Mini!" -> title
    "through": 3 -> "through": 0 -> through
    "through": 3 -> "through": 3, "through": 6 -> through
    "last": "2027-01-24" -> "last": "2027-01-09" -> last
    "first": "2027-01-10" -> "first": "2027-02-30" -> first
    "most": 12 -> "most": 100 -> most
    "finishFirst": 12 -> "finishFirst": 13 -> finishFirst
    "finishLast": 6 -> "finishLast": 6.5 -> finishLast
    "finishFirst": 12 -> "finishFirst": 5 -> finishLast
    "english" -> "latin" -> languages
    "english" -> "hinglish" -> languages
    0a0a -> 0A0A -> digest
    "through": 3 -> "through": 3, "accepted": ["lobby-map"] -> accepted
    "through": 3 -> "through": 3, "accepted": [{"asset": "wall", "digest": "0b"}] -> digest
    "lobby-map" -> "" -> asset
    "round": 1 -> "round": 1, "after": 1 -> after
    "round": 1 -> "round": 2 -> after
    { -> [ -> round.json
    """.trimIndent().lines()

class RoundTest {
    private fun whole(
        text: String,
        earlier: Round? = null,
    ) = assertIs<RoundReading.Whole>(Round.read(text, earlier), "${Round.read(text, earlier)}").round

    private fun refused(
        text: String,
        earlier: Round? = null,
    ) = assertIs<RoundReading.Refused>(Round.read(text, earlier), text).field

    @Test
    fun readAndWrittenAgainItIsTheSame() {
        val round = whole(FIRST_ROUND)
        assertEquals(FIRST_ROUND, round.text())
        assertEquals(round, whole(round.text()))
        assertEquals(
            "lobby-map",
            round.story.placeholders
                .single()
                .asset,
        )
        assertEquals(listOf(PanelLanguage.HINGLISH, PanelLanguage.ENGLISH), round.people.languages)
        assertEquals(SECOND_ROUND, whole(SECOND_ROUND, round).text())
        val accepted = round.copy(story = round.story.copy(accepted = round.story.placeholders))
        assertEquals(accepted, whole(accepted.text()))
    }

    @Test
    fun everyBrokenFileIsRefusedWithItsField() {
        for (row in BROKEN) {
            val (old, new, field) = row.split(" -> ")
            assertEquals(field, refused(FIRST_ROUND.replaceFirst(old, new)), row)
        }
    }

    @Test
    fun aRoundOfOneDayIsWholeAndOneWithoutALanguageIsNot() {
        val day = whole(FIRST_ROUND.replace("2027-01-24", "2027-01-10")).days
        assertEquals(day.first, day.last)
        val languages = FIRST_ROUND.substringAfter("\"languages\": [").substringBefore("]")
        assertEquals("languages", refused(FIRST_ROUND.replace(languages, "")))
    }

    @Test
    fun aPlaceholderHasOneAssetAndOneDigest() {
        val row = FIRST_ROUND.substringAfter("\"placeholders\": [").substringBefore("]")
        val two = FIRST_ROUND.replace(row, row.trimEnd() + "," + row.replace("lobby-map", "gate"))
        assertEquals(listOf("lobby-map", "gate"), whole(two).story.placeholders.map { it.asset })
        val digest = "\"digest\": \"${"0b".repeat(Int.SIZE_BITS)}\","
        for (text in listOf(FIRST_ROUND, two)) {
            assertEquals("asset", refused(text.replaceFirst("\"asset\"", "\"asset\": \"gate\", \"asset\"")))
            assertEquals("digest", refused(text.replaceFirst("\"digest\"", "$digest \"digest\"")))
        }
    }

    @Test
    fun aLaterRoundDoesNotBeginBeforeTheOneItFollows() {
        val first = whole(FIRST_ROUND)
        assertEquals(first.days.first, whole(SECOND_ROUND, first).days.first, "on the same day it may")
        assertEquals("first", refused(SECOND_ROUND.replace("2027-01-10", "2027-01-09"), first))
    }

    @Test
    fun aRoundFollowsTheOneItNamesAndNoOther() {
        val third = SECOND_ROUND.replace("\"round\": 2", "\"round\": 3").replace("\"after\": 1", "\"after\": 2")
        val first = whole(FIRST_ROUND)
        assertEquals("after", refused(third, first))
        whole(third, whole(SECOND_ROUND, first))
    }

    @Test
    fun aLaterRoundDoesNotEndBeforeTheOneItFollows() {
        val first = whole(FIRST_ROUND)
        assertEquals("through", refused(SECOND_ROUND.replace("\"through\": 6", "\"through\": 2"), first))
        assertEquals(
            first.story.through,
            whole(SECOND_ROUND.replace("\"through\": 6", "\"through\": 3"), first).story.through,
        )
        assertEquals("after", refused(SECOND_ROUND))
        assertEquals("after", refused(SECOND_ROUND.replace("\"after\": 1", "\"after\": 2"), first))
        assertEquals("title", refused(SECOND_ROUND.replace("mini", "harbour"), first))
        assertEquals("season", refused(SECOND_ROUND.replace("\"season\": 1", "\"season\": 2"), first))
    }
}
