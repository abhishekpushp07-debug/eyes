package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.Target

@Suppress("LongParameterList")
public data class Overrides(
    val choices: Map<SourceRef, InteractionBinding> = emptyMap(),
    val targets: Map<SourceRef, List<Target>> = emptyMap(),
    val pins: Map<SourceRef, PinBinding> = emptyMap(),
    val art: Map<SourceRef, ArtBinding> = emptyMap(),
    val stage: Map<SourceRef, StagingBinding> = emptyMap(),
    val documents: List<DocBinding> = emptyList(),
    val banks: Map<Int, List<String>> = emptyMap(),
) {
    internal val options: Map<SourceRef, OptionBinding> =
        buildMap {
            choices.values.forEach { choice ->
                choice.options.forEach { (index, binding) -> put(choice.item.options[index].ref, binding) }
            }
        }
}

public object Binder {
    private const val FIRST_LINE = 1

    public fun read(
        source: TitleSource,
        tree: SeasonTree,
    ): Outcome<Map<Int, BindingFile>> {
        val files = mutableMapOf<Int, BindingFile>()
        val problems = mutableListOf<Problem>()
        val expected =
            source.manifest.seasons
                .flatMap { season ->
                    season.episodes.map { episode ->
                        val file = source.titleDir.resolve("seasons/${season.id}/e${episode.number}.bind.toml")
                        file to (season.id to episode.number)
                    }
                }.toMap()
        for (path in source.bindings) {
            val owner = expected[path]
            if (owner == null) {
                val ref = SourceRef(source.titleDir.relativize(path).toString(), FIRST_LINE)
                problems.add(
                    Problem(ProblemCode.BIND_INVALID, Severity.WARNING, "No episode uses this binding file", ref),
                )
            } else if (owner.first == tree.season.id) {
                val result = BindingFile.read(path)
                result.getOrNull()?.let { files[owner.second] = it }
                problems.addAll(result.problemsOrEmpty())
            }
        }
        return if (problems.any { it.severity == Severity.ERROR }) {
            Outcome.Err(
                problems,
            )
        } else {
            Outcome.Ok(files, problems)
        }
    }

    public fun bind(
        source: TitleSource,
        tree: SeasonTree,
    ): SeasonTree {
        val result = read(source, tree)
        val checked = tree.copy(problems = tree.problems + result.problemsOrEmpty())
        val files = result.getOrNull() ?: return checked
        val directory = source.fileDeclarations()
        if (directory is Outcome.Err) return checked.copy(problems = checked.problems + directory.problems)
        return apply(checked, files, directory.getOrNull())
    }

    public fun apply(
        tree: SeasonTree,
        bindings: Map<Int, BindingFile>,
    ): SeasonTree = apply(tree, bindings, null)

    private fun apply(
        tree: SeasonTree,
        bindings: Map<Int, BindingFile>,
        directory: FileDeclarations?,
    ): SeasonTree {
        if (bindings.isEmpty()) return tree
        val errors = tree.problems.toMutableList()
        val episodes =
            tree.episodes.map { episode ->
                val file = bindings[episode.number]
                if (file == null || episode.ast == null) {
                    episode
                } else {
                    val data = EpisodeBinder(Anchors(tree, episode, directory), file, errors).resolve()
                    episode.copy(bindings = episode.bindings.copy(overrides = data))
                }
            }
        return tree.copy(episodes = episodes, problems = errors)
    }
}

internal fun DocBinding.duplicateIssue(): Problem {
    val message = if (kind == "info") "Duplicate info page for this thread" else "Duplicate $kind binding"
    return invalid(block.ref, message, ProblemCode.BIND_DUPLICATE_KEY)
}

