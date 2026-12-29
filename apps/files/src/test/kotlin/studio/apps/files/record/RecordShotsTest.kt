package studio.apps.files.record

import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.log.LogAnswers
import studio.apps.files.log.LogFace
import studio.apps.files.log.logScreen
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.Words
import studio.script.model.story.RecordKind
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

/** Every kind once, a line and lanes in every size and light. The silences are in the rows and in the drawing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Hours and levels of a made up day.
internal class RecordShotsTest {
    private val matrix =
        listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall).flatMap {
            listOf(it, it.copy(dark = true), it.copy(fontScale = ShotConfig.ACCESSIBLE_FONT))
        }
    private val once = listOf(ShotConfig.PhoneSmall)

    private fun shoot(
        kind: RecordKind,
        rows: List<String>,
        looks: List<ShotConfig> = once,
        chosen: Int? = null,
        name: String = kind.wire,
    ) {
        val entries = rows.map(::entry).toPersistentList()
        val headers = listOf("Time", "Event", "Until").take(entries.first().fields().size)
        val face = LogFace(headers.toPersistentList(), kind, chosen)
        for (look in looks) {
            Shot.capture("record-$name", look) {
                StudioTheme(dark = look.dark, reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        logScreen(AssetId("desk"), entries, face, LogAnswers(row = {}, gap = {}))
                    }
                }
            }
        }
    }

    private fun at(minute: Int) = StoryClock(minute).format()

    private val battery =
        listOf(88, 83, 79, 74, 70, 62, 55, 47, 38, 30, 52, 77, 96, 95, 91, 86).mapIndexed { index, level ->
            at(420 + index * 30 + if (index > 6) 210 else 0) + " | $level %"
        } + "22:30 | Switched off"

    @Test
    fun theBatteryInEverySize() = shoot(RecordKind.BATTERY, battery, matrix)

    @Test
    fun aSilenceIsChosen() = shoot(RecordKind.BATTERY, battery, chosen = 7, name = "silence")

    @Test
    fun stepsAreBars() {
        val counts = listOf(120, 1_940, 860, 300, 90, 0, 410, 2_650, 1_300, 240)
        shoot(RecordKind.STEPS, counts.mapIndexed { index, count -> "${at(480 + index * 60)} | $count steps" })
    }

    @Test
    fun networksInEverySize() =
        shoot(
            RecordKind.NETWORKS,
            listOf(
                "00:00 | Blue house | 08:10",
                "08:50 | Reading room, second floor | 12:30",
                "12:40 | Corner cafe | 13:20",
                "13:30 | Reading room, second floor | 17:05",
                "19:15 | Blue house | 23:40",
            ),
            matrix,
        )

    @Test
    fun carsHaveOneLaneEach() =
        shoot(RecordKind.CARS, listOf("09:20 | Van | 10:05", "14:00 | Small car | 14:25", "21:50 | Van | 00:40"))

    @Test
    fun fiveCarsOnAPhoneThatLiesOnItsSide() {
        val side = ShotConfig(640, 360)
        val rows = List(12) { "${at(420 + it * 55)} | Car ${it % 5 + 1} | ${at(450 + it * 55)}" }
        shoot(RecordKind.CARS, rows, listOf(side, side.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)), name = "side")
    }

    @Test
    fun theScreenHasOneLane() =
        shoot(
            RecordKind.SCREEN,
            listOf("06:55 | On | 07:20", "09:10 | On | 09:14", "13:00 | On | 14:10", "23:20 | On | 23:59"),
        )

    @Test
    fun manyNoticesShareOneLane() =
        shoot(RecordKind.NOTICES, List(9) { "${at(400 + it * it * 13)} | Notice ${it + 1}" })
}
