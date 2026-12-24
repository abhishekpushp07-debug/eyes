package studio.apps.evidence

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinFilter
import studio.apps.evidence.board.PinSource
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BoardShotsTest {
    @Test
    fun inventorySizesAndFilters() {
        for (count in listOf(EMPTY, SINGLE, SIX, MANY)) {
            capture("board-$count", count, PinFilter.All)
        }
        capture("board-episode", SIX, PinFilter.Episode(FIRST))
        capture("board-mine", SIX, PinFilter.Mine)
    }

    private fun capture(
        name: String,
        count: Int,
        initial: PinFilter,
    ) {
        val board = BoardState(sampleInventory(count))
        val config = ShotConfig.PhoneTall.copy(dark = initial == PinFilter.Mine || count == MANY)
        Shot.capture(name, config) {
            StudioTheme(dark = config.dark) {
                BoardContent(board, initial)
            }
        }
    }

    private companion object {
        const val SIX = 6
        const val MANY = 30
    }
}

private const val FIRST = "Day one"
private const val SECOND = "Day two"
private const val PLAYER = 4
private val labels =
    listOf("Station map", "Return ticket", "Weather report", "West entrance", "Meeting time", "Floor plan")

internal fun sampleInventory(count: Int): List<HeldPin> =
    List(count) { index ->
        val key = "P" + index.inc().toString().padStart(KEY_DIGITS, '0')
        val early = index % GROUPS == EVEN
        val origin =
            if (early) {
                PinSource(
                    key,
                    "Station",
                    "desk",
                    FIRST,
                )
            } else {
                PinSource(key, "Library", "reader", SECOND)
            }
        HeldPin(key, labels[index % labels.size], "", origin, index % labels.size == PLAYER)
    }

private const val EMPTY = 0
private const val SINGLE = 1
private const val KEY_DIGITS = 2
private const val GROUPS = 2
private const val EVEN = 0
