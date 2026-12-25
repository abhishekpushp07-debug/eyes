package studio.script.cli

import studio.kernel.FlagId
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.StructureHash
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
    private const val FIRST_OPTION = 0
    private const val EPISODE_DIGITS = 2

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
            output.appendLine(describe(key, previous[key], updated[key], later))
        }
        return SUCCESS
    }

    fun describe(
        key: Pair<String, Int>,
        old: EpisodePack?,
        new: EpisodePack?,
        later: Collection<EpisodePack>,
    ): String {
        val moved = movedQuestions(old, new)
        val kind = compare(old, new, later, moved)
        val episode = "${key.first}/e${key.second}"
        val line = "$episode ${kind.name} · ${kind.saveEffect}"
        if (moved.isEmpty()) return line
        val number = key.second.toString().padStart(EPISODE_DIGITS, '0')
        return "$line · ${key.first}/e$number.pack · " + moved.joinToString(", ") { "question $it" }
    }

    fun compare(
        old: EpisodePack?,
        new: EpisodePack?,
        later: Collection<EpisodePack>,
        moved: List<Int> = movedQuestions(old, new),
    ): DiffKind {
        if (old == null) return DiffKind.STRUCTURE
        if (old == new) return DiffKind.SAME
        if (moved.isNotEmpty() || breaksCarry(old, new, later)) return DiffKind.BREAKING
        return if (new != null && StructureHash.of(old) == StructureHash.of(new)) DiffKind.TEXT else DiffKind.STRUCTURE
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
        val inserted = new?.let { insertedAnswerPositions(old, it) }
        return flagReads.any { flag ->
            val before = oldFlags[flag] ?: return@any false
            val projected = if (inserted == null) before else before.map(inserted::getValue)
            projected != newFlags[flag]
        } || pinReads.any { it in oldPins && oldPins[it] != newPins[it] }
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

    private fun insertedAnswerPositions(
        old: EpisodePack,
        new: EpisodePack,
    ): Map<Pair<Int, Int>, Pair<Int, Int>>? {
        val candidates = new.interactions.withIndex().iterator()
        return buildMap {
            for ((index, before) in old.interactions.withIndex()) {
                val match =
                    candidates.asSequence().firstNotNullOfOrNull { (after, candidate) ->
                        if (candidate.prompt != before.prompt) return@firstNotNullOfOrNull null
                        orderedAnswers(before.options, candidate.options)?.let { after to it }
                    } ?: return null
                val (after, answers) = match
                for ((option, updated) in answers.withIndex()) put(index to option, after to updated)
            }
        }
    }

    private fun orderedAnswers(
        old: List<OptionDef>,
        new: List<OptionDef>,
    ): List<Int>? {
        var next = FIRST_OPTION
        return old.map { answer ->
            val found =
                (next until new.size).firstOrNull {
                    val candidate = new[it]
                    candidate.label == answer.label && candidate.flags == answer.flags
                } ?: return null
            next = found.inc()
            found
        }
    }

    private fun movedQuestions(
        old: EpisodePack?,
        new: EpisodePack?,
    ): List<Int> {
        if (old == null || new == null || insertedAnswerPositions(old, new) != null) return emptyList()
        return old.interactions.zip(new.interactions).mapIndexedNotNull { index, (before, after) ->
            val labels = before.options.map { it.label }
            val moved =
                after.options.withIndex().any { (i, answer) ->
                    answer.label != labels.getOrNull(i) && answer.label in labels
                }
            if (moved) index.inc() else null
        }
    }
}
