package studio.surfaces.search

import android.view.ViewConfiguration
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.mutableStateOf
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.LexKeys
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.testkit.VirtualDirector
import studio.ui.kit.Studio
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DocumentMessageTest : ConversationFixture() {
    @Test
    fun aDocumentBubbleCanAnswerByDisplayedNameOnlyAfterConfirmation() =
        answered({ run, before -> assertSame(before, run.director.state.value) })

    /** Somebody goes offline, a message comes: the phone still asks, and his yes goes to the story as it stands then. */
    @Test
    fun whateverTheStoryPublishesTheAskingStaysUntilHisYes() =
        answered({ run, before ->
            run.director.intent(Intent.SetPace(Pace.NORMAL))
            run.advanceUntilIdle()
            assertNotSame(before, run.director.state.value)
        })

    /** Somebody rings him up. The page lies there as he left it, with the question on it. */
    @Test
    fun aShortAbsenceTakesNoQuestionBack() =
        answered({ run, _ ->
            run.director.intent(Intent.Pause)
            run.advanceUntilIdle()
            assertTrue(nodes().any { it.label.endsWith(RECEIPT) })
            run.director.intent(Intent.Resume)
            run.advanceUntilIdle()
        })

    /** Nobody tells him that his yes was lost, so it is not lost. */
    @Test
    fun aYesInAMomentWhenTheStoryDoesNotWaitCountsWhenItDoes() =
        answered({ _, _ -> }) { run, confirm ->
            val yes = nodes().single { it.label == confirm }
            run.director.intent(Intent.Pause)
            run.advanceUntilIdle()
            yes.activate()
            run.director.intent(Intent.Resume)
            run.advanceUntilIdle()
            nodes()
        }

    private fun answered(
        meanwhile: SpokenScreen.(VirtualDirector<TitleSession, SessionState>, SessionState) -> Unit,
        yes: SpokenScreen.(VirtualDirector<TitleSession, SessionState>, String) -> Unit = { _, label -> pick(label) },
    ) {
        val title = title()
        playing(title, target = RECEIPT).use { run ->
            val session = run.director
            val before = session.state.value
            val page = SearchResults(session, SearchSurface { _, _ -> error("Unexpected jump") })
            PhoneSearch(session, title).use { index ->
                val outcome = mutableListOf<Boolean>()
                val answer = SearchAnswer({ error("Unexpected miss") }, outcome::add)
                val actions = SearchActions(index, EmptyCoroutineContext, {}, persistentListOf(), answer)
                val readOnly = SearchActions(index, EmptyCoroutineContext, {}, persistentListOf())
                val canAnswer = mutableStateOf(false)
                val scope = SearchScope(kind = SearchKind.DOCUMENT)
                val input = TextFieldState(RECEIPT)
                var use = ""
                var confirm = ""
                spokenScreen({
                    use = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
                    confirm = Studio.lexicon.text(LexKeys.DECISION_CONFIRM)
                    ConversationSearch(page, scope, if (canAnswer.value) actions else readOnly, input)
                }) {
                    selectDocument({ use }) { canAnswer.value = true }
                    run.advanceUntilIdle()
                    meanwhile(run, before)
                    nodes()
                    assertTrue(outcome.isEmpty())
                    advance(ViewConfiguration.getDoubleTapTimeout().toLong())
                    yes(run, confirm)
                    run.advanceUntilIdle()
                    assertEquals(listOf(true), outcome)
                    assertTrue(session.state.value.view.ended)
                }
            }
            page.close()
        }
    }

    private fun SpokenScreen.selectDocument(
        label: () -> String,
        enable: () -> Unit,
    ) {
        nodes()
        advance(SearchState.DEBOUNCE_MS)
        assertTrue(nodes().any { RECEIPT in it.label })
        assertTrue(nodes().none { it.label == label() })
        enable()
        pick(label())
        assertTrue(nodes().any { it.label.endsWith(RECEIPT) })
    }
}
