package studio.sim

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.assertEquals

/** The phone rang and he let it ring. Whatever an update says about the ring, nobody picks up afterwards. */
internal class RingAfterUpdateTest {
    private val title = LocalSimulation.calls.title
    private val shipped = LocalSimulation.calls.episodes.first()
    private val silent = shipped.ring(ON_TIMEOUT to null)
    private val updates =
        listOf(
            Update("the clock is gone", shipped, shipped.ring(DEADLINE to null)),
            Update("the clock and its option are gone", shipped, shipped.ring(DEADLINE to null, ON_TIMEOUT to null)),
            Update("only the clock is left", shipped, silent),
            Update("another option comes now", shipped, shipped.ring(ON_TIMEOUT to PICK_UP)),
            Update("an option comes where none came", silent, shipped),
            Update("the clock that closed is gone", silent, silent.ring(DEADLINE to null)),
        )

    @Test
    fun theEveningGoesOnAsItWasAndStaysSo() {
        for ((name, before, after) in updates) {
            assertEquals(before.header.structureHash, after.header.structureHash, name)
            val undisturbed =
                StoredPhone(title, listOf(before), answers).use { phone ->
                    phone.play(phone.open(), ::over).last().rows()
                }
            StoredPhone(title, listOf(before), answers).use { phone ->
                val evening = phone.open()
                val rung = phone.play(evening, rung()).last()
                phone.stop(evening)
                phone.episodes = listOf(after)

                val again = phone.open()
                assertEquals(SessionStatus.PLAYING, again.state.value.status, name)
                assertEquals(rung.rows(), again.state.value.rows(), "$name: running")
                assertEquals(undisturbed, phone.play(again, ::over).last().rows(), "$name: played on")
                phone.stop(again)

                val later = phone.open().state.value
                assertEquals(SessionStatus.EPISODE_ENDED, later.status, name)
                assertEquals(undisturbed, later.rows(), "$name: finished")
            }
        }
    }

    private fun over(state: SessionState) = state.status == SessionStatus.EPISODE_ENDED

    /** The question about the ring stood there and is over, and the evening is not. */
    private fun rung(): (SessionState) -> Boolean {
        var asked = false
        return { state ->
            asked = asked || state.interaction?.index == answers.size
            asked && state.interaction == null && state.status == SessionStatus.PLAYING
        }
    }

    private fun SessionState.rows(): List<List<Item>> =
        title.cast.threads.map { view.items(OpContext.InThread(it.id)).toList() }

    private fun EpisodePack.ring(vararg fields: Pair<String, Int?>): EpisodePack {
        val key = "choice.${ops.indexOf(Op.Ask(answers.size))}"
        val changed: MutableMap<String, JsonElement> = direction.getValue(key).toMutableMap()
        for ((field, value) in fields) {
            check(changed.remove(field) != null || value != null) { "The ring has no $field" }
            if (value != null) changed[field] = JsonPrimitive(value)
        }
        // An update is a file. The phone reads it as it reads any other pack.
        val file = Json.encodeToJsonElement(EpisodePack.serializer(), this).jsonObject
        val directions = JsonObject(file.getValue("direction").jsonObject + (key to JsonObject(changed)))
        return Json.decodeFromJsonElement(EpisodePack.serializer(), JsonObject(file + ("direction" to directions)))
    }

    private data class Update(
        val name: String,
        val before: EpisodePack,
        val after: EpisodePack,
    )

    private companion object {
        const val DEADLINE = "deadline"
        const val ON_TIMEOUT = "onTimeout"
        const val FIRST = 0
        const val PICK_UP = 0
        const val ANSWER = 0
        const val REPLY = 1
        const val WHO = 2
        const val WHAT = 3
        val answers =
            mapOf(
                ANSWER to Input.Choose(ANSWER, FIRST),
                REPLY to Input.Choose(REPLY, FIRST),
                WHO to Input.Present(WHO, PinId("P01")),
                WHAT to Input.Present(WHAT, PinId("P02")),
            )
    }
}
