package studio.apps.social.live

import kotlinx.collections.immutable.persistentListOf
import studio.apps.social.ENGLISH
import studio.apps.social.HINDI
import studio.apps.social.SocialWords
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.script.model.words.P63Words
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber")
internal class RoomFaceTest {
    private val words = SocialWords(Words.of(ENGLISH))

    @Test
    fun signsAreCountedInTheOrderInWhichTheyCame() {
        assertEquals(listOf(Cheer("👏", 5), Cheer("🔑", 1)), RoomSamples.live.cheers())
        assertEquals(listOf(Cheer("👍🏽", 2), Cheer("👍", 1)), cheers("👍🏽 👍🏽👍"))
        assertEquals(emptyList(), cheers(""))
    }

    /** Whoever only hears the phone hears a sentence, also when only one person threw it. */
    @Test
    fun oneSignIsSaidAsOne() {
        val said = { language: String -> listOf(1, 5).map { SocialWords(Words.of(language)).spoken(Cheer("🔑", it)) } }
        assertEquals(listOf("🔑 once", "5 times 🔑"), said(ENGLISH))
        assertEquals(listOf("🔑 एक बार", "🔑 5 बार"), said(HINDI))
        assertEquals(listOf("🔑 ek baar", "🔑 5 baar"), said("hi-Latn"))
    }

    @Test
    fun aRoomWithoutANumberNamesNone() {
        assertEquals("Live · 214 watching", words.live(RoomState.Live(214)))
        assertEquals("Live · 1 watching", words.live(RoomState.Live(1)))
        assertEquals("Live", words.live(RoomState.Live()))
    }

    /** The script says 61,204, so the head of the room may not say 61204. In India a lakh is 1,00,000. */
    @Test
    fun aLongNumberIsPartedAsItsLanguageDoes() {
        val live = { language: String, viewers: Long ->
            SocialWords(Words.of(language)).live(RoomState.Live(viewers))
        }
        val india = listOf("0", "999", "1,204", "61,204", "1,00,000", "12,34,567", "1,23,45,678")
        val west = listOf("0", "999", "1,204", "61,204", "100,000", "1,234,567", "12,345,678")
        val counts = listOf(0L, 999, 1_204, 61_204, 100_000, 1_234_567, 12_345_678)
        assertEquals(west.map { "Live · $it watching" }, counts.map { live(ENGLISH, it) })
        assertEquals(india.map { "लाइव · $it देख रहे हैं" }, counts.map { live(HINDI, it) })
        assertEquals(india.map { "Live · $it dekh rahe hain" }, counts.map { live("hi-Latn", it) })
    }

    /** The writer gives one number as his people write it. Whatever he writes there, the player reads a number. */
    @Test
    fun theTitleSaysHowItsNumbersAreParted() {
        val live = { example: String ->
            val own = Lexicon.layered(Words.of(ENGLISH), Lexicon(mapOf(P63Words.NUMBER to example)))
            SocialWords(own).live(RoomState.Live(1_070_000))
        }
        assertEquals("Live · 1.070.000 watching", live("1.234.567"))
        assertEquals("Live · 1,070,000 watching", live("1,234"))
        for (none in listOf("1234567", "1,,234", ",", "")) assertEquals("Live · 1070000 watching", live(none), none)
    }

    @Test
    fun whatIsSeenIsTheNewestBeatAndThenTheEnd() {
        assertEquals("“I never said that he was here.”", words.seen(RoomSamples.live))
        assertEquals("", words.seen(RoomSamples.live.copy(state = RoomState.Live(214))))
        assertEquals("Ann ended this at 23:40. It was not saved.", words.seen(RoomSamples.ended))
    }

    @Test
    fun theHeadingTellsOnlyTheNewestOfWhatIsWritten() {
        assertEquals("In the room. Ben, 23:33. I know that ring", words.newest(RoomSamples.said))
        assertEquals("In the room", words.newest(persistentListOf()))
        assertEquals("रूम में", SocialWords(Words.of(HINDI)).newest(persistentListOf()))
    }

    private fun RoomFace.cheers() = (state as RoomState.Live).cheers
}
