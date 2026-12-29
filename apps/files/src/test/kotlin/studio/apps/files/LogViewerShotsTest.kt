package studio.apps.files

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.log.LogAnswers
import studio.apps.files.log.LogEntry
import studio.apps.files.log.LogFace
import studio.apps.files.log.logScreen
import studio.kernel.AssetId
import studio.kernel.StoryClock
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LogViewerShotsTest {
    @Test
    fun registerAndGap() {
        val file = AssetId("desk")
        val rows =
            List(COUNT) { index ->
                val action = if (index % PAIR == EVEN) "Arrival" else "Departure"
                LogEntry(StoryClock(START + index * STEP), action, persistentListOf("D-${index.inc()}"))
            }
        val header = persistentListOf("Time", "Event", "Desk")
        fileFrames("log-register") { logScreen(file, rows.toPersistentList(), LogFace(header)) }
        fileFrames("log-gap") {
            logScreen(file, rows.toPersistentList(), LogFace(header, initialRow = PAIR), LogAnswers(gap = {}))
        }
    }

    private companion object {
        const val COUNT = 12
        const val PAIR = 2
        const val STEP = 7
        const val START = 720
    }
}
