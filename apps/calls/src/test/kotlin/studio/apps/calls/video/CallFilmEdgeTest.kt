package studio.apps.calls.video

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.media.video.api.ClipRef
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.CallDef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.SysEvent
import studio.script.model.story.CallReel
import studio.script.model.story.CallScript
import studio.script.model.story.VideoCall
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What goes wrong in a real call: hurry, a camera that is switched off and on, a clip that is no clip, a restore. */
@Suppress("MagicNumber") // The rows of small scripts, and milliseconds.
internal class CallFilmEdgeTest {
    private var now = 0L
    private val engine = FakeVideoEngine({ now })
    private val missing = mutableSetOf<String>()
    private val empty = mutableSetOf<String>()
    private val jay = ContactId("jay")
    private val me = ContactId("me")
    private val kind = Op.JumpUnless(checkNotNull(FlagExpr.parse("KIND").getOrNull()), 4)

    /** She speaks twice, he answers, she speaks once more. */
    private val talk = listOf(hers, hers, mine, hers)
    private val waits = face(0, "waits")

    private val hers get() = Op.Say(jay, Body.Text("Can you see me?"))
    private val mine get() = Op.Say(me, Body.Text("I can."))

    @Test
    fun whoeverHurriesWhileSheWaitsSeesTheAnswerAtOnce() {
        val film = film(talk, waits, words(1, "asks"))
        film.reach(0)
        now += 500
        film.reach(1)
        assertEquals("asks 0", film.picture())
    }

    @Test
    fun twoPiecesOfHersHaveNoFaceBetweenThem() {
        val film = film(talk, waits, words(1, "asks"), words(2, "asks-more"))
        film.reach(0)
        film.reach(1)
        now += PIECE_MS - FRAME_MS
        film.reach(2)
        assertEquals("asks 89", film.picture())
        now += FRAME_MS
        assertEquals("asks-more 0", film.picture())
        now += PIECE_MS
        assertEquals("waits 0", film.picture())
    }

    @Test
    fun hisQuickAnswerDoesNotWaitForAPassOfTheFace() {
        val film = film(talk, waits, words(1, "asks"), words(4, "bye"))
        film.reach(0)
        film.reach(1)
        now += PIECE_MS - FRAME_MS
        film.reach(4)
        assertEquals("bye 0", film.picture())
    }

    @Test
    fun theWaitingFaceBringsTheFilmBackAfterAMissingPiece() {
        missing += "asks"
        val film = film(talk, waits, words(1, "asks"), face(3, "hopes"))
        film.reach(0)
        film.reach(1)
        assertNull(film.screen.value)
        film.reach(3)
        assertEquals("hopes 0", film.picture())
    }

    @Test
    fun aCameraThatIsSwitchedOnAgainShowsTheFace() {
        val film = film(talk, waits)
        film.reach(0)
        film.close()
        assertNull(film.screen.value)
        film.reach(0)
        assertEquals("waits 0", film.picture())
    }

    @Test
    fun aNewMoodDoesNotCutHerOff() {
        val fork = listOf(hers, kind, hers, hers)
        val film = film(fork, waits, words(1, "asks"), face(3, "smiles"), face(4, "frowns"))
        film.reach(0)
        film.reach(1)
        now += 1_000
        film.reach(3)
        assertEquals("asks 30", film.picture())
        now += PIECE_MS - 1_000
        assertEquals("smiles 0", film.picture())
    }

    @Test
    fun thePlaceThatIsReachedTwiceIsPlayedOnce() {
        val film = film(talk, waits, words(1, "asks"))
        film.reach(0)
        now += PASS_MS - FRAME_MS
        repeat(2) { film.reach(1) }
        now += FRAME_MS
        assertEquals("asks 0", film.picture())
        now += PIECE_MS
        assertEquals("waits 0", film.picture())
    }

    @Test
    fun aClipWithoutALengthDoesNotStopTheOneBeforeIt() {
        empty += "hopes"
        val film = film(talk, waits, words(1, "asks"), face(3, "hopes"))
        film.reach(0)
        film.reach(1)
        now += 1_000
        assertEquals("asks 30", film.picture())
    }

    @Test
    fun aRestoredCallKnowsTheFaceThatWaits() {
        val film = film(talk, waits, words(1, "asks"), words(4, "bye"))
        film.reach(4)
        now += PIECE_MS
        assertEquals("waits 0", film.picture())
    }

    @Test
    fun aChoiceInTheLastPieceLeavesHerWaitingUntilSheHangsUp() {
        val film = film(listOf(hers, Op.Ask(0)), waits, words(1, "asks"))
        film.reach(0)
        film.reach(1)
        now += PIECE_MS
        assertEquals("waits 0", film.picture())
        (2..4).forEach(film::reach)
        now += PASS_MS * 100
        assertEquals("waits 0", film.picture())
    }

    private fun CallFilm.picture(): String {
        val shown = checkNotNull(screen.value)
        val frame = shown.frame()
        return "${shown.current.value.value} $frame"
    }

    private fun face(
        at: Int,
        clip: String,
    ) = VideoCall.Piece(at, AssetId(clip), loop = true)

    private fun words(
        at: Int,
        clip: String,
    ) = VideoCall.Piece(at, AssetId(clip))

    private fun film(
        said: List<Op>,
        vararg pieces: VideoCall.Piece,
    ): CallFilm {
        val open = Op.Enter(OpContext.InThread(ThreadId("call-jay")))
        val ops = listOf(open) + said + Op.Sys(SysEvent(CallScript.ENDED)) + Op.Lock("", endsEpisode = true)
        val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "One", StoryDate(2030, 1, 1), "A call")
        val video = VideoCall(AssetId("still"), pieces.toList())
        val call = CallScript(CallDef(ThreadId("call-jay"), jay), 0, ops.size - 2, video = video)
        val waiting = pieces.filter { it.loop }.map { it.clip.value }
        return CallFilm(engine, CallReel(EpisodePack(header, ops), call, me)) { id ->
            val frames = if (id.value in waiting) 60 else 90
            ClipRef(id, hasSmall = true, hasLarge = false, if (id.value in empty) 0 else frames, 30)
                .takeUnless { id.value in missing }
        }
    }

    private companion object {
        const val PASS_MS = 2_000L
        const val PIECE_MS = 3_000L
        const val FRAME_MS = 20L
    }
}
