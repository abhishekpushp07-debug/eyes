package studio.engine.files

import studio.engine.director.RevealedWorld
import studio.engine.phone.phonesHeld
import studio.engine.world.Item
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable

/**
 * The files he has at this point of the story, for an episode that is not being played. They open by the same gates as in
 * [RevealedFiles], and those on a phone that he has not held are not his.
 */
internal fun TitlePack.filesAt(view: RevealedWorld): FileDirectory? {
    val here = FileOrigin(view.raw.episode.season, view.raw.episode.episode)
    val rows =
        view.raw.threads.values
            .asSequence()
            .flatMap { it.items } +
            view.raw.timelines.values
                .flatten()
    val dropped = rows.filter { it.seq <= view.revealed }.mapNotNull { (it as? Item.PinDrop)?.pin }.toSet()
    val held = view.phonesHeld
    val phones = PhonesTable.TABLE.of(this)?.takeIf { held.isNotEmpty() }
    return files?.let { directory ->
        val his =
            directory.files.filter { file ->
                if (phones != null && phones.deviceOfFolder(file.details.folder).id !in held) return@filter false
                when (val gate = file.visibleFrom) {
                    FileVisibility.Always -> true
                    is FileVisibility.AtAnchor -> gate.origin == here && view.playedAt(gate.pc) != null
                    is FileVisibility.Granted -> gate.season == here.season && gate.pin in dropped
                }
            }
        val used = his.mapTo(mutableSetOf()) { it.details.folder }
        FileDirectory(directory.folders.filter { it.id in used }, his)
    }
}
