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
        results.add(scoped.with("attempts", JsonArray(attempts)).trimReplay())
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
    return upgraded.with("current", current.scopeJournal(previous, episode))
}

private fun JsonObject.scopeJournal(
    previous: JsonObject?,
    episode: Int,
): JsonObject {
    val journal = this["journal"]?.jsonObject ?: return scopeCarry(previous, null)
    val local = mutableSetOf<Map<String, JsonElement>>()
    val removed = mutableSetOf<Map<String, JsonElement>>()
    val inputs =
        journal.items("inputs").mapNotNull { item ->
            val input = item.jsonObject
            when (input["type"]?.jsonPrimitive?.content) {
                "save" -> {
                    local.add(input - "type")
                }

                "drop" -> {
                    val location = input - "type"
                    if (!local.remove(location)) {
                        removed.add(location)
                        return@mapNotNull null
                    }
                }
            }
            val pin = input["pin"] ?: return@mapNotNull input
            input.with("pin", pin.scopeProof(episode))
        }
    val scoped = scopeCarry(previous, null, removed)
    return scoped.with("journal", journal.with("inputs", JsonArray(inputs)))
}

private const val SAVE = -5
private const val DROP = -6

// V1 operands are nonnegative. A negative tag always starts a new instruction.
private fun JsonObject.trimReplay(): JsonObject {
    val replay = this["replay"]?.jsonObject ?: return this
    val codes = replay.items("codes").iterator()
    val local = mutableSetOf<Pair<JsonElement, JsonElement>>()
    val kept = mutableListOf<JsonElement>()
    while (codes.hasNext()) {
        val raw = codes.next()
        val tag = raw.jsonPrimitive.int
        if (tag != SAVE && tag != DROP) {
            kept.add(raw)
            continue
        }
        val slot = codes.next() to codes.next()
        if (tag == DROP && !local.remove(slot)) continue
        if (tag == SAVE) local.add(slot)
        kept.add(raw)
        kept.add(slot.first)
        kept.add(slot.second)
    }
    return with("replay", replay.with("codes", JsonArray(kept)))
}

private fun JsonElement.scopeProof(episode: Int): JsonElement {
    val pin = jsonPrimitive.content
    return if (pin.startsWith("saved:")) JsonPrimitive("$pin:$episode") else this
}

private fun JsonObject.scopeCarry(
    previous: JsonObject?,
    episode: Int?,
    removed: Set<Map<String, JsonElement>> = emptySet(),
): JsonObject {
    val carry = this["carry"]?.jsonObject ?: return this
    val inventory = carry["inventory"]?.jsonObject ?: return this
    val oldCarry = previous?.get("carry")?.jsonObject
    val prior = oldCarry?.get("inventory")?.jsonObject
    val bookmarks = prior.items("playerPins").associateBy { it.jsonObject - "episode" }
    val saved =
        inventory.items("playerPins").mapNotNull { pin ->
            if (pin.jsonObject in removed) return@mapNotNull null
            bookmarks[pin.jsonObject] ?: episode?.let { pin.jsonObject.with("episode", JsonPrimitive(it)) }
        }
    val updated = inventory.with("playerPins", JsonArray(saved)).with("pins", inventory.scopeUses(prior, episode))
    return with("carry", carry.with("inventory", updated))
}

private fun JsonObject.scopeUses(
    prior: JsonObject?,
    episode: Int?,
): JsonObject {
    val oldPins = prior?.get("pins")?.jsonObject
    val pins =
        this["pins"]?.jsonObject.orEmpty().mapValues { (id, state) ->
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
    return JsonObject(pins)
}

private fun JsonObject?.items(key: String) = this?.get(key)?.jsonArray.orEmpty()

private fun JsonObject.with(
    key: String,
    value: JsonElement,
): JsonObject = JsonObject(this + (key to value))
