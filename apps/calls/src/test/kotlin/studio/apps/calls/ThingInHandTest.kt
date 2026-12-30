package studio.apps.calls

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.PinId
import studio.script.model.Words
import studio.script.model.words.P64Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a hand does with a thing before she has seen it. */
@Suppress("MagicNumber") // Places on a phone of 412 by 915.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ThingInHandTest {
    private val key = Thing(PinId("key"), "My own key")
    private val note = Thing(PinId("note"), "Note from Wim", shown = true)
    private val receipt = Thing(PinId("receipt"), "The receipt from the locksmith")
    private val felt = mutableListOf<String>()
    private val shown = mutableListOf<PinId>()
    private val hand = ThingHand(felt::add, shown::add)

    @Test
    fun whatIsPickedOutCanBeLaidBack() {
        hand.pick(key)
        assertEquals(key, hand.held)
        hand.pick(key)
        assertNull(hand.held)
        hand.give()
        assertEquals(emptyList(), shown)
    }

    /** The finger covers the picture: the hand has to feel when she can see it. */
    @Test
    fun itIsFeltOnceWhenItComesBeforeTheCamera() {
        hand.camera = Rect(0f, 0f, 100f, 100f)
        assertTrue(hand.lift(key, Offset(50f, 200f)))
        assertEquals(listOf("ui.tap"), felt)
        hand.move(Offset(0f, -120f))
        repeat(3) { hand.move(Offset(0f, -10f)) }
        assertEquals(listOf("ui.tap", "soft"), felt)
        hand.move(Offset(0f, 200f))
        hand.letGo()
        assertEquals(emptyList(), shown)
    }

    @Test
    fun theNextQuestionFindsHisHandEmpty() {
        val sent = mutableListOf<TalkAct>()
        val talks = TalkHand({}) { act, _ -> sent += act }
        talks.turn(Turn.Show(1, listOf(key)))
        talks.wake()
        talks.things.pick(key)
        talks.turn(Turn.Show(2, listOf(key)))
        talks.wake()
        assertNull(talks.things.held)
        talks.things.give()
        assertEquals(emptyList(), sent)
    }

    @Test
    fun aFingerThatGoesSidewaysMovesTheTableAndLiftsNothing() {
        val many = List(8) { Thing(PinId("p$it"), "Thing $it") }
        onPhone({ table(many) }) {
            val first = nodes().single { it.words == "Thing 0" }.boundsInRoot
            slide(first.center.y, first.center.y, x = 380f, toX = 20f)
            advance(640)
            val after = nodes().single { it.words == "Thing 0" }.positionInRoot
            assertTrue(after.x < first.left - 100f, "$first, then $after")
            assertNull(hand.held)
        }
    }

    @Test
    fun aTapOnHerPictureShowsWhatIsPickedOut() =
        onPhone({ table(listOf(key)) }) {
            tap(200f)
            assertEquals(emptyList(), shown)
            push(key.name)
            tap(200f)
            assertEquals(listOf(key.pin), shown)
        }

    @Test
    fun anEmptyTableSaysThatHeHasNothing() =
        onPhone({ table(emptyList()) }) {
            assertTrue(nodes().any { it.words == Words.of("en").text(P64Words.SHOW_NOTHING) })
        }

    @Test
    fun aReaderHearsWhatSheHasSeenAlready() =
        onPhone({ table(listOf(key, note)) }) {
            val before = nodes().single { it.words == note.name }.config
            assertEquals("Shown before", before.getOrNull(SemanticsProperties.StateDescription))
            assertNotNull(before.getOrNull(SemanticsProperties.Disabled))
            assertNull(node(key.name).config.getOrNull(SemanticsProperties.StateDescription))
        }

    /** He has to know which thing it is before he shows it. */
    @Test
    fun aNameIsWholeHoweverLargeTheLetters() {
        val before = RuntimeEnvironment.getFontScale()
        try {
            for (scale in listOf(1f, 2f)) {
                RuntimeEnvironment.setFontScale(scale)
                onPhone({ table(listOf(key, note, receipt)) }) {
                    for (name in listOf(key.name, note.name, receipt.name)) {
                        val laid = mutableListOf<TextLayoutResult>()
                        val card = nodes().single { it.words == name }.config
                        assertTrue(card.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(laid) == true)
                        val text = laid.single()
                        val place = "$name at $scale: ${text.lineCount} lines in ${text.size}"
                        assertTrue(!text.shortened() && text.wholeWords(), place)
                    }
                }
            }
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    private fun TextLayoutResult.shortened() =
        (0 until lineCount).any(this::isLineEllipsized) || size.height < multiParagraph.height.toInt()

    private fun TextLayoutResult.wholeWords() =
        (0 until lineCount.dec()).all { layoutInput.text[getLineEnd(it).dec()] == ' ' }

    @Composable
    private fun table(things: List<Thing>) =
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
            StudioTheme {
                Column {
                    Box(Modifier.weight(1f).fillMaxWidth().camera(hand))
                    things(Turn.Show(question = 0, things), hand, camera = true) {}
                }
            }
        }
}