private class EpisodeBinder(
    val anchors: Anchors,
    val file: BindingFile,
    val problems: MutableList<Problem>,
) {
    private fun <T> Outcome<T>.checked(): T? {
        problems.addAll(problemsOrEmpty())
        return getOrNull()
    }

    private fun <K, T> entries(
        kind: String,
        read: (BindingBlock) -> Pair<K, T>?,
    ): Map<K, T> {
        val values = mutableMapOf<K, T>()
        file.blocks(kind).forEach { block ->
            val (key, value) = read(block) ?: return@forEach
            if (values.put(key, value) != null) {
                problems.add(invalid(block.ref, "Duplicate $kind binding", ProblemCode.BIND_DUPLICATE_KEY))
            }
        }
        return values
    }

    private companion object {
        const val FIRST_PAGE = 1
    }

    fun resolve(): Overrides {
        val choices = entries("choice") { InteractionBinding.read(anchors, it).checked()?.let { b -> b.item.ref to b } }
        val pins = entries("pin") { PinBinding.read(anchors, it).checked()?.let { b -> b.pin.ref to b } }
        val art = entries("art") { ArtBinding.read(anchors, it).checked()?.let { b -> b.item.ref to b } }
        val stages =
            entries("stage") {
                StagingBinding.read(anchors, it, anchors.tree.pacing).checked()?.let { b -> b.item.ref to b }
            }
        val documents = listOf("doc", "log", "info").flatMap(::readDocuments)
        val banks = pageBanks()
        val checked = targets(choices.values, documents)
        val data = Overrides(checked.choices, checked.targets, pins, art, stages, documents, banks)
        problems.addAll(data.comparisons())
        return data
    }

    // Keep every source block so independent page projection can also reject duplicate threads.
    private fun readDocuments(kind: String): List<DocBinding> {
        val seen = mutableSetOf<String>()
        return file.blocks(kind).mapNotNull { block ->
            val document = DocBinding.read(anchors, kind, block).checked() ?: return@mapNotNull null
            if (!seen.add(document.id)) problems.add(document.duplicateIssue())
            document
        }
    }

    private fun pageAnswers(): List<Set<String>> {
        val pages = mutableListOf<MutableSet<String>>()
        for ((index, item) in anchors.items.withIndex()) {
            if (item !is Item.LedgerLine) continue
            if (anchors.items.getOrNull(index.dec()) !is Item.LedgerLine) pages.add(mutableSetOf())
            pages.last().addAll(item.answers)
        }
        return pages
    }

    private fun pageBanks(): Map<Int, List<String>> {
        if (file.blocks("page").isEmpty()) return emptyMap()
        val pages = pageAnswers()
        return entries("page") { block ->
            val number = block["index"]?.toIntOrNull()
            val bank = block.strings("bank")
            when {
                number == null || number !in FIRST_PAGE..pages.size -> {
                    problems.add(invalid(block.ref, "No page numbered $number in this episode"))
                    null
                }

                bank.isEmpty() || !bank.containsAll(pages[number.dec()]) -> {
                    problems.add(invalid(block.ref, "Include every answer in the word bank for page $number"))
                    null
                }

                else -> {
                    number.dec() to bank
                }
            }
        }
    }

    private fun targets(
        choices: Collection<InteractionBinding>,
        documents: List<DocBinding>,
    ): BoundTargets {
        val parser = TargetBinding(anchors, file, anchors.tree.apps)
        val clocks = ClockBinding(anchors, documents)
        val byChoice = mutableMapOf<SourceRef, InteractionBinding>()
        val byOption = mutableMapOf<SourceRef, List<Target>>()
        choices.forEach { choice ->
            val checked = clocks.resolve(choice, parser).checked()
            byChoice[choice.item.ref] = checked?.choice ?: choice
            checked?.targets?.forEach { (index, targets) ->
                if (targets.isNotEmpty()) byOption[choice.item.options[index].ref] = targets
            }
        }
        return BoundTargets(byChoice, byOption)
    }
}

private class BoundTargets(
    val choices: Map<SourceRef, InteractionBinding>,
    val targets: Map<SourceRef, List<Target>>,
)
