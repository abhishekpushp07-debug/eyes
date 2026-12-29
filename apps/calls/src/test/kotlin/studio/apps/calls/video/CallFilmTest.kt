package studio.apps.calls.video

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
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
import kotlin.test.assertSame

/** She asks, he chooses, she answers in one of two ways. Her face waits in passes of two seconds. */
internal class CallFilmTest {
    private var now = START
    private val engine = FakeVideoEngine({ now })
    private val missing = mutableSetOf<String>()
    private val jay = ContactId("jay")
    private val ops =
        listOf(
            Op.Enter(OpContext.InThread(ThreadId("call-jay"))),
            Op.Say(jay, Body.Text("Can you see me?")),
            Op.Ask(FIRST),
            Op.JumpUnless(checkNotNull(FlagExpr.parse("KIND").getOrNull()), COLD),
            Op.Say(jay, Body.Text("Good.")),
            Op.Jump(ENDS),
            Op.Say(jay, Body.Text("Then look.")),
            Op.Sys(SysEvent(CallScript.ENDED)),
            Op.Lock("", endsEpisode = true),
        )
    private val pieces =
        listOf(
            VideoCall.Piece(CONNECTED, AssetId("waits"), loop = true),
            VideoCall.Piece(ASKS, AssetId("asks")),
            VideoCall.Piece(THINKS, AssetId("hopes"), loop = true),
            VideoCall.Piece(WARM, AssetId("warm")),
            VideoCall.Piece(COLD, AssetId("cold")),
        )
    private val film = CallFilm(engine, reel()) { id -> clip(id.value).takeUnless { id.value in missing } }

    @Test
    fun everyRoadRunsFromFrameToFrameWithoutAJoint() {
        for ((road, name) in listOf(WARM to "warm", COLD to "cold")) {
            film.close()
            film.reach(CONNECTED)
            val shown = checkNotNull(film.screen.value)
            // Just before the first pass ends she begins to ask.
            assertEquals(listOf("waits 59", "asks 0"), acrossTheJoint(PASS_MS) { film.reach(ASKS) })
            assertEquals(listOf("asks 89", "hopes 0"), acrossTheJoint(PIECE_MS))
            film.reach(THINKS)
            assertEquals(listOf("hopes 59", "hopes 0"), acrossTheJoint(PASS_MS))
            assertEquals(listOf("hopes 59", "$name 0"), acrossTheJoint(PASS_MS) { film.reach(road) })
            assertEquals(listOf("$name 89", "hopes 0"), acrossTheJoint(PIECE_MS))
            assertSame(shown, film.screen.value)
        }
    }

    @Test
    fun whoeverHurriesSeesTheNewPieceAtOnce() {
        film.reach(CONNECTED)
        now += PASS_MS - FRAME_MS
        film.reach(ASKS)
        now += PASS_MS
        film.reach(WARM)
        assertEquals("warm 0", picture())
    }

    @Test
    fun aMissingClipLeavesTheStillAndTheNextOneBringsTheFilmBack() {
        missing += "warm"
        film.reach(CONNECTED)
        film.reach(ASKS)
        film.reach(WARM)
        assertNull(film.screen.value)
        film.reach(COLD)
        assertEquals("cold 0", picture())
    }

    @Test
    fun aBrokenClipIsReplacedByTheNextPiece() {
        film.reach(CONNECTED)
        engine.at(ClipRole.MAIN)?.fail("gone")
        film.reach(ASKS)
        assertEquals("asks 0", picture())
    }

    /** The pictures of the last frame before a joint and the first one after it, [length] from the last joint. */
    private fun acrossTheJoint(
        length: Long,
        before: () -> Unit = {},
    ): List<String> {
        now += length - FRAME_MS
        before()
        val last = picture()
        now += FRAME_MS
        return listOf(last, picture())
    }

    private fun picture(): String {
        val shown = checkNotNull(film.screen.value)
        val frame = shown.frame()
        return "${shown.current.value.value} $frame"
    }

    private fun clip(name: String): ClipRef {
        val waits = name == "waits" || name == "hopes"
        return ClipRef(AssetId(name), hasSmall = true, hasLarge = false, if (waits) PASS else PIECE, FPS)
    }

    private fun reel(): CallReel {
        val header =
            PackHeader(TitleId("sample"), SeasonId("s1"), FIRST, "One", StoryDate(YEAR, FIRST, FIRST), "A call")
        val call = CallScript(CallDef(ThreadId("call-jay"), jay), CONNECTED, ENDS)
        return CallReel(
            EpisodePack(header, ops),
            call.copy(video = VideoCall(AssetId("still"), pieces)),
            ContactId("me"),
        )
    }

    private companion object {
        const val START = 0L
        const val YEAR = 2030
        const val FIRST = 1
        const val CONNECTED = 0
        const val ASKS = 1
        const val THINKS = 2
        const val WARM = 4
        const val COLD = 6
        const val ENDS = 7
        const val FPS = 30
        const val PASS = 60
        const val PIECE = 90
        const val PASS_MS = 2_000L
        const val PIECE_MS = 3_000L
        const val FRAME_MS = 20L
    }
}
