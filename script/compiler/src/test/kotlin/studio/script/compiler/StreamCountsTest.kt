package studio.script.compiler

import studio.script.model.StreamCount
import studio.script.model.StreamTable
import studio.script.model.story.StoryLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The values of the pack are written here by hand, beside the words they come from. */
@Suppress("MagicNumber")
internal class StreamCountsTest {
    private fun title(
        rows: String,
        script: String = ROOM,
        locale: String = "en",
        files: Map<String, String> = emptyMap(),
    ) = FeedTitle(Evening(script, rows), files = files, locale = locale)

    /** What the phone will say about a broadcast whose notice and one caption read like this. */
    private fun told(
        locale: String,
        notice: String,
        caption: String = "Ines waves.",
        lexicon: String = "",
    ): FeedTitle {
        val rows = "[[stream]]\napp = \"beam\"\nopen = 'event(\"23:10 · Beam\")'\ncaptions = ['event(\"Ines\")']"
        val files = if (lexicon.isEmpty()) emptyMap() else mapOf("lexicon.toml" to lexicon)
        return title(rows, "* 23:10 · Beam · $notice\n* $caption", locale, files)
    }

    private fun FeedTitle.viewers() = stream().counts.mapNotNull { it.viewers }

    private fun FeedTitle.stream() = assertNotNull(StreamTable.TABLE.of(season.episodes.single().pack)).stream.single()

    private fun FeedTitle.count(
        line: Int,
        beat: Int = 1,
        viewers: Long? = null,
        reactions: String? = null,
    ) = StreamCount(stream().open.copy(pc = pc(line)), beat, viewers, reactions)

    private fun faults(row: String) = title("$BLOCK\ncounts = [{ $row }]").faults

    @Test
    fun everyNumberAndEverySymbolStandsWithItsLineAndItsPart() {
        val title = title(BLOCK)
        assertEquals(emptyList(), title.faults)
        assertEquals(
            listOf(
                title.count(3, beat = 3, viewers = 61_204),
                title.count(4, beat = 2, reactions = "🔑🔑 🔥"),
                title.count(4, beat = 3, viewers = 70_000),
                title.count(6, viewers = 90, reactions = "💧"),
                title.count(6, beat = 2, viewers = 12),
            ),
            title.stream().counts,
            "Of two numbers in one part the last one stands, and a line that is no caption says nothing",
        )
    }

    @Test
    fun whatTheWriterCountsHimselfTakesThePlaceOfTheWords() {
        val own = "{ at = 'event(\"Ines holds\")', beat = 2, viewers = 5 }, { at = 'event(\"23:10 · Beam\")' }"
        val title = title("$BLOCK\ncounts = [$own]")
        assertEquals(emptyList(), title.faults)
        val (first, second) = title.stream().counts
        assertEquals(listOf(title.count(4, beat = 2, viewers = 5), title.count(3)), listOf(first, second))
        assertEquals(
            listOf(6, 6),
            title
                .stream()
                .counts
                .drop(2)
                .map { count -> title.line(count.at) },
        )
    }

    @Test
    fun aStoryWithoutTheWordCountsByHand() {
        val script = "* 23:10 · Beam · Ines ist live\n* Ines hält einen Schlüssel hoch · 70.000 schauen zu"
        val block = "[[stream]]\napp = \"beam\"\nopen = 'event(\"23:10 · Beam\")'\ncaptions = ['event(\"Ines hält\")']"
        assertEquals(emptyList(), title(block, script).stream().counts)
        val title = title("$block\ncounts = [{ at = 'event(\"Ines hält\")', beat = 2, viewers = 70000 }]", script)
        assertEquals(emptyList(), title.faults)
        assertEquals(listOf(title.count(3, beat = 2, viewers = 70_000)), title.stream().counts)
    }

    /** Whoever writes in Hindi says it in his own words and may write his own digits. The number on the phone is the same. */
    @Test
    fun aStoryInAnotherLanguageIsCountedInItsOwnWords() {
        val hinglish = listOf("61,204 dekh rahe hain", "61,204 log dekh rahe hain", "61,204 watching")
        for (words in hinglish) {
            assertEquals(
                listOf(61_204L),
                told("hi-Latn-IN", "Ines live hai · $words").viewers(),
                words,
            )
        }
        val hindi = listOf("61,204 देख रहे हैं", "६१,२०४ लोग देख रहे हैं", "६१,२०४ देख रहे हैं")
        for (words in hindi) assertEquals(listOf(61_204L), told("hi", "Ines लाइव है · $words").viewers(), words)
        assertEquals(listOf(1L), told("hi-Latn", "Ines live hai · 1 dekh raha hai").viewers())
        assertEquals(listOf(1L), told("hi", "Ines लाइव है · १ देख रहा है").viewers())
        assertEquals(listOf(120_400L), told("en", "Ines is live · 1,20,400 people watching").viewers())
        val chat = told("hi", "Ines लाइव है", "Ines ने चाबी दिखाई · चैट: \"🔑🔑\"").stream().counts
        assertEquals(listOf("🔑🔑"), chat.map { it.reactions })
        assertEquals(emptyList(), told("en", "Ines is live · 61,204 dekh rahe hain").viewers(), "No word of this title")
    }

