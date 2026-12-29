package studio.panel.round

import org.junit.Test
import kotlin.test.assertEquals

private const val THROUGH = 3
private const val SEEN = "0a"
private const val CHANGED = "0b"

@Suppress("MagicNumber") // Episodes and rows, counted.
class StandInsTest {
    private val wallpaper = StandIn(0, "image", "wall", SEEN)
    private val map = StandIn(1, "image", "lobby-map", SEEN)
    private val voice = StandIn(1, "voice", "first-call", SEEN)
    private val clip = StandIn(THROUGH, "clip", "yard", SEEN)
    private val later = StandIn(THROUGH.inc(), "image", "attic", SEEN)

    private fun list(
        all: List<StandIn>,
        vararg yes: Pair<String, String>,
    ) = StandIns(RoundStory("mini", 1, THROUGH, yes.map { PlaceholderYes(it.first, it.second) }), all)

    @Test
    fun aYesCountsForItsFileOnly() {
        val said = arrayOf(map.asset to SEEN, voice.asset to SEEN)
        val before = list(listOf(map, voice, clip), *said)
        assertEquals(listOf(OwnersWord.YES, OwnersWord.YES, OwnersWord.NOTHING), before.rows.map { it.word })
        assertEquals(listOf(clip), before.open.map { it.standIn })

        val after = list(listOf(map, voice.copy(digest = CHANGED), clip), *said)
        assertEquals(listOf("first-call", "yard"), after.open.map { it.standIn.asset })
        assertEquals(OwnersWord.YES_TO_ANOTHER_FILE, after.open.first().word)
        assertEquals(emptyList(), after.doneWith, "it is still a stand-in")

        val again = list(listOf(voice.copy(digest = CHANGED)), *said, voice.asset to CHANGED)
        assertEquals(emptyList(), again.open, "he looked at the new one and said it once more")
    }

    @Test
    fun thereIsNoYesToAllAndNoneToNothing() {
        assertEquals(2, list(listOf(map, voice), "*" to SEEN, "all" to SEEN).open.size)
        val nothingThere = map.copy(digest = null)
        assertEquals(listOf(nothingThere), list(listOf(nothingThere), map.asset to SEEN).open.map { it.standIn })
    }

    @Test
    fun oneForAnAssetThatIsRealNowIsDoneWith() {
        val list = list(listOf(voice, later), map.asset to SEEN, voice.asset to SEEN, later.asset to SEEN)
        assertEquals(listOf(PlaceholderYes(map.asset, SEEN)), list.doneWith)
        assertEquals(emptyList(), list.open)
    }

    @Test
    fun theyStandInTheOrderInWhichAPlayerMeetsThem() {
        val list = list(listOf(later, voice, map, clip, wallpaper, voice.copy(episode = 2)))
        assertEquals(listOf("wall", "first-call", "lobby-map", "yard"), list.rows.map { it.standIn.asset })
    }

    @Test
    fun aVoiceDoesNotHideAPictureOfTheSameName() {
        val face = voice.copy(kind = "image", digest = CHANGED)
        assertEquals(listOf(face), list(listOf(voice, face), voice.asset to SEEN).open.map { it.standIn })
    }

    @Test
    fun anAssetAfterTheRoundIsNotListed() {
        assertEquals(emptyList(), list(listOf(later)).rows)
        assertEquals(listOf(clip), list(listOf(clip, later)).rows.map { it.standIn })
    }
}
