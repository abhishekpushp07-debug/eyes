package studio.script.compiler.report

import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Binder
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ContactKind
import java.nio.file.Files
import java.nio.file.Path

/** Writer work is kept in a local build report. */
public object WritingBrief {
    public fun write(
        source: TitleSource,
        seasons: List<SeasonTree>,
        directory: Path,
    ): List<String> {
        val items = items(source, seasons)
        Files.createDirectories(directory)
        Files.writeString(
            directory.resolve("writing-brief.md"),
            buildString {
                appendLine("# Writing brief")
                appendLine()
                items.forEach { appendLine("- $it") }
            },
        )
        return items
    }

    @Suppress("CyclomaticComplexMethod")
    public fun items(
        source: TitleSource,
        seasons: List<SeasonTree>,
    ): List<String> =
        buildList {
            val speakers = seasons.flatMap { it.resolved.speakers.values }.toSet()
            val defaults = source.cast.contacts.filter { it.brushOffs.isEmpty() || it.exhausted.isNullOrBlank() }
            for (contact in defaults.filter { it.id in speakers }) {
                val missing =
                    listOfNotNull(
                        "brush-off lines".takeIf { contact.brushOffs.isEmpty() },
                        "an exhausted line".takeIf { contact.exhausted.isNullOrBlank() },
                    )
                add("Write ${missing.joinToString(" and ")} for ${contact.name} to replace the engine defaults.")
            }
            val defaultIds = defaults.filterNot { it.kind == ContactKind.ME }.map { it.id }.toSet()
            for (tree in seasons) {
                val bound = Binder.read(source, tree).getOrNull().orEmpty()
                for (episode in tree.episodes) {
                    addAll(episodeItems(episode, tree, defaultIds))
                    val file = bound[episode.number] ?: continue
                    val docs = file.blocks("doc").mapNotNull { it["id"] }.toSet()
                    for (pin in episode.bindings.overrides.pins.values) {
                        val id =
                            pin.source
                                ?.takeIf { it.startsWith("file(") }
                                ?.substringAfter('(')
                                ?.substringBefore(')')
                        if (id != null &&
                            id !in docs
                        ) {
                            add("Write the document `$id` referenced by an Episode ${episode.number} pin.")
                        }
                    }
                    for (question in file.questions) {
                        add(
                            "Resolve the open binding question for Episode ${episode.number} · $question",
                        )
                    }
                }
            }
        }

    private fun episodeItems(
        episode: SeasonEpisode,
        tree: SeasonTree,
        defaults: Set<studio.kernel.ContactId>,
    ): List<String> =
        buildList {
            val overrides = episode.bindings.overrides
            val artTargets =
                episode.notes.art
                    .map { it.target }
                    .toSet()
            for (item in episode.ast?.items.orEmpty()) {
                val where = "Episode ${episode.number}, line ${item.ref.line}"
                val media = episode.media[item.ref]?.media.orEmpty()
                if (media.filterIsInstance<Media.Voice>().any {
                        it.transcript.isNullOrBlank()
                    }
                ) {
                    add("Write a voice transcript for $where.")
                }
                val art = overrides.art[item.ref]
                val image =
                    item.ref in artTargets ||
                        media.any { it is Media.Photo || it is Media.Screenshot || it is Media.Scan }
                if (image && art?.alt.isNullOrBlank()) add("Write alternative text for the image at $where.")
                if (needsProofReply(
                        item,
                        tree,
                        defaults,
                    )
                ) {
                    add("Write a reply for an unplanned pin at the proof moment in $where.")
                }
            }
        }

    private fun needsProofReply(
        item: Item,
        tree: SeasonTree,
        defaults: Set<studio.kernel.ContactId>,
    ): Boolean {
        val choice = item as? Item.Choice ?: return false
        if (choice.options.none { it.pins.isNotEmpty() }) return false
        val context = tree.resolved.contexts[item.ref] as? Context.InThread ?: return defaults.isNotEmpty()
        return tree.resolved.threads.threads[context.id]
            ?.members
            .orEmpty()
            .any { it in defaults }
    }
}
