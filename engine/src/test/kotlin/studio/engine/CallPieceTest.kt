package studio.engine

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test
import studio.engine.CallStory.Companion.asha
import studio.engine.CallStory.Companion.ended
import studio.engine.CallStory.Companion.event
import studio.engine.CallStory.Companion.inChat
import studio.engine.CallStory.Companion.onTheLine
import studio.engine.CallStory.Companion.ravi
import studio.engine.CallStory.Companion.says
import studio.engine.save.AtomicStore
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.call
import studio.engine.session.callPiece
import studio.engine.session.callReel
import studio.engine.session.film
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.OpContext
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The picture of a call follows the story by the piece of film that began last. */
internal class CallPieceTest {
    private val words = listOf(ravi.says("Hello"), asha.says("Hello you"), ravi.says("So"))
    private val ops = listOf(inChat, event("incoming"), onTheLine) + words + ended()

    @Test
    fun everyPieceIsNamedWhenItBegins() {
        CallLoop(story(WAITS, HELLO, HOPES, SO)).use { v ->
            v.untilRinging()
            assertEquals(WAITS, v.screen.callPiece)
            v.answer()
            v.untilRow(HER_ROW)
            assertEquals(HELLO, v.screen.callPiece)
            v.until { ready != null }
            assertEquals(HOPES, v.screen.callPiece)
            v.play(Input.Send)
            v.untilRow(LAST_ROW)
            assertEquals(SO, v.screen.callPiece)
            v.finish()
            assertEquals(null, v.screen.callPiece)
        }
    }

    @Test
    fun aCallThatNobodyFilmedNamesNone() {
        CallLoop(CallStory(ops)).use { v ->
            v.untilRinging()
            v.answer()
            v.finish()
            assertEquals(setOf(null), v.seen.map { it.state.callPiece }.toSet())
        }
    }

    /** Between two pieces the last one still counts, so nothing changes on the screen by itself. */
    @Test
    fun whoComesBackIntoTheMiddleFindsTheSamePiece() {
        val story = story(WAITS, HELLO, SO)
        val pieces = story.play().associate { it.revealed to story.restored(it).callPiece }
        assertEquals(HELLO, pieces[HER_ROW])
        assertEquals(HELLO, pieces[HIS_ROW])
        assertEquals(SO, pieces[LAST_ROW])
    }

    /** What a screen needs: the film while there is one, where it is, and whose face waits there. */
    @Test
    fun theSessionHandsTheFilmToTheScreen() {
        val told = story(WAITS, HELLO, HOPES, SO)
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> told.title to told.pack }).use { rig ->
            val session = rig.open()
            assertNull(session.state.value.callReel())
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(OpContext.InThread(CallStory.chat.id)))
            while (session.state.value.call !is CallState.Ringing) rig.time.advance(CallLoop.TICK)
            val ringing = session.state.value
            val reel = assertNotNull(ringing.callReel())
            assertEquals(WAITS, ringing.callPiece)
            assertEquals(listOf("clip-$WAITS", "clip-$HOPES"), listOf(HELLO, SO).map { reel.face(it)?.clip?.value })
            assertNull(ringing.film(AssetId("clip-$WAITS")), "Nobody has written down how long it is")
            rig.close(session)
        }
    }

    private fun story(vararg places: Int): CallStory {
        val pieces = JsonArray(places.map(::piece))
        val film =
            buildJsonObject {
                put("still", "ravi")
                put("pieces", pieces)
            }
        return CallStory(ops, direction = mapOf("call.$WAITS" to film))
    }

    private fun piece(at: Int): JsonObject {
        val fields = mapOf("at" to at, "ms" to LENGTH_MS).mapValues { JsonPrimitive(it.value) }
        return JsonObject(fields + ("clip" to JsonPrimitive("clip-$at")) + ("loop" to JsonPrimitive(at in faces)))
    }

    private companion object {
        const val WAITS = 2
        const val HELLO = 3
        const val HOPES = 4
        const val SO = 5
        const val HER_ROW = 2
        const val HIS_ROW = 3
        const val LAST_ROW = 4
        const val LENGTH_MS = 1_000
        val faces = setOf(WAITS, HOPES)
    }
}
