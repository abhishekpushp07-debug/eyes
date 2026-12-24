package studio.script.compiler.bind

import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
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
) {
    internal val options: Map<SourceRef, OptionBinding> =
        buildMap {
            choices.values.forEach { choice ->
                choice.options.forEach { (index, binding) -> put(choice.item.options[index].ref, binding) }
            }
        }
}

public object Binder {
    public fun read(
        source: TitleSource,
        tree: SeasonTree,
    ): Outcome<Map<Int, BindingFile>> {
        val files = mutableMapOf<Int, BindingFile>()
        val errors = mutableListOf<Problem>()
        for (episode in tree.episodes) {
            val name = "seasons/" + tree.season.id + "/e" + episode.number + ".bind.toml"
            val path = source.bindings.find { it == source.titleDir.resolve(name) } ?: continue
            val result = BindingFile.read(path)
            result.getOrNull()?.let { files[episode.number] = it }
            errors.addAll(result.problemsOrEmpty())
        }
        return if (errors.isEmpty()) Outcome.Ok(files) else Outcome.Err(errors)
    }

    public fun bind(
        source: TitleSource,
        tree: SeasonTree,
    ): SeasonTree {
        val result = read(source, tree)
        val files = result.getOrNull() ?: return tree.copy(problems = tree.problems + result.problemsOrEmpty())
        val audio =
            SoundsBinding.read(
                source.titleDir,
                files.values.flatMap { file ->
                    file.blocks("stage").mapNotNull { it["cue"] }
                },
            )
        if (audio is Outcome.Err) return tree.copy(problems = tree.problems + audio.problems)
        val directory = source.fileDeclarations()
        if (directory is Outcome.Err) return tree.copy(problems = tree.problems + directory.problems)
        val bound = apply(tree, files, directory.getOrNull(), ModelFiles(source.titleDir))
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
        val episodes =
            tree.episodes.map { episode ->
                val file = bindings[episode.number]
                if (file == null || episode.ast == null) {
                    episode
                } else {
                    val data = EpisodeBinder(Anchors(tree, episode, directory), file, errors).resolve(assets)
                    episode.copy(bindings = episode.bindings.copy(overrides = data))
                }
            }
        return tree.copy(episodes = episodes, problems = errors)
    }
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

    private fun <T> entries(
        kind: String,
        read: (BindingBlock) -> Pair<SourceRef, T>?,
    ): Map<SourceRef, T> {
        val values = mutableMapOf<SourceRef, T>()
        file.blocks(kind).forEach { block ->
            val (ref, value) = read(block) ?: return@forEach
            if (values.put(ref, value) != null) {
                problems.add(invalid(block.ref, "Duplicate $kind binding", ProblemCode.BIND_DUPLICATE_KEY))
            }
        }
        return values
    }

    private companion object {
        const val FIRST_PAGE = 1
    }

    fun resolve(assets: ModelFiles?): Overrides {
        val choices = entries("choice") { InteractionBinding.read(anchors, it).checked()?.let { b -> b.item.ref to b } }
        val pins = entries("pin") { PinBinding.read(anchors, it).checked()?.let { b -> b.pin.ref to b } }
        val art = entries("art") { ArtBinding.read(anchors, it).checked()?.let { b -> b.item.ref to b } }
        val stages =
            entries("stage") {
                StagingBinding.read(anchors, it, anchors.tree.pacing).checked()?.let { b -> b.item.ref to b }
            }
        val documents =
            listOf("doc", "log", "info").flatMap { kind ->
                file.blocks(kind).mapNotNull { DocBinding.read(anchors, kind, it).checked() }
            }
        val banks = mutableMapOf<Int, List<String>>()
        file.blocks("page").forEach {
            val index = it["index"]?.toIntOrNull()
            if (index == null || index < FIRST_PAGE || it.strings("bank").isEmpty()) {
                problems.add(invalid(it.ref, "Expected a one-based page index and word bank"))
            } else {
                banks[index.dec()] = it.strings("bank")
            }
        }
        val checked = targets(choices.values, documents)
        val models = models(pins, assets)
        val data = Overrides(checked.choices, checked.targets, pins, art, stages, documents, banks, models)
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
