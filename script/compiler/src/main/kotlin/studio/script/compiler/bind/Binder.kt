package studio.script.compiler.bind

import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.film.FILM_TOOL
import studio.script.compiler.film.FilmChoices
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
    val models: Map<SourceRef, BoundModel> = emptyMap(),
    val sounds: JsonObject? = null,
    val file: BindingFile? = null,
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
    ): Outcome<Map<Int, BindingFile>> = read(source, tree, StoryTables.all)

    private fun read(
        source: TitleSource,
        tree: SeasonTree,
        tables: StoryTables,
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
                val result = BindingFile.read(path, tables)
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
    ): SeasonTree = bind(source, tree, StoryTables.all)

    internal fun bind(
        source: TitleSource,
        tree: SeasonTree,
        tables: StoryTables,
    ): SeasonTree {
        val result = read(source, tree, tables)
        val checked = tree.copy(problems = tree.problems + result.problemsOrEmpty())
        val files = result.getOrNull() ?: return checked
        val audio =
            SoundsBinding.read(
                source.titleDir,
                files.values.flatMap { file ->
                    file.blocks("stage").mapNotNull { it["cue"] }
                },
            )
        if (audio is Outcome.Err) return checked.copy(problems = checked.problems + audio.problems)
        val directory = source.fileDeclarations()
        if (directory is Outcome.Err) return checked.copy(problems = checked.problems + directory.problems)
        val bound = apply(checked, files, directory.getOrNull(), ModelFiles(source.titleDir))
        val sounds = audio.getOrNull()?.overrides ?: return bound
        return bound.copy(
            episodes =
                bound.episodes.map { episode ->
                    val bindings = episode.bindings
                    episode.copy(bindings = bindings.copy(overrides = bindings.overrides.copy(sounds = sounds)))
                },
        )
    }

    public fun apply(
        tree: SeasonTree,
        bindings: Map<Int, BindingFile>,
    ): SeasonTree = apply(tree, bindings, null, null)

    private fun apply(
        tree: SeasonTree,
        bindings: Map<Int, BindingFile>,
        directory: FileDeclarations?,
        assets: ModelFiles?,
    ): SeasonTree {
        if (bindings.isEmpty()) return tree
        val errors = tree.problems.toMutableList()
        val registers = mutableListOf<DocBinding>()
        val episodes =
            tree.episodes.map { episode ->
                val file = bindings[episode.number]
                if (file == null || episode.ast == null) {
                    episode
                } else {
                    val anchors = Anchors(tree, episode, directory)
                    val data = EpisodeBinder(anchors, file, errors, registers.toList()).resolve(assets)
                    registers += data.documents.filter { it.kind == "log" }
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
    /** Of the episodes before this one. */
    val registers: List<DocBinding> = emptyList(),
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

    fun resolve(assets: ModelFiles?): Overrides {
        val forms = ClauseBinding(anchors, file)
        val choices =
            entries("choice") {
                InteractionBinding.read(anchors, forms.opened(it)).checked()?.let { b -> b.item.ref to b }
            }
        val pins = entries("pin") { PinBinding.read(anchors, it).checked()?.let { b -> b.pin.ref to b } }
        val art = entries("art") { ArtBinding.read(anchors, it).checked()?.let { b -> b.item.ref to b } }
        val stages =
            entries("stage") {
                StagingBinding.read(anchors, it, anchors.tree.pacing).checked()?.let { b -> b.item.ref to b }
            }
        val documents = listOf("doc", "log", "info").flatMap(::readDocuments)
        val banks = pageBanks()
        val checked = targets(choices.values, documents)
        val models = models(pins, assets)
        val calls = checked.choices.mapValues { (_, choice) -> choice.onThePhone(problems) }
        val data = Overrides(calls, checked.targets, pins, art, stages, documents, banks, models, file = file)
        problems.addAll(data.comparisons())
        return data
    }

    private fun models(
        pins: Map<SourceRef, PinBinding>,
        assets: ModelFiles?,
    ): Map<SourceRef, BoundModel> {
        val models = entries("model") { bindModel(anchors, it, assets).checked() }
        for ((ref, pin) in pins) {
            val asset = pin.model ?: continue
            if (models[ref]
                    ?.binding
                    ?.source
                    ?.asset
                    ?.value != asset
            ) {
                problems.add(invalid(pin.block.ref, ModelIssue.BIND_MODEL_NO_STILLS.name))
            }
        }
        return models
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
        val clocks = ClockBinding(anchors, documents + registers)
        val films = FilmChoices(file)
        val byChoice = mutableMapOf<SourceRef, InteractionBinding>()
        val byOption = mutableMapOf<SourceRef, List<Target>>()
        choices.forEach { choice ->
            // Without a film in the file yet the question is a list of answers, as every tool is that nobody has bound.
            val shown = choice.block["artifact"] != null || file.blocks("film").isNotEmpty()
            val film = choice.block["tool"] == FILM_TOOL && shown
            val checked = (if (film) films.resolve(choice, parser) else clocks.resolve(choice, parser)).checked()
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
