package studio.apps.files

import studio.apps.files.archive.ArchiveReading
import studio.apps.files.archive.RevealedArchive
import studio.apps.files.list.FilesList
import studio.kernel.AssetId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.SeedEntry
import kotlin.coroutines.EmptyCoroutineContext

/** One open conversation without a session behind it. */
internal fun reading(entries: List<SeedEntry>): ArchiveReading {
    val first = entries.first()
    val details = FileDetails("box", "Box", first.at.date)
    val file = FileDef(AssetId("box"), details, FileContent.OldChat(first.thread), FileVisibility.Always)
    val listed = FilesList.project(listOf(file), FileDef::id) { true }
    val archive = checkNotNull(RevealedArchive.open(file.id, { listed }) { entries })
    return ArchiveReading(archive, checkNotNull(archive.book), EmptyCoroutineContext)
}
