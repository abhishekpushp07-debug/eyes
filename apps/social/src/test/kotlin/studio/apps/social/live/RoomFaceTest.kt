package studio.apps.social.live

import kotlinx.collections.immutable.persistentListOf
import studio.apps.social.ENGLISH
import studio.apps.social.HINDI
import studio.apps.social.SocialWords
import studio.script.model.Words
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

    @Test
    fun aRoomWithoutANumberNamesNone() {
        assertEquals("Live · 214 watching", words.live(RoomState.Live(214)))
        assertEquals("Live · 1 watching", words.live(RoomState.Live(1)))
        assertEquals("Live", words.live(RoomState.Live()))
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
