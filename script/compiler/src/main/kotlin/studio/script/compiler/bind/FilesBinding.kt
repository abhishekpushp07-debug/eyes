package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.CheckedSeason
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.PhoneCast
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Op
import studio.script.model.ir.Target

/**
 * Resolve once the final operation indices and every season's binding blocks are available. A release needs the pages
 * of every document up to the [last] episode of its season, and every build the pictures. The cut takes the others out
 * with their file.
 */
internal fun TitleSource.bindFiles(
    seasons: List<CheckedSeason>,
    assets: AssetManifest,
    release: Boolean,
    last: Map<SeasonId, Int> = emptyMap(),
): Outcome<FileDirectory?> =
    fileDeclarations().flatMap { directory ->
        val holds = { at: FileOrigin -> at.episode <= (last[at.season] ?: Int.MAX_VALUE) }
        if (directory ==
            null
        ) {
            Outcome.Ok(null)
        } else {
            FileResolver(directory, seasons, assets, release, phones, holds).resolve()
        }
    }

private data class LocatedBlock(
    val origin: FileOrigin,
    val doc: DocBinding,
)

private class FileResolver(
    private val directory: FileDeclarations,
    private val seasons: List<CheckedSeason>,
    private val assets: AssetManifest,
    private val release: Boolean,
    private val phones: PhoneCast?,
    private val holds: (FileOrigin) -> Boolean,
) {
    private val problems = mutableListOf<Problem>()
    private val warnings = mutableListOf<Problem>()
    private val bindings =
        seasons
            .flatMap { season ->
                season.tree.episodes.flatMap { episode ->
                    val origin = FileOrigin(season.tree.season.id, episode.number)
                    episode.bindings.overrides.documents
                        .map { LocatedBlock(origin, it) }
                }
            }.groupBy { it.doc.kind to it.doc.id }

    fun resolve(): Outcome<FileDirectory> {
        val files = directory.files.mapNotNull(::resolve)
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        val entries = files.associateBy(FileDef::id)
        for (episode in seasons.flatMap { it.tree.episodes }) {
            val written = episode.bindings.overrides
            // `recording(..)` names a voice note that has a bench. It never lies in a folder.
            val notes =
                written.file
                    ?.blocks("bench")
                    .orEmpty()
                    .mapNotNull { it["note"] }
            for ((ref, targets) in written.targets) {
                if (targets.any { (it as? Target.File)?.id?.value !in notes && !entries.containsTarget(it) }) {
                    missing(ref, "Check the file ID and one-based document line")
                }
            }
        }
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        return Outcome.Ok(FileDirectory(directory.folders, files), warnings)
    }

    private fun resolve(entry: FileEntry): FileDef? {
        val ref = directory.ref("${entry.path}.${entry.link.key}")
        val opens = seasons.firstNotNullOfOrNull { season -> entry.opensIn(season.tree, phones)?.let { season.at(it) } }
        val source = content(entry) ?: unpainted(entry, opens)
        if (source == null) return missing(ref, "Expected one matching file source")
        if (source is FileContent.Document && source.lineCount == EMPTY && release && holds(source.origin)) {
            return missing(ref, "Supply the document pages before release")
        }
        source.origin()?.let { early(ref, it, opens) }
        val at = directory.ref("${entry.path}.visibleFrom")
        val visibility = visibility(entry.gate, at) ?: return missing(at, "Expected one matching pin or episode anchor")
        return FileDef(entry.id, entry.details, source, visibility)
    }

    private fun content(entry: FileEntry): FileContent? {
        val id = entry.link.value
        return when (entry.link.key) {
            "thread" -> {
                val thread = ThreadId.of(id).getOrNull() ?: return null
                if (seasons.none { thread in it.tree.resolved.threads.threads }) return null
                FileContent.OldChat(thread)
            }

            "image" -> {
                assets.resolveImage(id)
            }

            else -> {
                record(entry.link)
            }
        }
    }

    /** A photo without any file may still wait when the build ends before it opens. */
    private fun unpainted(
        entry: FileEntry,
        opens: FileOrigin?,
    ): FileContent? {
        val waits = entry.link.key == "image" && opens != null && !holds(opens)
        if (!waits || assets.files.any { it.id == entry.link.value }) return null
        return AssetId.of(entry.link.value).getOrNull()?.let(FileContent::Image)
    }

    private fun CheckedSeason.at(episode: Int) = FileOrigin(tree.season.id, episode)

    private fun FileContent.origin(): FileOrigin? =
        when (this) {
            is FileContent.Document -> origin
            is FileContent.Log -> origin
            else -> null
        }

    private fun FileOrigin.isBefore(other: FileOrigin): Boolean {
        val order = seasons.map { it.tree.season.id }
        return compareValuesBy(this, other, { order.indexOf(it.season) }, { it.episode }) < EMPTY
    }

    private fun record(link: FileLink): FileContent? {
        val id = link.value
        val match = bindings[link.key to id]?.singleOrNull() ?: return null
        if (link.key == "log") return FileContent.Log(id, match.origin)
        val pages = match.doc.block.strings("pages")
        val lines = if (pages.all(String::isBlank)) EMPTY else pages.sumOf { it.lineSequence().count() }
        return FileContent.Document(id, match.origin, lines)
    }

    private fun visibility(
        gate: FileGate,
        ref: SourceRef,
    ): FileVisibility? =
        when (gate) {
            FileGate.Always -> {
                FileVisibility.Always
            }

            is FileGate.Pin -> {
                seasons.singleOrNull { gate.id in it.tree.pins.pins }?.let {
                    FileVisibility.Granted(gate.id, it.tree.season.id)
                }
            }

            is FileGate.Point -> {
                seasons.fileAnchor(gate, ref)
            }
        }

    /** The words of a paper lie in the pack of the episode that writes them. A draft hears of it, a release stops. */
    private fun early(
        ref: SourceRef,
        written: FileOrigin,
        opens: FileOrigin?,
    ) {
        if (opens == null || !written.isBefore(opens)) return
        val why = "Its words stand in an earlier episode than the one that opens it, so they could be read too soon"
        val found =
            invalid(ref, "$why. Move its block into e${opens.episode}.bind.toml", ProblemCode.BIND_FILE_TARGET_MISSING)
        if (release) problems.add(found) else warnings.add(found.copy(severity = Severity.WARNING))
    }

    private fun missing(
        ref: SourceRef,
        message: String,
    ): Nothing? {
        problems.add(invalid(ref, message, ProblemCode.BIND_FILE_TARGET_MISSING))
        return null
    }

    private companion object {
        const val EMPTY = 0
    }
}

