package studio.script.compiler.bind

import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.model.ir.ClaimId
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target

public class TargetBinding(
    private val anchors: Anchors,
    private val file: BindingFile,
    private val apps: Set<AppId> = anchors.tree.apps,
) {
    public fun resolve(choice: InteractionBinding): Outcome<Map<Int, List<Target>>> {
        val block = choice.block
        val tool = block["tool"] ?: anchors.tree.vocab.toolFor(choice.item.prompt)
        if (tool == "compare" && block["form"] == null) return Outcome.Ok(emptyMap())
        val cases = GroundsBinding(choice) { parse(it, block, ROOT) }
        val parsed = if (tool == "case") cases.resolve() else collectTargets(choice, tool)
        val results = parsed.getOrNull() ?: return parsed
        val issue =
            when (tool) {
                "compare" -> block.checkComparison(results, file, anchors)
                "case", "cross" -> block.checkArgument(results, anchors)
                else -> null
            }
        return if (issue == null) Outcome.Ok(results) else Outcome.Err(listOf(issue))
    }

    private fun collectTargets(
        choice: InteractionBinding,
        tool: String?,
    ): Outcome<Map<Int, List<Target>>> {
        val block = choice.block
        val assigned = mutableMapOf<Target, Int>()
        val results = mutableMapOf<Int, List<Target>>()
        for ((index, option) in choice.options) {
            val resolved =
                option.targets.map { raw ->
                    if (tool == "compare" && block.wrongImage(raw.trim())) {
                        return Outcome.Err(
                            listOf(invalid(block.ref, "Wrong tapped image", ProblemCode.BIND_COMPARE_WRONG_IMAGE)),
                        )
                    }
                    val target =
                        parse(raw.trim(), block, ROOT)
                            ?: return Outcome.Err(listOf(invalid(block.ref, "Unknown or malformed target $raw")))
                    val prior = assigned.put(target, index)
                    if (prior != null && prior != index) {
                        val problem =
                            invalid(block.ref, "Two options share a target", ProblemCode.BIND_TARGET_SHARED)
                        return Outcome.Err(listOf(problem))
                    }
                    target
                }
            results[index] = resolved.distinct()
        }
        return Outcome.Ok(results)
    }

    private fun sequence(
        arg: String,
        block: BindingBlock,
        depth: Int,
    ): Target.Sequence? {
        val parts = split(arg)
        val open = parts.lastOrNull() == "*"
        val values = if (open) parts.dropLast(ONE) else parts
        if (open && values.size < MIN_SEQUENCE) return null
        return Target.Sequence(values.map { parse(it, block, depth.inc()) ?: return null }, open)
    }

    private fun against(
        arg: String,
        block: BindingBlock,
        depth: Int,
    ): Target.Against? {
        val parts = split(arg)
        if (parts.size != PAIR || !CLAIM.matches(parts.first())) return null
        val target = parse(parts.last(), block, depth.inc()) ?: return null
        return Target.Against(ClaimId(parts.first()), target)
    }

    private fun parse(
        raw: String,
        block: BindingBlock,
        depth: Int,
    ): Target? {
        if (depth > MAX_DEPTH || !raw.endsWith(')')) return null
        val kind = raw.substringBefore('(')
        val arg = raw.substringAfter('(').removeSuffix(")").trim()
        return when (kind) {
            "sequence" -> {
                sequence(arg, block, depth)
            }

            "against" -> {
                against(arg, block, depth)
            }

            "message" -> {
                message(raw, block)
            }

            "text" -> {
                text(arg)
            }

            "hotspot" -> {
                hotspot(arg)
            }

            "time" -> {
                interval(arg)
            }

            else -> {
                reference(kind, arg)
            }
        }
    }

    private fun message(
        raw: String,
        block: BindingBlock,
    ): Target? {
        val message = anchors.at(raw, block.ref).getOrNull() as? Item.Message ?: return null
        val thread = raw.substringAfter('(').substringBefore(',').trim()
        return Target.Message(ThreadId(thread), Fold.normalize(message.text))
    }

    private fun text(arg: String): Target? =
        arg.takeIf { it.startsWith('"') && it.endsWith('"') }?.let {
            Fold.normalize(it).takeIf(String::isNotBlank)?.let(Target::Text)
        }

    private fun interval(arg: String): Target? {
        if (',' !in arg) return null
        val from = StoryClock.parse(arg.substringBefore(',').trim()).getOrNull() ?: return null
        val to = StoryClock.parse(arg.substringAfter(',').trim()).getOrNull() ?: return null
        return Target.Time(from, to)
    }

    private fun reference(
        kind: String,
        arg: String,
    ): Target? =
        when (kind) {
            "pin" -> {
                PinId(arg).takeIf { it in anchors.tree.pins.pins }?.let(Target::Pin)
            }

            "info" -> {
                infoTarget(file, arg)
            }

            "thread" -> {
                ThreadId(arg).takeIf { it in anchors.tree.resolved.threads.threads }?.let(Target::Thread)
            }

            "app" -> {
                AppId(arg).takeIf { it in apps }?.let(Target::App)
            }

            "file" -> {
                val directory = anchors.directory
                if (directory != null) {
                    AssetId
                        .of(arg)
                        .getOrNull()
                        ?.takeIf { it in directory.byId }
                        ?.let(Target::File)
                } else {
                    AssetId(arg)
                        .takeIf {
                            (file.blocks("doc") + file.blocks("log")).any { b -> b["id"] == arg }
                        }?.let(Target::File)
                }
            }

            "line", "row" -> {
                fileRow(kind, arg)
            }

            else -> {
                null
            }
        }

    private fun fileRow(
        kind: String,
        arg: String,
    ): Target? {
        val id = AssetId.of(arg.substringBefore(',').trim()).getOrNull() ?: return null
        val raw = arg.substringAfter(',', "").trim()
        if (raw.any { it !in '0'..'9' }) return null
        val number = raw.toIntOrNull() ?: return null
        val entry = anchors.directory?.byId?.get(id) ?: return null
        if (number < FIRST_LINE) return null
        if (kind == "row") return LogRowTarget(id, number).takeIf { entry.link.key == "log" }
        if (entry.link.key != "doc") return null
        // The document can belong to a different episode. Its upper bound is checked after all seasons bind.
        return Target.Line(id, number)
    }

    private fun hotspot(arg: String): Target? {
        val asset = arg.substringBefore(',').trim()
        val region = arg.substringAfter(',').trim()
        val known =
            file.blocks("art").any { block ->
                asset in block.strings("assets") && block.children("regions").any { it["id"] == region }
            } ||
                file.blocks("model").any { block ->
                    asset == block["asset"] && block.children("hotspots").any { it["region"] == region }
                }
        return if (known) Target.Hotspot(AssetId(asset), region) else null
    }

    private fun split(input: String): List<String> {
        var depth = ROOT
        var start = input.indices.first
        var quote = false
        val parts = mutableListOf<String>()
        for ((i, c) in input.withIndex()) {
            if (c == '"') quote = !quote
            if (quote) continue
            when (c) {
                '(' -> {
                    depth++
                }

                ')' -> {
                    depth--
                }

                ',' -> {
                    if (depth == ROOT) {
                        parts.add(input.substring(start, i).trim())
                        start = i.inc()
                    }
                }
            }
        }
        parts.add(input.substring(start).trim())
        return parts
    }

    private companion object {
        val CLAIM = Regex("[A-Za-z0-9]+(?:[-_][A-Za-z0-9]+)*")
        const val ONE = 1
        const val PAIR = 2
        const val MIN_SEQUENCE = 2
        const val FIRST_LINE = 1
        const val ROOT = 0
        const val MAX_DEPTH = 16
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
