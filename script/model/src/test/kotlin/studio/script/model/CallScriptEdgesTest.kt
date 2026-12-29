package studio.script.model

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AppId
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
import studio.script.model.ir.SysEvent
import studio.script.model.story.CallScript
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a real evening does to a call: a message in the middle, a line that drops, a second try. */
internal class CallScriptEdgesTest {
    private val jay = ContactId("jay")
    private val mia = ContactId("mia")
    private val toJay = thread(ThreadKind.CALL, jay)
    private val toMia = thread(ThreadKind.CALL, mia)
    private val chat = thread(ThreadKind.CHAT, mia)
    private val cast = Cast(emptyList(), listOf(toJay, toMia, chat))

    @Test
    fun aMessageInTheMiddleDoesNotBeginTheCallAgain() {
        val ops = listOf(enter(toJay), say(jay), enter(chat), say(mia), enter(toJay), say(jay), ended("1 min 5 sec"))
        assertEquals(listOf(CallScript(CallDef(toJay.id, jay, ONE_FIVE), START, ops.lastIndex)), calls(ops))
    }

    @Test
    fun aLineThatWasNeverClosedDoesNotTakeTheEndOfTheNextCall() {
        val end = ended("0 min 9 sec")
        val other = listOf(enter(toJay), say(jay), enter(toMia), say(mia), end)
        val second = other.lastIndexOf(enter(toMia))
        assertEquals(listOf(CallScript(CallDef(toMia.id, mia, NINE), second, other.lastIndex)), calls(other))
        val again = listOf(enter(toJay), say(jay), sys("call.incoming"), enter(toJay), say(jay), end)
        assertEquals(listOf(again.lastIndexOf(enter(toJay))), calls(again).map(CallScript::from))
    }

    @Test
    fun whoCallsBackAtOnceNeverLeftTheLine() {
        val first = listOf(enter(toJay), say(jay), ended("0 min 9 sec"))
        val second = listOf(sys("call.dialing"), say(jay), ended("2 min 0 sec"))
        val spans = calls(first + second).map { it.from..it.until }
        assertEquals(listOf(first.indices, first.size.inc()..first.size + second.lastIndex), spans)
    }

    @Test
    fun twoCallsWithOnePersonKeepTheirOwnLengths() {
        val ops =
            listOf(enter(toJay), say(jay), ended("0 min 9 sec"), enter(toJay), say(jay), ended("2 min 0 sec"))
        assertEquals(listOf(NINE, TWO_MINUTES), calls(ops).map { it.call.writtenDurationSec })
        assertEquals(listOf(START, ops.lastIndexOf(enter(toJay))), calls(ops).map(CallScript::from))
    }

    @Test
    fun twoRoadsWithTheirOwnEndsAreOneCall() {
        val ops = listOf(enter(toJay), say(jay), ended("0 min 9 sec"), say(jay), ended("2 min 0 sec"), enter(chat))
        assertEquals(listOf(CallScript(CallDef(toJay.id, jay, NINE), START, ops.lastIndex.dec())), calls(ops))
    }

    @Test
    fun aLengthNobodyCanCountIsNoLength() {
        for (length in listOf("99999999999 min 0 sec", "99999999 min 0 sec", "soon", "")) {
            assertNull(calls(listOf(enter(toJay), ended(length))).single().call.writtenDurationSec, length)
        }
    }

    @Test
    fun aPictureThatIsNullIsNoPicture() {
        val fields = JsonObject(mapOf("still" to JsonNull, "kept" to JsonPrimitive(true)))
        val call = calls(listOf(enter(toJay), ended("0 min 9 sec")), mapOf("call.0" to fields)).single()
        assertEquals(true to null, call.kept to call.video)
    }

    private fun calls(
        ops: List<Op>,
        direction: Map<String, JsonObject> = emptyMap(),
    ): List<CallScript> {
        val header = PackHeader(TitleId("sample"), SeasonId("s1"), NINE, "One", StoryDate(YEAR, NINE, NINE), "A call")
        return CallScript.of(cast, EpisodePack(header, ops, direction = direction))
    }

    private fun thread(
        kind: ThreadKind,
        with: ContactId,
    ): ThreadDef {
        val id = ThreadId("$kind-${with.value}".lowercase())
        return ThreadDef(id, id.value, kind, with.value, AppId("calls"), listOf(with))
    }

    private fun enter(thread: ThreadDef): Op = Op.Enter(OpContext.InThread(thread.id))

    private fun say(from: ContactId): Op = Op.Say(from, Body.Text("Yes."))

    private fun sys(kind: String): Op = Op.Sys(SysEvent(kind))

    private fun ended(length: String): Op = Op.Sys(SysEvent(CallScript.ENDED, mapOf("dur" to length)))

    private companion object {
        const val START = 0
        const val YEAR = 2030
        const val NINE = 9
        const val ONE_FIVE = 65
        const val TWO_MINUTES = 120
    }
}
