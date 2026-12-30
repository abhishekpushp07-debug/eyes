package studio.engine.sitting

import studio.engine.sitting.SittingReader.Tender
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.Target
import studio.script.model.story.Sitting.MoveKind
import kotlin.test.Test
import kotlin.test.assertEquals

/** A line from a conversation of the past. He reads it in the files and nowhere else, so it is a paper once its file is his. */
@Suppress("MagicNumber") // A day long ago.
internal class OldChatPaperTest {
    private val line = Target.Message(second, "The key was mine.")
    private val room =
        hearing(Round(move(MoveKind.EXHIBIT), listOf(OptionDef("Key", targets = listOf(Target.Against(nobody, line))))))

    /** What becomes of the line when its file is there from [gate] on, or when no file holds the conversation. */
    private fun laid(gate: FileVisibility?): Tender {
        val cast = room.title.cast
        val threads =
            cast.threads.map {
                if (it.id ==
                    second
                ) {
                    ThreadDef(it.id, it.written, ThreadKind.ARCHIVE, it.title, it.host, it.members)
                } else {
                    it
                }
            }
        val then = StoryInstant(StoryDate(YEAR, 1, 1), StoryClock(1))
        val papers = checkNotNull(room.title.files)
        val chat = FileContent.OldChat(second)
        val file = gate?.let { papers.files.first().copy(id = AssetId("past"), source = chat, visibleFrom = it) }
        val title =
            room.title.copy(
                cast = Cast(cast.contacts, threads),
                seeds = SeedHistory(listOf(SeedEntry(LONG_AGO, second, then, nell, line.fragment))),
                files = FileDirectory(papers.folders, papers.files + listOfNotNull(file)),
            )
        var became: Tender = Tender.Late
        room.sit(title) { became = lay(line) }
        return became
    }

    @Test
    fun itIsHisOnceItsFileIs() {
        assertEquals<Tender>(Tender.Sent, laid(FileVisibility.Always))
        assertEquals<Tender>(Tender.Gone, laid(FileVisibility.Granted(PinId("P09"), room.pack.header.season)))
        assertEquals<Tender>(Tender.Gone, laid(gate = null))
    }

    private companion object {
        const val YEAR = 2027
        const val LONG_AGO = -1L
    }
}
