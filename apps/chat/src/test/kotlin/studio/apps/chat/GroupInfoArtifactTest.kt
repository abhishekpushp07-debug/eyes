package studio.apps.chat

import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.GroupFilter
import studio.apps.chat.info.GroupInfo
import studio.apps.chat.info.INFO_AVATAR_DP
import studio.apps.chat.info.InfoActions
import studio.apps.chat.info.InfoAnswerable
import studio.apps.chat.info.groupInfoArtifact
import studio.apps.chat.info.groupInfoScreen
import studio.apps.chat.info.groupProjection
import studio.apps.chat.info.searchablePage
import studio.apps.chat.list.ThreadLabel
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.PinnedEntry
import studio.script.model.ir.reveal
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GroupInfoArtifactTest {
    private val group = ThreadDef(ThreadId("group"), "Group", ThreadKind.GROUP, "Dispatch", AppId("chat"))
    private val me = Contact(ContactId("me"), "A", kind = ContactKind.ME)
    private val cast = Cast(listOf(me), listOf(group))
    private val pin = PinnedEntry("notice", "Arrival")
    private val page = InfoPage(group.id, me.id, StoryInstant(FIRST), "Roster", listOf(pin), emptyList(), FIRST)
    private val visible = checkNotNull(page.reveal(FIRST, mapOf(me.id to null), emptyList()))
    private val groupLabel = ThreadLabel(group.id, group.kind, group.title)
    private val submissions = mutableListOf<Input.Submit>()

    @Test
    fun clockShowsAllTheSameGroupRowsButDoesNotSubmitOrReportReading() {
        val artifact = groupInfoArtifact(cast)
        val answerable = InfoAnswerable(visible, QUESTION) { visible }
        var reads = QUESTION
        val actions = answerable.actions({ reads++ }, submissions::add)
        var expected = emptyList<String>()
        var confirm = ""
        withConversation(content = {
            StudioTheme(dark = false) {
                confirm = Studio.lexicon.text(LexKeys.DECISION_CONFIRM)
                val projection = checkNotNull(cast.groupProjection(Studio.lexicon))
                val source = checkNotNull(projection.render(groupLabel, visible, emptySet()))
                val style = rememberChatStyle(cast, Studio.lexicon, INFO_AVATAR_DP)
                groupInfoScreen(source, style.row, rememberScrollState(), actions)
            }
        }) { view ->
            view.settleChat()
            expected = view.chatTexts()
            assertTrue(page.description in expected && group.title in expected)
            view.clickText(pin.text)
            view.settleChat()
            assertTrue(submissions.isEmpty())
            assertTrue(confirm in view.chatTexts())
            view.settleChat(AFTER_DOUBLE_TAP)
            view.clickText(confirm)
        }
        withConversation(content = { StudioTheme(dark = false) { artifact(visible) } }) { view ->
            assertEquals(expected, view.chatTexts())
            assertTrue(view.chatNodes().none { it.config.getOrNull(SemanticsActions.OnClick) != null })
        }
        assertEquals(FIRST.toInt(), reads)
        assertEquals(listOf(Input.Submit(QUESTION, InfoTarget(group.id, pin.row))), submissions)
    }

    @Test
    fun clearingAndReplacingThePageCannotRestoreAWordingFromAnOlderProjection() {
        val first = GroupInfo(groupLabel, "Created", "Arrival", emptyList())
        val current = mutableStateOf(first)
        val filter = GroupFilter(EmptyCoroutineContext)
        var reads = QUESTION
        val actions = InfoActions({ reads++ })
        withConversation(content = {
            StudioTheme(dark = false) {
                filter.searchablePage(current.value, sampleStyle(), actions)
            }
        }) { view ->
            view.settleChat()
            val search = view.chatNodes().single { it.config.getOrNull(SemanticsActions.OnClick) != null }
            assertTrue(search.config[SemanticsActions.OnClick].action?.invoke() == true)
            view.settleChat()
            val set = view.chatNodes().mapNotNull { it.config.getOrNull(SemanticsActions.SetText)?.action }.single()
            assertTrue(set(AnnotatedString("arr")))
            view.settleChat()
            assertTrue("Arrival" in view.chatTexts() && "Created" !in view.chatTexts())
            assertTrue(set(AnnotatedString("")))
            view.settleChat()
            assertTrue(view.chatTexts().containsAll(listOf("Created", "Arrival")))
            assertEquals(FIRST.toInt(), reads)
            current.value = GroupInfo(groupLabel, "Replaced", null, emptyList())
            view.settleChat()
            assertTrue("Arrival" !in view.chatTexts() && "Replaced" in view.chatTexts())
            assertTrue(view.chatNodes().none { it.config.getOrNull(SemanticsActions.SetText) != null })
        }
    }

    private fun ComposeView.clickText(text: String) {
        val row =
            chatNodes().single { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { it.text.contains(text) }
            }
        assertTrue(row.config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    private companion object {
        const val FIRST = 1L
        const val QUESTION = 0
        const val AFTER_DOUBLE_TAP = 24
    }
}
