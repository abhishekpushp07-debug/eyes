package studio.script.compiler

import studio.kernel.SourceRef
import studio.script.compiler.bind.Anchors
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

private const val NO_LINES = 0

/** Mirror passage order without printing asset IDs, source locations or player text. */
internal fun CheckedSeason.passageTrace(pack: EpisodePack): List<String> {
    check(!pack.header.release)
    val episode = tree.episodes.single { it.number == pack.header.episode }
    val anchors = Anchors(tree, episode)
    val sources = episodes.single { it.pack.header.episode == episode.number }.sources.refs
    val pages = mutableMapOf<Int, MutableList<Int>>()
    val rows = mutableListOf<String>()
    pack.header.assetRefs.forEachIndexed { index, ref ->
        if (ref.kind != "image") return@forEachIndexed
        val op = checkNotNull(ref.op)
        val instruction = pack.ops[op]
        if (instruction is Op.Grant) return@forEachIndexed
        val media = (instruction as Op.Say).body as Body.Media
        val refs = pages.getOrPut(op) { mutableListOf() }
        val page = refs.size
        refs.add(index)
        val source = anchors.origin(pack, sources, ref, media)
        rows.add(
            "slot=${rows.size} ref=$index op=$op page=$page first=${refs.first()} source=$source " +
                "briefLines=${ref.brief.visibleLines()} captionLines=${media.caption.visibleLines()}",
        )
    }
    return rows
}

private fun String?.visibleLines(): Int = if (isNullOrBlank()) NO_LINES else lineSequence().count()

private fun Anchors.origin(
    pack: EpisodePack,
    sources: List<SourceRef>,
    ref: AssetRef,
    media: Body.Media,
): String {
    val op = checkNotNull(ref.op)
    val card = matchingCard(pack, sources, op)
    val message = pack.ops[op] as Op.Say
    val direct = episode.notes.art.any { it.target == sources[op] }
    val (kind, expected) =
        when {
            !ref.placeholder -> "loaded" to null
            card != null -> card
            !direct -> "none" to null
            media.caption.isNotBlank() -> "caption" to media.caption
            else -> "fallback" to message.fallback(media.kind)
        }
    check(ref.brief == expected) { "Unexpected public brief at op $op ($kind)" }
    return kind
}

private fun Anchors.matchingCard(
    pack: EpisodePack,
    sources: List<SourceRef>,
    op: Int,
): Pair<String, String>? {
    val grant = pack.ops.getOrNull(op.inc()) as? Op.Grant ?: return null
    val card = sources[op.inc()]
    val message = sources[op]
    if (card.file != message.file || card.line != message.line.inc()) return null
    val overrides = episode.bindings.overrides
    val pin = overrides.pins[card]
    val source = pin?.source
    val words = pack.pins.firstOrNull { it.id == grant.pin }
    val description = words?.description.orEmpty()
    return when {
        description.isBlank() -> null
        source != null -> if (at(source, card).getOrNull()?.ref == message) "explicit" to description else null
        card in overrides.models || pin?.model != null -> null
        else -> "adjacent" to description
    }
}

private fun Op.Say.fallback(kind: String): String {
    val key =
        when (kind) {
            "scan" -> LexKeys.MEDIA_SCAN
            "screenshot" -> LexKeys.MEDIA_SCREENSHOT
            else -> LexKeys.CHAT_PHOTO
        }
    val label = Lexicons.defaults.text(key)
    return at?.let { "$label · ${it.clock.format()}" } ?: label
}
