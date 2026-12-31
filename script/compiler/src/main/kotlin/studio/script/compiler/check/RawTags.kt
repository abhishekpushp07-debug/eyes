package studio.script.compiler.check

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.MediaTags
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.Op

/**
 * Only a message on a line of its own is read for tags. What was said on an old day, in an archive or in `seeds.toml`,
 * and what somebody says to an answer is packed as its words alone, so a photo there would be its own tag. A draft may
 * still have one, a release may not (`RoundEnd.HELD`).
 */
internal object RawTags : SeasonCheck {
    private const val TOLD =
        "He would read the tag of this photo, video or voice note in its brackets. Only a line of its own on a day " +
            "of the story can send one. Send it there, or tell in words what was sent"

    override fun check(input: SeasonInput): List<Problem> =
        (input.archived() + input.seeded() + input.told()).distinct().map {
            Problem(ProblemCode.BIND_CLIP_INVALID, Severity.WARNING, TOLD, it)
        }

    /** Every bubble of words, wherever it comes from. */
    private fun SeasonInput.told(): List<SourceRef> =
        episodes.flatMap { episode ->
            val ops = episode.pack.ops
            val words = ops.map { ((it as? Op.Say)?.body as? Body.Text)?.text.orEmpty() }
            words.indices.filter { MediaTags.isIn(words[it]) }.map { episode.sources.refs[it] }
        }

    private fun SeasonInput.archived(): List<SourceRef> =
        tree.episodes
            .flatMap { it.ast?.items.orEmpty() }
            .filterIsInstance<Item.Message>()
            .filter { isOld(it) && MediaTags.isIn(it.text) }
            .map { it.ref }

    private fun SeasonInput.isOld(message: Item.Message): Boolean {
        val place = tree.resolved.contexts[message.ref] as? Context.InThread ?: return false
        return tree.resolved.threads.threads[place.id]
            ?.kind == ThreadKind.ARCHIVE
    }

    /** What is wrong with the file itself, `SeedBinding` says. */
    private fun SeasonInput.seeded(): List<SourceRef> {
        val file = source.seeds?.let { TomlSource.read(it).getOrNull() } ?: return emptyList()
        return file.data["seed"].rows().flatMapIndexed { seed, thread ->
            val messages = (thread as? JsonObject)?.get("messages").rows()
            messages.indices.filter { messages[it].hasTag() }.map { index ->
                SourceRef("seeds.toml", file.line("seed[$seed].messages[$index]"))
            }
        }
    }

    private fun JsonElement?.rows(): List<JsonElement> = (this as? JsonArray).orEmpty()

    private fun JsonElement.hasTag(): Boolean {
        val text = (this as? JsonObject)?.get("text") as? JsonPrimitive
        return text != null && MediaTags.isIn(text.content)
    }
}
