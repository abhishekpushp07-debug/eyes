package studio.app.walk.hands

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.app.walk.Asked
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.await
import studio.engine.query.argumentView
import studio.script.model.ir.Target

/** Marks the place in the picture under the name that a screen reader says, and confirms it. */
internal object CompareHand : Hand {
    override val answers = setOf("compare")

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        glass.openTool(asked)
        val place =
            asked.targets.filterIsInstance<Target.Hotspot>().firstOrNull() ?: throw Lost("No place in a picture")
        val name = asked.nameOf(place)
        glass.act(glass.await("a place in the picture") { shown.firstOrNull { name in it.actions } }, name)
        glass.confirm(asked)
    }

    /** The name that a screen reader says for it, or its own when the writer gave none. */
    private fun Asked.nameOf(place: Target.Hotspot): String {
        val picture =
            frame.argumentView(question)?.images?.get(place.asset.value) ?: throw Lost("The picture is not shown")
        val region =
            picture
                .getValue(
                    "regions",
                ).jsonArray
                .map { it.jsonObject }
                .single { it.says("id") == place.region }
        return region.says("altLabel").orEmpty().ifBlank { place.region }
    }

    private fun JsonObject.says(key: String): String? = get(key)?.jsonPrimitive?.content
}
