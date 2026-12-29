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
    fun aCallWithoutFilmHasNothingToMakeReady() {
        val voice = CallReel(pack(), call.copy(video = null), me)
        assertEquals(emptyList(), ops.indices.flatMap(voice::ahead))
        assertEquals(null, voice.at(HELLO))
    }

    private val call get() = CallScript(CallDef(line, jay), CONNECTED, HANGS_UP)

    private fun reel(vararg pieces: VideoCall.Piece) =
        CallReel(pack(), call.copy(video = VideoCall(AssetId("jay-still"), pieces.toList())), me)

    private fun pack(): EpisodePack {
        val header =
            PackHeader(TitleId("sample"), SeasonId("s1"), FIRST, "One", StoryDate(YEAR, FIRST, FIRST), "A call")
        return EpisodePack(header, ops)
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