/** TitlePack indexes assets by basename across all kinds. Resolve against that same namespace. */
internal fun AssetManifest.resolveImage(id: String): FileContent.Image? {
    val checked = AssetId.of(id).getOrNull() ?: return null
    if (files.singleOrNull { it.id == id }?.kind != "image") return null
    return FileContent.Image(checked)
}

/**
 * From which evening of the [season] on somebody can hold this file, or null when another season opens it. Whoever could read
 * its name or its picture sooner would know what is to come. On several phones nobody holds it before the phone on which it lies.
 */
internal fun FileEntry.opensIn(
    season: SeasonTree,
    phones: PhoneCast?,
): Int? {
    val held = if (phones == null) FIRST_LINE else phones.heldFrom(season.season.id, details.folder)
    val shown =
        when (gate) {
            is FileGate.Always -> {
                held
            }

            is FileGate.Pin -> {
                season.pins.pins[gate.id]?.episode
            }

            is FileGate.Point -> {
                val evening = season.episodes.singleOrNull { it.number == gate.episode }
                val found = evening?.let { Anchors(season, it).at(gate.anchor, SourceRef(path, FIRST_LINE)) }
                gate.episode.takeIf { found is Outcome.Ok }
            }
        }
    return shown?.let { maxOf(it, held ?: it) }
}

/** An ambiguous episode must never be mistaken for an absent match in another season. */
internal fun List<CheckedSeason>.fileAnchor(
    point: FileGate.Point,
    ref: SourceRef,
): FileVisibility.AtAnchor? {
    var found: FileVisibility.AtAnchor? = null
    for (season in this) {
        val tree = season.tree
        val episode = tree.episodes.singleOrNull { it.number == point.episode } ?: continue
        val match = Anchors(tree, episode).at(point.anchor, ref)
        if (match is Outcome.Err && match.problems.all { it.code == ProblemCode.BIND_ANCHOR_NOT_FOUND }) continue
        val item = match.getOrNull() ?: return null
        if (found != null) return null
        found = season.operation(point.episode, item.ref) ?: return null
    }
    return found
}

private fun CheckedSeason.operation(
    episode: Int,
    source: SourceRef,
): FileVisibility.AtAnchor? {
    val code = episodes.singleOrNull { it.pack.header.episode == episode } ?: return null
    val pc =
        code.sources.refs.indices.lastOrNull {
            code.sources.refs[it] == source && code.pack.ops[it] !is Op.Enter
        } ?: return null
    return FileVisibility.AtAnchor(FileOrigin(tree.season.id, episode), pc)
}

private const val FIRST_LINE = 1

internal fun Map<AssetId, FileDef>.containsTarget(target: Target): Boolean =
    when (target) {
        is Target.File -> {
            target.id in this
        }

        is Target.Against -> {
            containsTarget(target.target)
        }

        is Target.Sequence -> {
            target.items.all(::containsTarget)
        }

        is Target.Line -> {
            val doc = get(target.file)?.source as? FileContent.Document
            doc != null && target.number in FIRST_LINE..doc.lineCount
        }

        else -> {
            true
        }
    }
