package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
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

/** The options of the open choice that a ringing phone, or a call, offers for [role]. Empty: the story does not let him. */
public fun SessionState.callOptions(role: CallRole): PersistentList<OptionView> {
    val question = interaction ?: return persistentListOf()
    val roles = view.pack?.callRoles(question.index).orEmpty()
    return question.options.filter { roles.getOrNull(it.index) == role }.toPersistentList()
}
