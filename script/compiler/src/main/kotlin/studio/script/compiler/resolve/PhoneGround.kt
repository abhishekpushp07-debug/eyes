package studio.script.compiler.resolve

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import studio.script.model.PhoneProfile
import studio.script.model.story.Device

/**
 * The whole look of a phone. What its own profile leaves out, that is all but the [written] keys, is as [title] has it.
 * Only the name of the owner is another on every phone. Colours are made for dark or for light and come along with that alone.
 */
internal fun Device.lookOn(
    title: PhoneProfile,
    owner: String,
    written: Set<String>,
): PhoneProfile {
    val own = whole.encodeToJsonElement(profile ?: PhoneProfile()).jsonObject
    val ground = whole.encodeToJsonElement(title).jsonObject + (OWNER to JsonPrimitive(owner))
    // A written key is taken out of the ground too: one that says the same as the default is not in the JSON.
    val look = ground - written + own.filterKeys(written::contains)
    val alike = look[DARK] == ground[DARK]
    val colours = if (alike) ground.table(TOKENS) + own.table(TOKENS) else own.table(TOKENS)
    return whole.decodeFromJsonElement(JsonObject(look + (TOKENS to JsonObject(colours))))
}

private fun Map<String, JsonElement>.table(key: String) = get(key)?.jsonObject.orEmpty()

private val whole = Json { encodeDefaults = true }
private const val OWNER = "owner"
private const val DARK = "dark"
private const val TOKENS = "tokens"
