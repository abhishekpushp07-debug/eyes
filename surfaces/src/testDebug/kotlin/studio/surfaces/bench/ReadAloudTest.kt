package studio.surfaces.bench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.script.model.story.SoundTable
import studio.surfaces.SpokenScreen
import studio.surfaces.spokenScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Decision 85: what a finger can press must not silence what lies under it. Asked of the phone's own reader. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ReadAloudTest {
    @Test
    fun theReaderFindsEverythingThatStandsOnTheBench() {
        for (form in listOf(Bench.Form.MOMENT, Bench.Form.SIDE, Bench.Form.CLOCK)) {
            lateinit var desk: BenchDesk
            inEveryLanguage({
                desk = remember { BenchDesk(BenchFixture.bench, BenchFixture.TONE) }
                askedBench(desk, remember { BenchFixture.phone() }, form, SoundTable(emptyList(), knownHours)) {}
            }) { seen ->
                everythingIsFound("$form as it opens, $seen")
                desk.pin()
                desk.lay(knownHours.first())
                if (form == Bench.Form.SIDE) desk.set(desk.hands.turned(Hands.FULL))
                everythingIsFound("$form with its answer, $seen")
            }
        }
    }

    @Test
    fun theReaderFindsBothRooms() {
        lateinit var rooms: RoomsDesk
        lateinit var others: PersistentList<BenchDesk>
        inEveryLanguage({
            rooms = remember { RoomsDesk(BenchDesk(office.bench)) }
            others = remember { persistentListOf(BenchDesk(officeAgain.bench), BenchDesk(garage.bench)) }
            roomsPage(rooms, others, remember { roomsPhone() }, ::sentBy) {}
        }) { seen ->
            everythingIsFound("one room, $seen")
            rooms.choose(others.last())
            everythingIsFound("two rooms, $seen")
        }
    }

    private fun inEveryLanguage(
        page: @Composable () -> Unit,
        play: SpokenScreen.(String) -> Unit,
    ) {
        for (letters in listOf(1f, 1.5f)) {
            for (language in listOf("en", "hi", "hi-Latn")) {
                loudPhone()
                spokenScreen({
                    CompositionLocalProvider(LocalDensity provides Density(1f, letters)) { benchWords(language, page) }
                }) { play("$language at $letters") }
            }
        }
    }

    private fun SpokenScreen.everythingIsFound(seen: String) {
        assertEquals(emptyList(), unheard(), seen)
        val said = readAloud()
        assertTrue(said.size > 5, "$seen: $said")
    }
}
