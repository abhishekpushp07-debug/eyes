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
    fun aRealOneIsAskedAboutOnlyWhenItIsNoLongerTheFileHeAccepted() {
        val face = clip.copy(asset = "face", real = true)
        val story = RoundStory("mini", 1, THROUGH, listOf(PlaceholderYes(map.asset, SEEN)))

        fun rows(
            thing: StandIn,
            vararg accepted: PlaceholderYes,
        ) = StandIns(story.copy(accepted = accepted.toList()), listOf(thing)).open

        fun yes(digest: String) = PlaceholderYes("face", digest)
        val yes = yes(SEEN)
        assertEquals(emptyList(), rows(face), "nobody has to say yes to every real one")
        assertEquals(listOf(face), StandIns(story, listOf(face, map)).unseen, "but he can ask which have none")
        assertEquals(emptyList(), StandIns(story.copy(accepted = listOf(yes(CHANGED))), listOf(face)).unseen)
        assertEquals(emptyList(), rows(face, yes))
        val exchanged = face.copy(digest = CHANGED)
        assertEquals(listOf(StandInRow(exchanged, OwnersWord.YES_TO_ANOTHER_FILE)), rows(exchanged, yes))
        assertEquals(emptyList(), rows(exchanged, yes, yes(CHANGED)))
        assertEquals(emptyList(), rows(exchanged.copy(episode = THROUGH.inc()), yes), "it comes after the round")
        val stands = exchanged.copy(real = false)
        assertEquals(OwnersWord.NOTHING, rows(stands, yes).single().word, "a yes to the real one is none to a stand-in")
        assertEquals(story.placeholders, StandIns(story, listOf(map.copy(real = true, digest = CHANGED))).doneWith)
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

    /** Every season counts from one. By the number alone the end of the first would come after a round of the second. */
    @Test
    fun anEarlierSeasonIsThereToItsEndAndALaterOneNotAtAll() {
        val next = map.copy(asset = "vault", season = 3)
        val all = listOf(next, clip.copy(season = 2), later.copy(asset = "roof", season = 2), later, wallpaper)
        val rows = StandIns(RoundStory("mini", 2, THROUGH), all).rows
        assertEquals(listOf("wall", "attic", "yard"), rows.map { it.standIn.asset })
    }

    @Test
    fun anAssetAfterTheRoundIsNotListed() {
        assertEquals(emptyList(), list(listOf(later)).rows)
        assertEquals(listOf(clip), list(listOf(clip, later)).rows.map { it.standIn })
    }
}
