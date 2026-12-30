package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.PhoneId
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.nearestKey

/** Every id this title declares. One that stands in a story table and nowhere else is a typing mistake. */
internal class StoryNames(
    source: TitleSource,
    trees: List<SeasonTree>,
) {
    private val flags = trees.flatMap { it.flags.flags.keys }.map { it.value }
    private val declared: Map<String, Set<String>> =
        mapOf(
            "FlagId" to flags,
            "MeterId" to source.manifest.meters.map { it.id.value },
            "PinId" to trees.flatMap { it.pins.pins.keys }.map { it.value },
            "ThreadId" to trees.flatMap { it.resolved.threads.threads.keys }.map { it.value },
            "AppId" to trees.flatMap { it.apps }.map { it.value },
            "ContactId" to source.cast.contacts.map { it.id.value },
        ).entries.associate { (type, ids) -> "studio.kernel.$type" to ids.toSet() }

    /** Null when [text] is known, or when nothing declares ids of this type. */
    fun unknown(
        type: String,
        text: String,
    ): String? {
        val file = type == ASSET
        if (file) return "'$text' is no name of a file. $GRAMMAR".takeIf { AssetId.of(text).getOrNull() == null }
        if (type == PHONE) {
            return "'$text' cannot be the id of a phone. $ONE_WORD".takeIf {
                '-' in text ||
                    PhoneId.of(text).getOrNull() == null
            }
        }
        val words =
            if (type ==
                EXPRESSION
            ) {
                FlagExpr
                    .parse(text)
                    .getOrNull()
                    ?.flags
                    .orEmpty()
                    .map { it.value }
            } else {
                listOf(text)
            }
        val known = if (type == EXPRESSION) flags.toSet() else declared[type] ?: return null
        val strange = words.firstOrNull { it !in known } ?: return null
        val near = nearestKey(strange, known)?.let { ". Did you mean '$it'?" }.orEmpty()
        return "This title has no '$strange'$near"
    }

    private companion object {
        const val EXPRESSION = "studio.kernel.FlagExpr"
        const val ASSET = "studio.kernel.AssetId"
        const val PHONE = "studio.kernel.PhoneId"
        const val ONE_WORD = "Write one word of small letters from a to z and digits, like 'asha'."
        const val GRAMMAR = "Write small letters, digits and hyphens."
    }
}
