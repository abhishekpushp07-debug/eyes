package studio.ui.phone.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.CaseFile
import studio.kernel.AssetId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.lockStyle
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@Suppress("MagicNumber") // The cards are counted, and each has its own day.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PreviouslyShotsTest {
    @Test
    fun oneMoment() = look("one", moments = 1, card = LOCK)

    @Test
    fun hisAnswerOverTheirQuestion() = look("answer", moments = 3, card = 0)

    @Test
    fun aPictureLiesBehindIt() = look("picture", moments = 3, card = 1)

    @Test
    fun whatHePutAwayStaysClosed() = look("sealed", moments = 3, card = 2)

    @Test
    fun theLongestOfSix() = look("six", moments = 6, card = 3)

    @Test
    fun whatSomebodyWroteToHim() = look("met", moments = 6, card = 4)

    @Test
    fun behindTheLastOneLiesTheLock() = look("lock", moments = 3, card = 3)

    private fun look(
        name: String,
        moments: Int,
        card: Int,
    ) {
        val small = ShotConfig.PhoneSmall
        val looks = listOf("en" to small.copy(dark = true), "hi" to small.copy(fontScale = ShotConfig.ACCESSIBLE_FONT))
        for ((language, look) in looks) {
            Shot.capture("previously-$name-$language", look) {
                StudioTheme(dark = look.dark, reduceMotion = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of(language)) {
                        Road(moments, card)
                    }
                }
            }
        }
    }

    @Composable
    private fun Road(
        moments: Int,
        card: Int,
    ) {
        val state = remember { PreviouslyState(ROAD.take(moments).toPersistentList()) }
        remember { repeat(card - LOCK) { state.turn() } }
        previouslySurface(state, phone()) { line ->
            val rows = listOf(NoticeGroup(Arrival(1L, "", "Olm", "Are you there?"), 1))
            lockSurface(LockScreen(NOW, rows), lockStyle(dark = true), widgets = line) {}
        }
    }

    private fun phone() =
        PreviouslyPhone(lockStyle(dark = true), NOW, {
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(CORRIDOR)))
        }) {}

    private companion object {
        const val LOCK = -1
        val NOW = StoryInstant(9_000L)
        val CORRIDOR = listOf(Color.White, Color.Gray, Color.Black)
        val ROAD =
            listOf(
                scene(1, "Who was up here after six?", "Wick had a key."),
                scene(2, "What do you see at the end?", "The lamp was still on.").copy(media = AssetId("corridor")),
                scene(4, "Who took the folder?").copy(about = CaseFile.About.SEALED),
                scene(
                    7,
                    "You have seen the sheet, the ticket and the photo. Say it in one sentence, so that I can say it upstairs.",
                    "Tarn left before the bus came, and the second key went back under the lamp when nobody was there any more.",
                ),
                scene(8, "Tell me when you are home.").copy(about = CaseFile.About.MET, from = "Olm"),
                scene(9, "Do you still trust him?", "Not since Friday."),
            )
    }
}

/** A day of the road: what he was asked, and what he said to it. */
internal fun scene(
    day: Int,
    asked: String,
    said: String? = null,
): CaseFile.Scene {
    val answer = said?.let { CaseFile.Answer(day, day, asked, it, null) }
    return CaseFile.Scene(day, StoryDate(YEAR, day, day), CaseFile.About.DECIDED, asked, answer = answer)
}

private const val YEAR = 2028
