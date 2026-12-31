package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.Sitting.Side
import studio.surfaces.hearing.RecordPen
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.RoomPlan
import studio.surfaces.hearing.RoomSeat
import studio.surfaces.hearing.hasPlace
import studio.surfaces.hearing.recordPage
import studio.surfaces.hearing.room
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RoomShotsTest {
    @Test
    fun aHearingWithFourSeats() = shoot("room-hearing") { above(hearingRoom) }

    @Test
    fun theBenchSpeaksAndItIsHisTurn() =
        shoot("room-bench") {
            val five = hearingRoom.seats + RoomSeat("caller", "+44 001", Side.WITNESS)
            val seats = five.map { it.copy(speaks = it.side == Side.BENCH, floor = it.side == Side.OURS) }
            above(RoomPlan(seats.toPersistentList()))
        }

    @Test
    fun aSeatWithoutAName() = shoot("room-unnamed") { above(nobodyKnown) }

    @Test
    fun aHearingBeforeAPicture() = shoot("room-hearing-still") { above(hearingRoom) { still() } }

    @Test
    fun anInterrogation() = shoot("room-table") { above(interrogation) }

    @Test
    fun anInterrogationBeforeAPicture() = shoot("room-table-still") { above(interrogation) { still() } }

    @Test
    fun theRoomIsHeardAsOneSentence() {
        val heard = mutableListOf<String>()
        for (words in HearingWords.entries) {
            spokenScreen({ hearingDesk(words) { room(hearingRoom, folded = false) } }) {
                heard += nodes().map { it.description }.filter(String::isNotEmpty)
            }
        }
        val expected =
            listOf(
                HearingWords.HINGLISH.said(
                    "hearing.room.presides" to "Kit",
                    "hearing.room.speaks" to "Nell",
                    "hearing.room.turn" to "Theo",
                ),
                "पीठ पर Kit। अभी Nell की बात। Theo की बारी है।",
                "Kit presides. Nell speaks. It is Theo's turn.",
            )
        assertEquals(expected, heard)
    }

    /** The page for the writer owns these words; here it is only checked that all three are said, in this order. */
    private fun HearingWords.said(vararg lines: Pair<String, String>) =
        lines.joinToString(" ") { (key, who) -> lexicon.text(key, "who" to who) }

    @Test
    fun nobodyPresidesOverATableAndHisOwnTurnIsHis() {
        val english = HearingWords.ENGLISH.lexicon
        assertEquals("Nell speaks. It is your turn.", interrogation.spoken(english))
        assertEquals("", RoomPlan(persistentListOf()).spoken(english))
    }

    @Test
    fun whoeverHasNoNameIsHeardWithoutOne() {
        val heard = listOf(HearingWords.HINDI, HearingWords.ENGLISH).map { nobodyKnown.spoken(it.lexicon) }
        val expected =
            listOf(
                "पीठ पर Kit। अभी Theo की बात। किसी और की बारी है।",
                "Kit presides. Theo speaks. It is somebody else's turn.",
            )
        assertEquals(expected, heard)
        val bench = RoomPlan(persistentListOf(RoomSeat("kit", null, Side.BENCH, speaks = true)))
        assertEquals("Somebody speaks.", bench.spoken(HearingWords.ENGLISH.lexicon))
    }

    private fun shoot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        val sizes = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)
        Shot.matrix(name, scales = listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT), devices = sizes) { content() }
    }

    private companion object {
        const val NORMAL = 1f
    }
}

@Composable
private fun above(
    plan: RoomPlan,
    still: (@Composable () -> Unit)? = null,
) = hearingDesk {
    BoxWithConstraints {
        val folded = !hasPlace(constraints.maxHeight)
        Column {
            room(plan, folded, still = still)
            val sheet = remember { RecordSheet(TITLE, persistentListOf(lines.first())) }
            recordPage(
                sheet,
                // A blinking cursor would be there in one picture and gone in the next.
                remember { RecordPen(lines.first().number).apply { stopped = true } },
                null,
                {},
                Modifier.fillMaxSize().padding(start = EDGE.dp, end = EDGE.dp),
            )
        }
    }
}

/** Any picture will do: a wall, a window and a floor. */
@Composable
private fun still() =
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.LightGray, Color.Gray, Color.DarkGray))))

internal val hearingRoom =
    RoomPlan(
        persistentListOf(
            RoomSeat("kit", "Kit", Side.BENCH),
            RoomSeat("theo", "Theo", Side.THEIRS, floor = true),
            RoomSeat("nell", "Nell", Side.WITNESS, speaks = true),
            RoomSeat("ada", "Ada", Side.OURS),
        ),
    )

/** The witness stands up to answer, and he does not know yet who that is. */
private val nobodyKnown =
    RoomPlan(
        hearingRoom.seats
            .map {
                when (it.side) {
                    Side.WITNESS -> it.copy(name = null, floor = true, speaks = false)
                    else -> it.copy(floor = false, speaks = it.side == Side.THEIRS)
                }
            }.toPersistentList(),
    )

internal val interrogation =
    RoomPlan(
        persistentListOf(
            RoomSeat("ada", "Ada", Side.OURS, floor = true),
            RoomSeat("nell", "Nell", Side.THEIRS, speaks = true),
        ),
        across = true,
    )

private const val EDGE = 8