    /** The title has its own words for it in lexicon.toml. The phone says them, so the script may say them too. */
    @Test
    fun theTitlesOwnWordForItCounts() {
        val words = "[social.stream.watching]\none = \"1 schaut zu\"\ncount = \"{count} schauen zu\""
        val title = told("de", "Ines ist live · 70.000 schauen zu", "Ines winkt · 1 schaut zu", words)
        assertEquals(listOf(70_000L, 1L), title.viewers())
        assertEquals(emptyList(), title.hints)
    }

    /** Without this he sees a phone on which nobody watches, and nothing says why. */
    @Test
    fun theWriterHearsThatHisNumberIsNotCounted() {
        val hint =
            "e1.bind.toml:3 \"70.000 schauen zu\" on line 3 is no number of viewers for the phone, " +
                "which says \"watching\". " +
                "If so many watch, write counts = [{ at = that line, beat = 2, viewers = 70000 }], " +
                "or your own word as social.stream.watching.count in lexicon.toml"
        assertEquals(listOf(hint), told("de", "Ines ist live", "Ines winkt · 70.000 schauen zu").hints)
        val first = hint.replace("line 3", "line 2").replace("beat = 2", "beat = 3")
        assertEquals(listOf(first), told("de", "Ines ist live · 70.000 schauen zu").hints)
        assertEquals(emptyList(), told("de", "Ines ist live · 21.30 Uhr", "Ines winkt").hints, "a time")
        assertEquals(
            emptyList(),
            told("en", "Room 2 is open", "Ines holds up 3 keys").hints,
            "a number inside a sentence",
        )
        assertEquals(emptyList(), told("en", "Ines is live · 12 watching", "Ines waves · 3 keys").hints, "it has one")
        val own = "* 23:10 · Beam · Ines ist live · 70.000 schauen zu"
        val rows = "[[stream]]\napp = \"beam\"\nopen = 'event(\"23:10 · Beam\")'\n"
        val counts = "counts = [{ at = 'event(\"23:10 · Beam\")', beat = 1, viewers = 70000 }]"
        assertEquals(1, title(rows, own).hints.size)
        assertEquals(emptyList(), title("$rows$counts", own).hints)
        val keys = "captions = ['event(\"Ines\")']\n"
        val two = "$own\n* Ines winkt · 3 Schlüssel"
        assertEquals(emptyList(), title("$rows$keys$counts", two).hints, "he counted on the other line")
    }

    @Test
    fun aNumberThatWouldNeverComeIsRefused() {
        val gone = "e1.bind.toml:5 Line 4 has no part 4. Between its dots it has 3"
        assertEquals(listOf(gone), faults("at = 'event(\"Ines holds\")', beat = 4, viewers = 5"))
        assertEquals(1, faults("at = 'event(\"Ines holds\")', beat = 0, viewers = 5").size)
        assertEquals(1, faults("at = 'event(\"A bell\")', viewers = 5").size, "It stands before the broadcast")
        assertEquals(emptyList(), faults("at = 'message(bruno, \"Is that\")', viewers = 5"))
    }

    /** A title can give its notices a pattern of their own. Then the whole line is one notice and comes at once. */
    @Test
    fun aNoticeHasOnePart() {
        val row = "[[stream]]\napp = \"beam\"\nopen = 'event(\"23:10 · Beam\")'"
        val notice = "* 23:10 · Beam · Bruno is live · 12 watching"
        val title = title(row, notice)
        assertEquals(listOf(title.count(2, viewers = 12)), title.stream().counts)
        val second = "$row\ncounts = [{ at = 'event(\"23:10 · Beam\")', beat = 2, viewers = 5 }]"
        assertEquals(
            listOf("e1.bind.toml:4 Line 2 has no part 2. Between its dots it has 1"),
            title(second, notice).faults,
        )
    }

    @Test
    fun theBlockKeepsItsIdAndAnEveningWithoutABroadcastHasNoTable() {
        assertEquals("harbour", title("$BLOCK\nid = \"harbour\"").stream().id)
        assertNull(
            StreamTable.TABLE.of(
                title("")
                    .season.episodes
                    .single()
                    .pack,
            ),
        )
    }

    private fun FeedTitle.line(at: StoryLine) = (1..9).first { pc(it) == at.pc }

    private companion object {
        const val BLOCK = """[[stream]]
app = "beam"
open = 'event("23:10 · Beam · Ines is live")'
captions = ['event("Ines holds")', 'event("She laughs")']"""
        const val ROOM = """
            * A bell rings below.
            * 23:10 · Beam · Ines is live · 61,204 watching
            * Ines holds up a key · The chat fills with "🔑🔑 🔥" · 70,000 watching now.
            * The quay is empty · 3 watching from a window.
            * She laughs, 80 watching, 90 watching, and the chat says 💧 · 12 watching.
            @ Bruno
            23:12 Bruno: Is that yours?
        """
    }
}
