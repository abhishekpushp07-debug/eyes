package studio.engine.query

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.choiceDirection
import studio.script.model.CallRole
import studio.script.model.ir.EpisodePack

/** What each option of a choice does to the ringing phone, by its index: `call = ["answer", "decline", "message"]`. */
internal fun EpisodePack.callRoles(interaction: Int): List<CallRole?> {
    val written = choiceDirection(interaction)?.get("call") as? JsonArray ?: return emptyList()
    return written.map { value ->
        val name = (value as? JsonPrimitive)?.content
        CallRole.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}
