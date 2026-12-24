package studio.engine.save

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Finished carries are cumulative, in episode order. A starting carry alone gives no origin. */
internal fun scopePins(tree: JsonObject): JsonObject {
    val season = tree["season"]?.jsonObject ?: JsonObject(emptyMap())
    val results = mutableListOf<JsonObject>()
    for (result in season.items("results")) {
        val episode = results.size.inc()
        val scoped = result.jsonObject.scopeCarry(results.lastOrNull(), episode)
        val attempts =
            scoped.items("attempts").map { attempt ->
                val pins = attempt.jsonObject.items("pins").map { it.scopeProof(episode) }
                attempt.jsonObject.with("pins", JsonArray(pins))
            }
        results.add(scoped.with("attempts", JsonArray(attempts)))
    }
    val upgraded = tree.with("season", season.with("results", JsonArray(results)))
    val current = tree["current"]?.takeUnless { it == JsonNull }?.jsonObject ?: return upgraded
    val episode =
        current
            .getValue("key")
            .jsonObject
            .getValue("episode")
            .jsonPrimitive.int
    val previous = results.getOrNull(episode.dec().dec())
    val scoped = current.scopeCarry(previous, null)
    val journal = current["journal"]?.jsonObject ?: return upgraded.with("current", scoped)
    val inputs =
        journal.items("inputs").map { input ->
            val pin = input.jsonObject["pin"] ?: return@map input
            input.jsonObject.with("pin", pin.scopeProof(episode))
        }
    return upgraded.with("current", scoped.with("journal", journal.with("inputs", JsonArray(inputs))))
}

private fun JsonElement.scopeProof(episode: Int): JsonElement {
    val pin = jsonPrimitive.content
    return if (pin.startsWith("saved:")) JsonPrimitive("$pin:$episode") else this
}

private fun JsonObject.scopeCarry(
    previous: JsonObject?,
    episode: Int?,
): JsonObject {
    val carry = this["carry"]?.jsonObject ?: return this
    val inventory = carry["inventory"]?.jsonObject ?: return this
    val oldCarry = previous?.get("carry")?.jsonObject
    val prior = oldCarry?.get("inventory")?.jsonObject
    val oldPins = prior?.get("pins")?.jsonObject
    val bookmarks = prior.items("playerPins").associateBy { it.jsonObject - "episode" }
    val saved =
        inventory.items("playerPins").mapNotNull { pin ->
            bookmarks[pin.jsonObject] ?: episode?.let { pin.jsonObject.with("episode", JsonPrimitive(it)) }
        }
    val pins =
        inventory["pins"]?.jsonObject.orEmpty().mapValues { (id, state) ->
            val history = oldPins?.get(id)?.jsonObject.items("usedIn")
            val uses =
                state.jsonObject.items("usedIn").mapIndexedNotNull { index, use ->
                    val earlier = history.getOrNull(index)
                    when {
                        earlier != null && earlier.jsonObject - "episode" == use -> earlier
                        earlier == null && episode != null -> use.jsonObject.with("episode", JsonPrimitive(episode))
                        else -> null
                    }
                }
            state.jsonObject.with("usedIn", JsonArray(uses))
        }
    val updated = inventory.with("playerPins", JsonArray(saved)).with("pins", JsonObject(pins))
    return with("carry", carry.with("inventory", updated))
}

private fun JsonObject?.items(key: String) = this?.get(key)?.jsonArray.orEmpty()

private fun JsonObject.with(
    key: String,
    value: JsonElement,
): JsonObject = JsonObject(this + (key to value))
