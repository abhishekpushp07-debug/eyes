package studio.script.model

import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.RealtimeSpan
import studio.script.model.ir.SysEvent
import studio.script.model.story.CallScript
import studio.script.model.story.VideoCall
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class CallScriptTest {
    private val line = ThreadId("call-jay")
    private val jay = ContactId("jay")
    private val cast =
        Cast(emptyList(), listOf(ThreadDef(line, "CALL · Jay", ThreadKind.CALL, "Jay", AppId("calls"), listOf(jay))))
    private val spoken =
        listOf(
            Op.Sys(SysEvent("call.incoming", mapOf("who" to "Jay"))),
            Op.Enter(OpContext.InThread(line)),
            Op.Say(jay, Body.Text("Are you there?")),
            Op.Say(jay, Body.Text("Say something.")),
            Op.Sys(SysEvent(CallScript.ENDED, mapOf("who" to "Jay", "dur" to "6 min 40 sec"))),
            Op.Lock("", endsEpisode = true),
        )

    private fun pack(direction: Map<String, kotlinx.serialization.json.JsonObject> = emptyMap()): EpisodePack {
        val header =
            PackHeader(TitleId("sample"), SeasonId("s1"), FIRST, "One", StoryDate(YEAR, FIRST, FIRST), "A call")
        return EpisodePack(header, spoken, direction = direction)
    }

    @Test
    fun aSpokenCallNeedsNothingButTheScript() {
        val call = CallScript.of(cast, pack()).single()
        assertEquals(CallScript(CallDef(line, jay, SIX_FORTY), FIRST_WORD, HANGS_UP), call)
    }

    @Test
    fun picturesHangOnTheSameCallAndNeverMoveIt() {
        val waiting = VideoCall.Piece(ANCHOR, AssetId("jay-waits"), loop = true, PASS_MS)
        val fields =
            buildJsonObject {
                put("kept", true)
                put("still", "jay-call")
                put(
                    "pieces",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("at", waiting.at)
                                put("clip", waiting.clip.value)
                                put("loop", true)
                                put("ms", PASS_MS)
                            },
                        )
                        add(buildJsonObject { put("clip", "without-a-place") })
                    },
                )
            }
        val plain = pack()
        val filmed = pack(mapOf("call.$FIRST_WORD" to fields))
        val call = CallScript.of(cast, filmed).single()
        assertEquals(VideoCall(AssetId("jay-call"), listOf(waiting)), call.video)
        assertEquals(CallScript.of(cast, plain).single(), call.copy(kept = false, video = null))
        assertEquals(plain.withHashes().header.structureHash, filmed.withHashes().header.structureHash)
    }

    @Test
    fun aMessageFromSomebodyElseDoesNotCutTheCallInTwo() {
        val aside = Op.Enter(OpContext.InThread(ThreadId("home")))
        val (before, after) = pack().ops.withIndex().partition { it.index <= ANCHOR }
        val ops = before.map { it.value } + aside + Op.Enter(OpContext.InThread(line)) + after.map { it.value }
        val call = CallScript.of(cast, EpisodePack(pack().header, ops)).single()
        assertEquals(FIRST_WORD to HANGS_UP + SWITCHES, call.opensAt to call.endsAt)
    }

    @Test
    fun aLineThatNeverEndsIsNoCall() {
        val open = pack().let { EpisodePack(it.header, it.ops.filterNot { op -> op is Op.Sys }) }
        assertEquals(emptyList(), CallScript.of(cast, open))
    }

    @Test
    fun realTimeIsReadFromTheStageOfItsAnchor() {
        fun staged(
            until: String,
            cap: Double?,
        ) = pack(
            mapOf(
                "stage.$ANCHOR" to
                    buildJsonObject {
                        putJsonObject(RealtimeSpan.FIELD) {
                            put(RealtimeSpan.UNTIL, until)
                            cap?.let { put(RealtimeSpan.CAP, it) }
                        }
                    },
            ),
        )
        assertEquals(RealtimeSpan(ANCHOR, QUARTER_PAST_NINE, CAP_MS), RealtimeSpan.at(staged("21:15", CAP), ANCHOR))
        assertNull(assertNotNull(RealtimeSpan.at(staged("21.15", null), ANCHOR)).capMs)
        assertNull(RealtimeSpan.at(staged("25:00", CAP), ANCHOR))
        assertNull(RealtimeSpan.at(pack(), ANCHOR))
    }

    private companion object {
        const val YEAR = 2030
        const val FIRST = 1
        const val FIRST_WORD = 1
        const val ANCHOR = 2
        const val HANGS_UP = 4
        const val SWITCHES = 2
        const val SIX_FORTY = 400
        const val QUARTER_PAST_NINE = 1_275
        const val PASS_MS = 2_000L
        const val CAP = 120.0
        const val CAP_MS = 120_000L
    }
}
