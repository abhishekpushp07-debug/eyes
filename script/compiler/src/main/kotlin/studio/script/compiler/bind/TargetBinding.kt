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
import studio.script.model.ir.Target

public class TargetBinding(
    private val anchors: Anchors,
    private val file: BindingFile,
    private val apps: Set<AppId> = emptySet(),
) {
    public fun resolve(choice: InteractionBinding): Outcome<Map<Int, List<Target>>> {
        val assigned = mutableMapOf<Target, Int>()
        val results = mutableMapOf<Int, List<Target>>()
        for ((index, option) in choice.options) {
            val resolved =
                option.targets.map { raw ->
                    val target =
                        parse(raw.trim(), choice.block, 0)
                            ?: return Outcome.Err(listOf(invalid(choice.block.ref, "Unknown or malformed target $raw")))
                    val prior = assigned.put(target, index)
                    if (prior != null && prior != index) {
                        val problem =
                            invalid(choice.block.ref, "Two options share a target", ProblemCode.BIND_TARGET_SHARED)
                        return Outcome.Err(listOf(problem))
                    }
                    target
                }
            results[index] = resolved.distinct()
        }
        return Outcome.Ok(results)
    }

    private fun parse(
        raw: String,
        block: BindingBlock,
        depth: Int,
    ): Target? {
        if (depth > MAX_DEPTH || !raw.endsWith(')')) return null
        val kind = raw.substringBefore('(')
        val arg = raw.substringAfter('(').dropLast(1).trim()
        return when (kind) {
            "sequence" -> {
                val items = split(arg).map { parse(it, block, depth.inc()) ?: return null }
                Target.Sequence(items)
            }

            "message" -> {
                val message = anchors.at(raw, block.ref).getOrNull() as? Item.Message ?: return null
                Target.Message(ThreadId(arg.substringBefore(',').trim()), Fold.normalize(message.text))
            }

            "text" -> {
                arg.takeIf { it.startsWith('"') && it.endsWith('"') }?.let {
                    Fold.normalize(it).takeIf(String::isNotBlank)?.let(Target::Text)
                }
            }

            "hotspot" -> {
                hotspot(arg)
            }

            "time" -> {
                val from = StoryClock.parse(arg.substringBefore(',').trim()).getOrNull() ?: return null
                val to = StoryClock.parse(arg.substringAfter(',').trim()).getOrNull() ?: return null
                Target.Time(from, to)
            }

            else -> {
                reference(kind, arg)
            }
        }
    }

    private fun reference(
        kind: String,
        arg: String,
    ): Target? =
        when (kind) {
            "pin" -> {
                PinId(arg).takeIf { it in anchors.tree.pins.pins }?.let(Target::Pin)
            }

            "thread" -> {
                ThreadId(arg).takeIf { it in anchors.tree.resolved.threads.threads }?.let(Target::Thread)
            }

            "app" -> {
                AppId(arg).takeIf { it in apps }?.let(Target::App)
            }

            "file" -> {
                AssetId(arg)
                    .takeIf {
                        (file.blocks("doc") + file.blocks("log")).any { b ->
                            b["id"] == arg
                        }
                    }?.let(Target::File)
            }

            else -> {
                null
            }
        }

    private fun hotspot(arg: String): Target? {
        val asset = arg.substringBefore(',').trim()
        val region = arg.substringAfter(',').trim()
        val known =
            file.blocks("art").any { block ->
                asset in block.strings("assets") && block.children("regions").any { it["id"] == region }
            }
        return if (known) Target.Hotspot(AssetId(asset), region) else null
    }

    private fun split(input: String): List<String> {
        var depth = 0
        var start = 0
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
                    if (depth == 0) {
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
        const val MAX_DEPTH = 16
    }
}
