package studio.script.model

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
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

/** She asks, he chooses, she answers warmly or coldly, he says one line, she says goodbye. */
internal class CallReelTest {
    private val jay = ContactId("jay")
    private val me = ContactId("me")
    private val line = ThreadId("call-jay")
    private val ops =
        listOf(
            Op.Sys(SysEvent("call.incoming", mapOf("who" to "Jay"))),
            Op.Enter(OpContext.InThread(line)),
            say(jay, "I can see you."),
            say(jay, "Can you see me?"),
            Op.Ask(QUESTION),
            Op.JumpUnless(checkNotNull(FlagExpr.parse("KIND").getOrNull()), COLD),
            say(jay, "Good."),
            Op.Jump(MINE),
            say(jay, "Then look."),
            say(me, "I am looking."),
            say(jay, "Bye."),
            Op.Sys(SysEvent(CallScript.ENDED, mapOf("who" to "Jay", "dur" to "0 min 40 sec"))),
            say(jay, "After the call."),
            Op.Lock("", endsEpisode = true),
        )
    private val face = piece(CONNECTED, "waits", loop = true)
    private val hello = piece(HELLO, "hello")
    private val warm = piece(WARM, "warm")
    private val cold = piece(COLD, "cold")
    private val bye = piece(BYE, "bye")
    private val reel = reel(face, hello, warm, cold, bye, piece(AFTER, "too-late"))

    @Test
    fun everyRoadNamesItsOwnNextPiece() {
        assertEquals(listOf(hello), reel.ahead(CONNECTED))
        assertEquals(listOf(warm, cold), reel.ahead(HELLO))
        assertEquals(listOf(warm, cold), reel.ahead(ASKS))
        assertEquals(listOf(bye), reel.ahead(WARM))
        assertEquals(listOf(bye), reel.ahead(MINE))
        assertEquals(emptyList(), reel.ahead(BYE))
    }

    @Test
    fun aPieceCarriesHerLinesUntilSomebodyElseIsAsked() {
        assertEquals(listOf(HELLO, HELLO_TOO), reel.lines(hello))
        assertEquals(listOf(WARM), reel.lines(warm))
        assertEquals(listOf(COLD), reel.lines(cold))
        assertEquals(listOf(BYE), reel.lines(bye))
    }

    @Test
    fun aPieceEndsWhereTheNextOneBegins() {
        val again = piece(HELLO_TOO, "again")
        val split = reel(hello, again)
        assertEquals(listOf(HELLO), split.lines(hello))
        assertEquals(listOf(HELLO_TOO), split.lines(again))
    }

    @Test
    fun whatFollowsHerWordsByItselfComesBeforeHisTurn() {
        assertEquals(emptyList(), reel.behind(hello))
        assertEquals(emptyList(), reel.behind(warm), "He speaks first")
        val again = piece(HELLO_TOO, "again")
        val hopes = piece(ASKS, "hopes", loop = true)
        val split = reel(hello, again, hopes)
        assertEquals(listOf(again), split.behind(hello))
        assertEquals(listOf(hopes), split.behind(again), "A face may begin with his turn")
    }

    @Test
    fun aRestoredCallKnowsTheFaceThatWaits() {
        assertEquals(List(ops.size) { if (it in CONNECTED..HANGS_UP) face else null }, ops.indices.map(reel::face))
        val smile = piece(WARM, "smiles", loop = true)
        val moods = reel(face, smile)
        assertEquals(listOf(face, smile, face), listOf(ASKS, WARM, COLD).map(moods::face))
        assertEquals(null, moods.face(MINE), "He took one of two roads, and the script cannot say which")
        assertEquals(null, reel(hello).face(BYE))
    }

    @Test
    fun aFaceStandsInFrontOfHisTurnOnEveryRoad() {
        assertEquals(true, reel.isFaced(ASKS))
        assertEquals(false, reel(hello).isFaced(ASKS))
        val warmOnly = reel(piece(WARM, "smiles", loop = true))
        assertEquals(false, warmOnly.isFaced(MINE), "Who chose the other road looks at nobody")
        val both = reel(piece(WARM, "smiles", loop = true), piece(COLD, "frowns", loop = true))
        assertEquals(true, both.isFaced(MINE), "Two faces on two roads are a face on every road")
    }

    @Test
    fun aPieceLosesTheWordsBehindAFork() {
        val told = ops.toMutableList().also { it[ASKS] = say(jay, "Listen.") }
        val split = CallReel(pack(told), call.copy(video = VideoCall(AssetId("jay-still"), listOf(hello, warm))), me)
        assertEquals(listOf(COLD), split.lost(hello), "The warm road has a piece of its own")
        assertEquals(emptyList(), split.lost(warm), "What two roads share belongs to each of them")
        assertEquals(emptyList(), reel(hello).lost(hello), "He has his turn before the fork")
    }

    @Test
    fun theSpokenFilmOfEachRoadIsCounted() {
        val lengths = listOf(HELLO to LONG, WARM to LONG, COLD to SHORT, BYE to SHORT)
        val spoken = lengths.map { (at, ms) -> VideoCall.Piece(at, AssetId("p$at"), lengthMs = ms) }
        val film = reel(face.copy(lengthMs = LONG), *spoken.toTypedArray())
        assertEquals(LONG + SHORT + SHORT..LONG + LONG + SHORT, film.spokenMs())
        assertEquals(NOTHING..NOTHING, reel(face).spokenMs())
    }

    @Test
    fun aJumpBackDoesNotHoldTheFilm() {
        val round = ops.toMutableList().also { it[MINE] = Op.Jump(HELLO) }
        val broken = CallReel(pack(round), call.copy(video = VideoCall(AssetId("jay-still"), listOf(cold))), me)
        assertEquals(listOf(COLD), broken.lines(cold))
        assertEquals(emptyList(), broken.ahead(COLD))
    }

    @Test
    fun aCallWithoutFilmHasNothingToMakeReady() {
        val voice = CallReel(pack(), call.copy(video = null), me)
        assertEquals(emptyList(), ops.indices.flatMap(voice::ahead))
        assertEquals(null, voice.at(HELLO))
    }

    private val call get() = CallScript(CallDef(line, jay), CONNECTED, HANGS_UP)

    private fun reel(vararg pieces: VideoCall.Piece) =
        CallReel(pack(), call.copy(video = VideoCall(AssetId("jay-still"), pieces.toList())), me)

    private fun pack(said: List<Op> = ops): EpisodePack {
        val header =
            PackHeader(TitleId("sample"), SeasonId("s1"), FIRST, "One", StoryDate(YEAR, FIRST, FIRST), "A call")
        return EpisodePack(header, said)
    }

    private fun say(
        who: ContactId,
        text: String,
    ) = Op.Say(who, Body.Text(text))

    private fun piece(
        at: Int,
        clip: String,
        loop: Boolean = false,
    ) = VideoCall.Piece(at, AssetId(clip), loop)

    private companion object {
        const val YEAR = 2030
        const val NOTHING = 0L
        const val SHORT = 2_000L
        const val LONG = 5_000L
        const val QUESTION = 0
        const val FIRST = 1
        const val CONNECTED = 1
        const val HELLO = 2
        const val HELLO_TOO = 3
        const val ASKS = 4
        const val WARM = 6
        const val COLD = 8
        const val MINE = 9
        const val BYE = 10
        const val HANGS_UP = 11
        const val AFTER = 12
    }
}
