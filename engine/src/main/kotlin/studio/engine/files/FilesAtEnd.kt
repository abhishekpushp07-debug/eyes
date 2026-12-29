package studio.engine.files

import studio.engine.director.RevealedWorld
import studio.engine.world.Item
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.pack.TitlePack

/** The files he had when an episode ended that is not being played now. They open by the same gates as in [RevealedFiles]. */
internal fun TitlePack.filesAt(end: RevealedWorld): FileDirectory? {
    val here = FileOrigin(end.raw.episode.season, end.raw.episode.episode)
    val rows =
        end.raw.threads.values
            .asSequence()
            .flatMap { it.items } +
            end.raw.timelines.values
                .flatten()
    val dropped = rows.mapNotNull { (it as? Item.PinDrop)?.pin }.toSet()
    return files?.let { directory ->
        val his =
            directory.files.filter { file ->
                when (val gate = file.visibleFrom) {
                    FileVisibility.Always -> true
                    is FileVisibility.AtAnchor -> gate.origin == here && end.playedAt(gate.pc) != null
                    is FileVisibility.Granted -> gate.season == here.season && gate.pin in dropped
                }
            }
        val used = his.mapTo(mutableSetOf()) { it.details.folder }
        FileDirectory(directory.folders.filter { it.id in used }, his)
    }
}
