package studio.script.cli

import studio.panel.PanelReply
import studio.panel.lineAt
import studio.script.model.seal.SealedPack
import java.nio.charset.CharacterCodingException
import java.nio.file.Files
import java.nio.file.Path

/** What the writer answers to whoever was lost: one list for the whole build, which names nobody. */
internal class SealedReplies(
    private val replies: List<PanelReply>,
) {
    val note = "${replies.size} replies"

    /**
     * The same title with the replies in it, under the key of the title. A reply goes to an episode that is in this build,
     * and it may not quote a line that only a left-out episode of the [whole] title says. A fault is told by the place of
     * the reply in the list, never by its text.
     */
    fun into(
        released: ReleasedTitle,
        whole: TitleFolder,
    ): ReleasedTitle {
        val open = EpisodeFile.all(released.folder).map { it.pack.lineAt(FIRST) }.map { it.season to it.episode }
        val later = whole.bareLines() - released.folder.bareLines()
        val secret = if (later.isEmpty()) null else ClearText(later)
        replies.forEachIndexed { index, reply ->
            val name = "Reply ${index.inc()}"
            if (reply.at.season to reply.at.episode !in open) refuse("$name is to an episode that is not in this build")
            val hits = secret?.search(name, PanelReply.write(listOf(reply)).encodeToByteArray())
            if (!hits.isNullOrEmpty()) refuse("$name quotes a line of an episode that is not in this build")
        }
        val file = PanelReply.FILE to PanelReply.write(replies).encodeToByteArray()
        val folder = TitleFolder(released.folder.pack, released.folder.files + file)
        val slots = released.slots + (PanelReply.FILE to SealedPack.TITLE_SLOT)
        return ReleasedTitle(folder, slots, released.episodes, released.notes)
    }

    /** Whoever quotes a line drops its full stop. */
    private fun TitleFolder.bareLines() = lines().mapTo(mutableSetOf()) { line -> line.trim { !it.isLetterOrDigit() } }

    companion object {
        private const val FIRST = 0

        fun read(file: Path): SealedReplies {
            val text =
                try {
                    Files.readString(file)
                } catch (_: CharacterCodingException) {
                    ""
                }
            val replies = PanelReply.read(text)
            if (replies.isEmpty()) refuse("There is no reply in this list, or it is not a list of replies")
            return SealedReplies(replies)
        }
    }
}
