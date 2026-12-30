package studio.script.cli

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Every name said anywhere below this node, keys included. No list of known fields, so a new table is heard as well.
 * A whole text is a word. So is each part of a reference such as `photo(gate-2)`, and in a sentence each part that
 * cannot be plain prose, such as `gate-2` or `P04`. An origin `{season, episode}` is heard as `s1/3`.
 * Without [plainKeys] a key such as `files` is a field and not a name.
 */
internal fun JsonElement.words(plainKeys: Boolean = true): Set<String> = buildSet { hear(this@words, plainKeys) }

private fun MutableSet<String>.hear(
    node: JsonElement,
    plainKeys: Boolean,
) {
    when (node) {
        is JsonArray -> {
            node.forEach { hear(it, plainKeys) }
        }

        is JsonObject -> {
            node.origin()?.let(::add)
            for ((key, value) in node) {
                if (plainKeys || !plain(key)) hear(key)
                hear(value, plainKeys)
            }
        }

        is JsonPrimitive -> {
            if (node.isString) hear(node.content)
        }
    }
}

private fun JsonObject.origin(): String? {
    val episode = (get("episode") as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull ?: return null
    return (get("season") as? JsonPrimitive)?.contentOrNull.orEmpty() + "/" + episode
}

private fun MutableSet<String>.hear(text: String) {
    add(text)
    val open = quotation.replace(text, " ").trim()
    val sentence = '(' !in open && open.any(Char::isWhitespace)
    val marked = token.findAll(text).map { it.value.trim('.', '/', '-') }.filterNot(::plain)
    val parts = if (sentence) emptySequence() else token.findAll(open).map { it.value.trim('.', '/', '-') }
    for (word in marked + parts) {
        add(word)
        // Bindings may name a file by its path. The compiled title knows it by its bare name.
        val file = word.substringBeforeLast('.')
        if (file != word) addAll(listOf(file, file.substringAfterLast('/')))
    }
}

internal fun plain(word: String): Boolean = word.all(Char::isLetter)

private val quotation = Regex("\"[^\"]*\"")
private val token = Regex("""[\p{L}\p{N}_./-]+""")

/** Names of one kind, divided into what a released episode or the title itself says, and what only later ones say. */
internal data class Names(
    val kept: Set<String>,
    val gone: Set<String>,
) {
    operator fun plus(more: Names) = Names(kept + more.kept, gone + more.gone)

    companion object {
        /** A name that both sides use decides nothing. */
        fun apart(
            kept: Collection<String>,
            gone: Collection<String>,
        ) = Names(kept.toSet() - gone.toSet(), gone.toSet() - kept.toSet())
    }
}

/**
 * The rule for a table this program has never heard of. A row is a member of a list, or an entry of a map whose keys are
 * names. It goes when what it says itself names left-out episodes and no released one. When it names no episode, it goes
 * when it names things (pictures, places, pins, people, threads) that only left-out episodes name, and no other thing.
 * When it names nothing itself, the rows inside it speak for it. A row that stays is searched for rows inside it. A single
 * field is never cut out of a row that stays, because its reader may need it: [left] counts it for the writer. A row that
 * names no episode and no thing stays too, and nobody can tell whose it is: [unsure] counts it.
 */
internal class LaterRows(
    private val episodes: Names,
    private val things: Names,
) {
    /** How many rows went. */
    var cut = NONE
        private set

    /** What stands under one key of the pack this program does not know: a table, or tables by name. They stay, if need be empty. */
    fun tables(node: JsonElement): JsonElement {
        if (node !is JsonObject) return node
        return JsonObject(
            node.mapValues { (_, part) ->
                if (part is JsonObject) {
                    JsonObject(parts(part))
                } else {
                    row(part)
                        ?: part
                }
            },
        )
    }

    /** The rows of this [table] that say something and name nothing we know. What stands right under the table is a row. */
    fun unsure(table: JsonElement): Int =
        (table as? JsonObject)?.run { entries.sumOf { (key, part) -> unsure(part, called(key) ?: emptySet()) } } ?: NONE

    /** @param called the names in the key of a row; nothing for a field, which belongs to the row it stands in. */
    private fun unsure(
        node: JsonElement,
        called: Set<String>?,
    ): Int {
        val row = called != null && (node !is JsonArray || called.isNotEmpty())
        if (row && node.tellsNothing(called.orEmpty())) return SINGLE
        return when (node) {
            is JsonArray -> node.sumOf { unsure(it, emptySet()) }
            is JsonObject -> node.entries.sumOf { (key, part) -> unsure(part, node.called(key)) }
            else -> NONE
        }
    }

    private fun JsonObject.called(key: String): Set<String>? =
        if (isMap() || !plain(key)) JsonPrimitive(key).words() else null

    /** It says something, and nothing in it is a name we know. */
    private fun JsonElement.tellsNothing(called: Set<String>) =
        (words(plainKeys = false) + called).any(String::isNotBlank) && (words() + called).none(::known)

    private fun known(word: String) = listOf(episodes, things).any { word in it.kept || word in it.gone }

    private fun JsonObject.isMap() = keys.count { it in things.kept || it in things.gone } > SINGLE

    /** Distinct names of left-out episodes, or of things only they name, among these words. */
    fun left(words: Set<String>): Int = words.count { it in episodes.gone || it in things.gone }

    private fun row(node: JsonElement): JsonElement? =
        when {
            node is JsonArray -> JsonArray(node.mapNotNull(::row))
            goes(node) -> null.also { cut++ }
            node is JsonObject -> JsonObject(parts(node))
            else -> node
        }

    private fun parts(node: JsonObject): Map<String, JsonElement> {
        val map = node.isMap()
        return buildMap {
            for ((key, value) in node) {
                val stays = (!map && plain(key)) || row(JsonPrimitive(key)) != null
                val part = if (value.isField()) value else value.takeIf { stays }?.let(::row)
                if (stays && part != null) put(key, part)
            }
        }
    }

    private fun goes(node: JsonElement): Boolean {
        val all = node.words(plainKeys = false)
        val own = if (node is JsonObject) node.ownWords() else all
        val names = listOf(episodes, things)
        return onlyLater(own)
            ?: (names.any { all.any(it.gone::contains) } && names.none { all.any(it.kept::contains) })
    }

    /** Null when these words name nothing we know. */
    private fun onlyLater(words: Set<String>): Boolean? =
        listOf(episodes, things).firstNotNullOfOrNull { names ->
            val kept = words.any { it in names.kept }
            if (kept || words.any { it in names.gone }) !kept else null
        }

    private fun JsonObject.ownWords() =
        JsonArray(values.filter { it.isOwn() }).words(plainKeys = false) + listOfNotNull(origin())

    private fun JsonElement.isOwn() = isField() || (this is JsonArray && all { it.isField() })

    /** A value, or an origin with nothing but numbers beside it. */
    private fun JsonElement.isField(): Boolean =
        this is JsonPrimitive ||
            (
                this is JsonObject && "episode" in this &&
                    (this - "season").values.all { it is JsonPrimitive && !it.isString }
            )

    private companion object {
        const val NONE = 0
        const val SINGLE = 1
    }
}
