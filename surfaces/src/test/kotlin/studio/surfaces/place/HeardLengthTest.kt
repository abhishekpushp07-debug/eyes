package studio.surfaces.place

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places.Ask
import studio.kernel.Lexicon
import studio.script.model.Words
import studio.script.model.words.P68Words
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * He does not see the room and cannot turn it. That the crate never came through the hatch is still his own find: the room
 * tells him two lengths, one after the other, and compares them only when he lays one on the other himself. Then he hears
 * what he measures now, then what he kept, and last what is left over, so that he can be faster than the voice.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HeardLengthTest {
    private companion object {
        const val CRATE = "100"
        const val HATCH = "60"
        const val LEFT_OVER = "40"
        const val LARGEST = 2f
    }

    private val place = StoreRoomPlace.named
    private val number = Regex("""\d+""")

    /** What the reader says by itself about the tape after a deed. */
    private fun SpokenScreen.hears(words: Lexicon): String {
        val unit = words.text(P68Words.LENGTH, "count" to "").trim()
        val line = nodes().single { SemanticsProperties.LiveRegion in it.config && unit in it.label }.label
        assertTrue(line in readAloud(), "'$line' stands there and nobody hears it")
        return line
    }

    private fun SpokenScreen.row(id: String) {
        val label =
            place.things.tape
                .single { it.id == id }
                .label
        pick(nodes().single { it.label.endsWith(": $label") }.label)
    }

    @Test
    fun whoeverDoesNotSeeTheRoomFindsOutHimselfThatItDoesNotFit() {
        for (language in listOf("hi-Latn", "hi", "en")) {
            val words = Words.of(language)
            val open = OpenPlace(place, Ask.TAPE, PlaceSession(place).open(PlaceMeans(model = false, rounds = false)))
            val deeds = PlaceDeeds({ null }, "Which length shows it?", onBack = {}) {}
            spokenScreen({
                val pixels = LocalDensity.current.density
                val large = LocalDensity provides Density(pixels, LARGEST)
                CompositionLocalProvider(large, LocalStudioLexicon provides words) {
                    PlaceSheet(open, PlaceMedia(null) { null }, deeds)
                }
            }) {
                fun press(key: String) = pick(words.text(key))
                press(P68Words.LIST)
                pick("B")
                listOf("crate-a", "crate-b").forEach { row(it) }
                assertEquals(CRATE, hears(words).numbers().first(), language)
                press(P68Words.KEEP)
                pick("D")
                listOf("hatch-a", "hatch-b").forEach { row(it) }
                assertEquals(listOf(HATCH), hears(words).numbers(), "$language: nobody has compared anything yet")
                press(P68Words.CARRY)
                assertEquals(listOf(HATCH, CRATE, LEFT_OVER), hears(words).numbers(), "$language: '${hears(words)}'")
            }
        }
    }

    private fun String.numbers() = number.findAll(this).map { it.value }.toList()
}
