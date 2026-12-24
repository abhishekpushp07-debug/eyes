package studio.apps.evidence

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PickerInteractionTest {
    @Test
    fun sixtyEntriesStayLazyAndAnOldTapCannotSubmitAfterSearchOrReplacement() {
        val sent = mutableListOf<String>()
        var current = true
        val picker = pickerFixture(setOf(DISABLED), { current }, sent::add)
        withShell({ PickerHost(picker) }) { view ->
            val visible = view.cards()
            assertTrue(visible.size in MIN_VISIBLE until PIN_COUNT)
            val disabled = visible.filter { it.description().contains(" $DISABLED,") }
            assertTrue(disabled.isNotEmpty())
            val marked = Lexicons.defaults.text(LexKeys.EVIDENCE_ALREADY_SHOWN)
            assertTrue(disabled.all { it.config.contains(SemanticsProperties.Disabled) && marked in it.description() })
            assertFalse(picker.select(DISABLED))
            val stale = view.clickFor("57")
            picker.search(FILTER)
            assertTrue(stale())
            assertTrue(sent.isEmpty())
            view.settleShell()
            assertTrue(view.cards().all { it.description().contains("map", true) || it.description().contains(" 59,") })
            assertTrue(
                view
                    .cards()
                    .first()
                    .description()
                    .contains(" 59,"),
            )
            assertFalse(picker.select("57"))
            val active = view.clickFor("59")
            current = false
            assertTrue(active())
            assertTrue(sent.isEmpty())
            current = true
            view.enter("")
            assertTrue(view.clickFor("59")())
            assertTrue(view.clickFor("57")())
            assertEquals(listOf("59"), sent)
        }
    }

    @Test
    fun aNewInteractionCannotInheritAQueryOrCommit() {
        val sent = mutableListOf<String>()
        var owner by mutableStateOf(pickerFixture(deliver = sent::add))
        withShell({ PickerHost(owner) }) { view ->
            view.enter("absent")
            assertTrue(view.cards().isEmpty())
            owner = pickerFixture(deliver = sent::add)
            view.settleShell()
            assertEquals("", owner.query)
            assertTrue(view.clickFor("57")())
            assertEquals(listOf("57"), sent)
        }
    }
}

private fun SemanticsNode.description(): String =
    config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

private fun ComposeView.cards(): List<SemanticsNode> = shellNodes().filter { it.description().contains(", ") }

private fun ComposeView.clickFor(id: String): () -> Boolean {
    val card = cards().first { it.description().contains(" $id,") }
    return assertNotNull(card.config[SemanticsActions.OnClick].action)
}

private fun ComposeView.enter(text: String) {
    val box = shellNodes().single { it.config.contains(SemanticsActions.SetText) }
    val set = assertNotNull(box.config[SemanticsActions.SetText].action)
    assertTrue(set(AnnotatedString(text)))
    settleShell()
}

private const val MIN_VISIBLE = 4
