package studio.apps.files

import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.archive.ArchiveActions
import studio.apps.files.archive.ArchiveThread
import studio.apps.files.archive.archiveScreen
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.SeedEntry
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ArchiveThreadShotsTest {
    @Test
    fun twoDaysAndSelectedRecord() {
        val me = ContactId("me")
        val other = ContactId("sender")
        val conversation =
            listOf(
                "Are you still at the desk?",
                "Just finishing the register.",
                "Leave the keys in the drawer.",
                "I will.",
                "Morning. Found them?",
                "Yes. Both sets.",
                "Did the delivery arrive?",
                "It came at twelve.",
            )
        val entries =
            conversation.mapIndexed { index, line ->
                val at = StoryInstant(exampleDate, StoryClock(START + index)) + if (index < DAY_BREAK) SAME_DAY else DAY
                val sender = if (index % PAIR == EVEN) other else me
                SeedEntry((index - conversation.size).toLong(), ThreadId("desk"), at, sender, line)
            }
        val layout = ArchiveThread(entries) { it.at.date }
        val actions = ArchiveActions({}, {})
        fileFrames("archive-days") { archiveScreen("Dispatch", layout.days.toPersistentList(), me, actions) }
        fileFrames("archive-selected") {
            archiveScreen("Dispatch", layout.days.toPersistentList(), me, actions, entries.last().seq)
        }
    }

    private companion object {
        const val SAME_DAY = 0L
        const val DAY = 1_440L
        const val START = 620
        const val DAY_BREAK = 4
        const val PAIR = 2
    }
}
