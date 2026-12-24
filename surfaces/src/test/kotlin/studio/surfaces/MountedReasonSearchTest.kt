package studio.surfaces

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.search.PhoneSearch
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.Fold
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.surfaces.search.ConversationSearch
import studio.surfaces.search.SearchActions
import studio.surfaces.search.SearchAnswer
import studio.surfaces.search.SearchKind
import studio.surfaces.search.SearchResults
import studio.surfaces.search.SearchScope
import studio.surfaces.search.SearchSurface
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import java.time.Duration
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class MountedReasonSearchTest {
    private val input = TextFieldState()
    private var accepted = false
    private var use = ""
    private var confirm = ""
    private var restore = ""
    private var voiceLabel = ""
    private val opened = mutableListOf<Pair<ThreadId, Long>>()
    private val jump = SearchSurface<ThreadId> { id, seq -> opened.add(id to seq) }

    @Test
    fun enterAWordOpenItsMessageAndConfirmTheSameRowAgainstTheTwin() {
        ToolSession(::beforeComparison).use { run ->
            run.toSearch()
            val answer = run.choice.options.first()
            val flag = answer.flags.single()
            val target = answer.targets.single() as Target.Message
            assertTrue(flag !in run.step.world.flags)
            PhoneSearch(run.session, run.title).use { index ->
                SearchResults(run.session, jump).use { page ->
                    val checks = SearchAnswer({ error("Miss on matching row") }, { accepted = it })
                    val actions = SearchActions(index, EmptyCoroutineContext, {}, persistentListOf(), checks)
                    exercise(run, page, actions, target)
                }
            }
            assertTrue(accepted && flag in run.step.world.flags)
            run.verify()
        }
    }

    @Test
    fun timeSearchLabelsTheVoiceResultAndConfirmsOnlyTheSelectedNote() {
        ToolSession(::beforeComparison).use { run ->
            run.toSearch()
            val target = run.choice.options[ONE].targets.single() as Target.Message
            val flag = run.choice.options.first().flags.single()
            val rows = run.state.view.items(OpContext.InThread(target.thread)).filterIsInstance<Item.Bubble>()
            val note = rows.single { (it.body as? Body.Media)?.kind == "voice" }
            val at = checkNotNull(note.at)
            val scope = SearchScope(target.thread, SearchKind.MEDIA, at, at)
            PhoneSearch(run.session, run.title).use { index ->
                SearchResults(run.session, jump).use { page ->
                    val checks = SearchAnswer({ error("Miss on voice") }, { accepted = it })
                    val actions = SearchActions(index, EmptyCoroutineContext, {}, persistentListOf(), checks)
                    mounted(page, actions, scope) { view ->
                        val caption = (note.body as Body.Media).caption.ifBlank { voiceLabel }
                        val button = view.confirmation(Fold.normalize(caption))
                        check(view.nodes().any { it.hasText(caption) })
                        run.play(Input.Submit(run.index, target.thread, note.seq)) { button.click() }
                    }
                }
            }
            assertTrue(accepted && flag !in run.step.world.flags)
            run.verify()
        }
    }

    private fun exercise(
        run: ToolSession,
        page: SearchResults,
        actions: SearchActions,
        target: Target.Message,
    ) {
        mounted(page, actions, SearchScope(target.thread)) { view ->
            val fragment = Fold.normalize(target.fragment)
            val word = fragment.split(' ').maxBy(String::length)
            val edit = view.nodes().mapNotNull { it.config.getOrNull(SemanticsActions.SetText)?.action }.single()
            assertTrue(edit(AnnotatedString(word)))
            val before = run.state.committedInputs
            view.nodes().result(fragment).click()
            val (thread, seq) = opened.single()
            assertEquals(target.thread, thread)
            view.nodes().single { it.hasText(restore) }.click()
            assertEquals(word, input.text.toString())
            val confirmation = view.confirmation(fragment)
            assertEquals(before, run.state.committedInputs)
            run.play(Input.Submit(run.index, thread, seq.toInt())) { confirmation.click() }
        }
    }

    private fun ComposeView.confirmation(fragment: String): SemanticsNode {
        val restored = nodes()
        val bounds = restored.result(fragment).boundsInRoot
        restored.single { it.hasText(use) && it.boundsInRoot.center.y in bounds.top..bounds.bottom }.click()
        return nodes().single { it.hasText(confirm) }
    }

    private fun mounted(
        page: SearchResults,
        actions: SearchActions,
        scope: SearchScope,
        verify: (ComposeView) -> Unit,
    ) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                StudioTheme(dark = false) {
                    use = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
                    confirm = Studio.lexicon.text(LexKeys.DECISION_CONFIRM)
                    restore = Studio.lexicon.text(LexKeys.SEARCH_RESTORE)
                    voiceLabel = Studio.lexicon.text(LexKeys.CHAT_VOICE)
                    ConversationSearch(page, scope, actions, input)
                }
            }
            verify(view)
        }
    }

    private fun List<SemanticsNode>.result(fragment: String): SemanticsNode =
        single { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("search.result.") == true &&
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { fragment in Fold.normalize(it.text) }
        }

    private fun SemanticsNode.hasText(label: String): Boolean =
        config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label }

    private fun SemanticsNode.click() {
        assertTrue(config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        repeat(PASSES) {
            Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(SETTLE_MS))
            measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(ZERO, ZERO, WIDTH, HEIGHT)
            (getChildAt(ZERO) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(ZERO) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
    }

    private companion object {
        const val PASSES = 2
        const val SETTLE_MS = 112L
        const val WIDTH = 412
        const val HEIGHT = 915
    }
}
