package studio.script.cli

import studio.kernel.FlagId
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

internal enum class DiffKind(
    val saveEffect: String,
) {
    SAME("Save continues"),
    TEXT("Save continues"),
    STRUCTURE("Episode restarts with carried state"),
    BREAKING("Writer must decide"),
}

internal object Diff {
    private const val EPISODE_DIGITS = 2
    private const val UNIQUE = 1

    fun write(
        old: Path,
        new: Path,
        output: PrintStream,
    ): Int {
        val previous = read(old)
        val updated = read(new)
        if (previous == null || updated == null) {
            output.appendLine("Unable to verify compiled title packs")
            return CONTENT_ERROR
        }
        for (key in (previous.keys + updated.keys).sortedWith(compareBy({ it.first }, { it.second }))) {
            val later = previous.filterKeys { it.first == key.first && it.second > key.second }.values
            val kind = compare(previous[key], updated[key], later)
            output.appendLine("${key.first}/e${key.second} ${kind.name} · ${kind.saveEffect}")
        }
        return SUCCESS
    }

    fun compare(
        old: EpisodePack?,
        new: EpisodePack?,
        later: Collection<EpisodePack>,
    ): DiffKind {
        if (old == null) return DiffKind.STRUCTURE
        if (new != null &&
            (old == new || (old.header.contentHash.isNotEmpty() && old.header.contentHash == new.header.contentHash))
        ) {
            return DiffKind.SAME
        }
        if (breaksCarry(old, new, later)) return DiffKind.BREAKING
        return if (new != null && sameStructure(old, new)) DiffKind.TEXT else DiffKind.STRUCTURE
    }

    private fun read(directory: Path): Map<Pair<String, Int>, EpisodePack>? {
        val root = directory.toRealPath()
        if (isProtected(root)) return null
        val title =
            TitlePack.decode(readUnder(root, root.resolve("title.pack")) ?: return null).getOrNull() ?: return null
        val packs = linkedMapOf<Pair<String, Int>, EpisodePack>()
        for (season in title.manifest.seasons) {
            for (episode in season.episodes) {
                val number = episode.number.toString().padStart(EPISODE_DIGITS, '0')
                val file = root.resolve("${season.id}/e$number.pack")
                val expectation = PackExpectation(title.manifest.id, season.id, episode.number, title.cast)
                val pack = PackReader.read(readUnder(root, file) ?: return null, expectation).getOrNull() ?: return null
                packs[season.id.value to episode.number] = pack
            }
        }
        return packs
    }

    private fun readUnder(
        root: Path,
        path: Path,
    ): ByteArray? {
        val real = path.toRealPath()
        return if (real.startsWith(root) && !isProtected(real)) Files.readAllBytes(real) else null
    }

    private fun isProtected(path: Path): Boolean = path.any { it.toString().equals("builders", ignoreCase = true) }

    private fun breaksCarry(
        old: EpisodePack,
        new: EpisodePack?,
        later: Collection<EpisodePack>,
    ): Boolean {
        val flagReads =
            later
                .flatMap { pack ->
                    pack.ops.filterIsInstance<Op.JumpUnless>().flatMap { it.expr.flags }
                }.toSet()
        val pinReads =
            later
                .flatMap { pack ->
                    pack.interactions.flatMap { ask -> ask.options.flatMap { it.pins } }
                }.toSet()
        val oldFlags = flagPositions(old)
        val newFlags = flagPositions(new)
        val oldPins = pinPositions(old)
        val newPins = pinPositions(new)
        return flagReads.any { it in oldFlags && oldFlags[it] != newFlags[it] } ||
            pinReads.any { it in oldPins && oldPins[it] != newPins[it] }
    }

    private fun flagPositions(pack: EpisodePack?): Map<FlagId, List<Pair<Int, Int>>> =
        buildMap<FlagId, MutableList<Pair<Int, Int>>> {
            pack?.interactions.orEmpty().forEachIndexed { choice, interaction ->
                interaction.options.forEachIndexed { index, option ->
                    option.flags.forEach { flag -> getOrPut(flag) { mutableListOf() }.add(choice to index) }
                }
            }
        }

    private fun pinPositions(pack: EpisodePack?): Map<PinId, Int> =
        pack
            ?.ops
            .orEmpty()
            .filterIsInstance<Op.Grant>()
            .mapIndexed { index, grant -> grant.pin to index }
            .toMap()

    private fun sameStructure(
        old: EpisodePack,
        new: EpisodePack,
    ): Boolean {
        if (old.ops.map(::opShape) != new.ops.map(::opShape) || reordered(old.ops, new.ops)) return false
        if (old.pins.map { it.id } != new.pins.map { it.id } || old.pages.size != new.pages.size) return false
        if (old.interactions.size != new.interactions.size) return false
        return old.interactions.zip(new.interactions).all { (before, after) ->
            before.present == after.present && before.resolve == after.resolve && before.tool == after.tool &&
                sameOptions(before.options, after.options)
        }
    }

    private fun sameOptions(
        before: List<OptionDef>,
        after: List<OptionDef>,
    ): Boolean =
        before.size == after.size && !reordered(before, after) &&
            before.zip(after).all { (a, b) ->
                a.result == b.result && a.pins == b.pins && a.targets == b.targets && a.flags == b.flags &&
                    a.meters == b.meters &&
                    a.outcome.map(::opShape) == b.outcome.map(::opShape) && !reordered(a.outcome, b.outcome)
            }

    private fun <T> reordered(
        old: List<T>,
        new: List<T>,
    ): Boolean {
        val shared =
            old
                .groupingBy { it }
                .eachCount()
                .filterValues { it == UNIQUE }
                .keys intersect
                new
                    .groupingBy { it }
                    .eachCount()
                    .filterValues { it == UNIQUE }
                    .keys
        return old.filter { it in shared } != new.filter { it in shared }
    }

    @Suppress("CyclomaticComplexMethod")
    private fun opShape(op: Op): String =
        when (op) {
            is Op.Say -> "say:${op.from}:${op.at}:${bodyShape(op.body)}:${op.meta}"
            is Op.Narrate -> "narrate:${op.beats.size}:${op.at}"
            is Op.Scene -> "scene:${op.place}:${op.beats.size}:${op.at}"
            is Op.Lock -> "lock:${op.endsEpisode}:${op.at}"
            is Op.Sys -> "sys:${op.event.kind}:${op.at}"
            is Op.Enter, is Op.Grant, is Op.Ask, is Op.Page, is Op.Hold, is Op.Jump, is Op.JumpUnless -> op.toString()
        }

    private fun bodyShape(body: Body): String =
        when (body) {
            is Body.Text -> "text"
            is Body.Media -> "media:${body.kind}:${body.count}:${body.seconds}:${body.assets}"
            is Body.Doc -> "doc:${body.asset}"
            is Body.Forward -> "forward"
        }
}
