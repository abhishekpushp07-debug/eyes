package studio.script.compiler.bind

import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.messageBodies
import studio.script.model.ir.ClaimId
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.ir.searchableText

private val CLAIM = Regex("[A-Za-z0-9]+(?:[-_][A-Za-z0-9]+)*")
private const val ONE = 1
private const val PAIR = 2
private const val MIN_SEQUENCE = 2
private const val FIRST_LINE = 1

/** The answers of the first book: words, people, papers and places the phone already shows. */
internal object PhoneTargets {
    fun sequence(call: TargetCall): Target? {
        val open = call.parts.last() == "*"
        val values = if (open) call.parts.dropLast(ONE) else call.parts
        if (open && values.size < MIN_SEQUENCE) return null
        return Target.Sequence(values.map { call.nested(it) ?: return null }, open)
    }

    fun against(call: TargetCall): Target? {
        val parts = call.parts
        if (parts.size != PAIR || !CLAIM.matches(parts.first())) return null
        val target = call.nested(parts.last()) ?: return null
        return Target.Against(ClaimId(parts.first()), target)
    }

    fun message(call: TargetCall): Target? {
        val message =
            call.scope.anchors
                .at(call.raw, call.ref)
                .getOrNull() as? Item.Message ?: return null
        val typed = Fold.normalize(message.text)
        val bubbles = call.scope.bubbles(message).map(Fold::normalize)
        // A mark such as [2 photos] or [forwarded] is no word of the bubble, so an answer that held it could never be given.
        val words = if (bubbles.any { typed in it }) typed else bubbles.last()
        return Target.Message(ThreadId(call.arg.substringBefore(',').trim()), words)
    }

    /** The words the player can mark in the message that [raw] names. */
    fun words(
        call: TargetCall,
        raw: String,
    ): List<String> {
        val message =
            call.scope.anchors
                .at(raw, call.ref)
                .getOrNull() as? Item.Message ?: return emptyList()
        return call.scope.bubbles(message)
    }

    private fun TargetScope.bubbles(message: Item.Message): List<String> =
        messageBodies(message, anchors.episode.media[message.ref]).map { it.searchableText() }

    fun text(call: TargetCall): Target? =
        call.arg.takeIf { it.startsWith('"') && it.endsWith('"') }?.let {
            Fold.normalize(it).takeIf(String::isNotBlank)?.let(Target::Text)
        }

    fun time(call: TargetCall): Target? {
        if (',' !in call.arg) return null
        val from = StoryClock.parse(call.arg.substringBefore(',').trim()).getOrNull() ?: return null
        val to = StoryClock.parse(call.arg.substringAfter(',').trim()).getOrNull() ?: return null
        return Target.Time(from, to)
    }

    fun hotspot(call: TargetCall): Target? {
        val asset = call.arg.substringBefore(',').trim()
        val region = call.arg.substringAfter(',').trim()
        val file = call.scope.file
        val known =
            file.blocks("art").any { block ->
                asset in block.strings("assets") && block.children("regions").any { it["id"] == region }
            } ||
                file.blocks("model").any { block ->
                    asset == block["asset"] && block.children("hotspots").any { it["region"] == region }
                }
        return if (known) Target.Hotspot(AssetId(asset), region) else null
    }

    fun pin(call: TargetCall): Target? = PinId(call.arg).takeIf { it in call.scope.pins }?.let(Target::Pin)

    fun info(call: TargetCall): Target? = infoTarget(call.scope.file, call.arg)

    fun thread(call: TargetCall): Target? {
        val known = call.scope.anchors.tree.resolved.threads.threads
        return ThreadId(call.arg).takeIf { it in known }?.let(Target::Thread)
    }

    fun app(call: TargetCall): Target? = AppId(call.arg).takeIf { it in call.scope.apps }?.let(Target::App)

    fun file(call: TargetCall): Target? {
        val directory = call.scope.anchors.directory
        if (directory != null) {
            return AssetId
                .of(call.arg)
                .getOrNull()
                ?.takeIf { it in directory.byId }
                ?.let(Target::File)
        }
        val files = call.scope.file.blocks("doc") + call.scope.file.blocks("log")
        return if (files.any { it["id"] == call.arg }) Target.File(AssetId(call.arg)) else null
    }

    // The document can belong to a different episode. Its upper bound is checked after all seasons bind.
    fun line(call: TargetCall): Target? = numbered(call, "doc", Target::Line)

    fun row(call: TargetCall): Target? = numbered(call, "log", ::LogRowTarget)

    private fun numbered(
        call: TargetCall,
        kind: String,
        build: (AssetId, Int) -> Target,
    ): Target? {
        val id = AssetId.of(call.arg.substringBefore(',').trim()).getOrNull() ?: return null
        val raw = call.arg.substringAfter(',', "").trim()
        if (raw.any { it !in '0'..'9' }) return null
        val number = raw.toIntOrNull()?.takeIf { it >= FIRST_LINE } ?: return null
        val files = call.scope.anchors.directory ?: return null
        return if (files.byId[id]?.link?.key == kind) build(id, number) else null
    }
}

/** Targets are scoped to a single explicitly authored row of one page in this episode. */
internal fun infoTarget(
    file: BindingFile,
    argument: String,
): InfoTarget? {
    val thread = argument.substringBefore(',').trim()
    val row = argument.substringAfter(',', "").trim()
    val page = file.blocks("info").singleOrNull { it["thread"] == thread } ?: return null
    if (row !in InfoPages.rows(page)) return null
    return ThreadId.of(thread).getOrNull()?.let { InfoTarget(it, row) }
}
