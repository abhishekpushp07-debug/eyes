package studio.apps.files

import android.graphics.Bitmap
import android.graphics.Canvas
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.log.LogEntry
import studio.apps.files.log.LogFace
import studio.apps.files.log.logScreen
import studio.apps.files.log.withMatch
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals

/** He comes from his line to one row of a register. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class MarkedRowTest {
    private val frames = ViewFrames()
    private val rows = persistentListOf(LogEntry(StoryClock(LATE), "The gate", persistentListOf()))

    /** The same register twice: only the frame around the row tells them apart. */
    @Test
    fun theEyeFindsTheRowThatWasAskedForToo() {
        val plain = drawn(rows)
        assertEquals(listOf(true, false), listOf(rows, rows.withMatch(FIRST)).map { drawn(it).sameAs(plain) })
    }

    private fun drawn(rows: ImmutableList<LogEntry>): Bitmap {
        var picture: Bitmap? = null
        frames.mount { view ->
            view.setContent {
                StudioTheme(reduceMotion = true) {
                    logScreen(AssetId("gate"), rows, LogFace(persistentListOf("Time", "Entry")))
                }
            }
            frames.advance(SETTLES)
            picture =
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        return checkNotNull(picture)
    }

    private companion object {
        const val FIRST = 1
        const val LATE = 1_231
        const val SETTLES = 200L
    }
}
