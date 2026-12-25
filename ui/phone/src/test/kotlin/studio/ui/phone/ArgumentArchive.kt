package studio.ui.phone

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.TitlePack
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender

internal object ArgumentArchive {
    private const val MINUTE = 1L
    private const val FOLDER = "records"
    const val SEED = -1
    const val PRIVATE_TITLE = "Private title"
    const val EXCERPT = "A gated archive"

    fun create(
        program: NoticeProgram,
        granted: Boolean,
        kind: ThreadKind,
    ): TitlePack {
        val base = program.title
        val threads =
            base.cast.threads.map { thread ->
                val role =
                    when (thread.id) {
                        chat.id -> ThreadKind.UNKNOWN_NUMBER
                        group.id -> kind
                        else -> return@map thread
                    }
                ThreadDef(
                    thread.id,
                    thread.written,
                    role,
                    PRIVATE_TITLE,
                    thread.host,
                    thread.members,
                    preexisting = true,
                )
            }
        val seed = SeedEntry(SEED.toLong(), group.id, StoryInstant(MINUTE), sender, EXCERPT)
        val header = program.episode.header
        val details = FileDetails(FOLDER, "Past messages", header.date)
        val rule = if (granted) FileVisibility.Always else FileVisibility.Granted(PinId("P01"), header.season)
        val file = FileDef(AssetId("old-chat"), details, FileContent.OldChat(group.id), rule)
        return base.copy(
            cast = Cast(base.cast.contacts, threads),
            seeds = SeedHistory(listOf(seed)),
            files = FileDirectory(listOf(FileFolder(FOLDER, "Files")), listOf(file)),
        )
    }
}
