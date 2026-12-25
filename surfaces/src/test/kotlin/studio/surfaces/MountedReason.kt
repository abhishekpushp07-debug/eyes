package studio.surfaces

import android.view.View.MeasureSpec
import android.view.ViewConfiguration
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.collections.immutable.persistentListOf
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
import studio.surfaces.search.SearchFeedback
import studio.surfaces.search.SearchKind
import studio.surfaces.search.SearchResults
import studio.surfaces.search.SearchScope
import studio.surfaces.search.SearchSurface
import studio.surfaces.search.displayText
import studio.surfaces.search.searchSurface
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Both the focused search journey and whole-episode run use the real field and confirmation controls. */
internal class MountedReason(
    private val run: ToolSession,
    private val submit: (Input, () -> Unit) -> Unit,
) {
    private val frames = ViewFrames()
    private val input = TextFieldState()
    private var accepted = false
    private var use = ""
    private var confirm = ""
    private var restore = ""
    private var voiceLabel = ""
    private val opened = mutableListOf<Pair<ThreadId, Long>>()
    private val jump = SearchSurface<ThreadId> { id, seq -> opened.add(id to seq) }

    fun text() {
        val answer = run.choice.options.first()
        val flag = answer.flags.single()
        val target = answer.targets.single() as Target.Message
        assertTrue(flag !in run.step.world.flags)
        PhoneSearch(run.session, run.title).use { index ->
            SearchResults(run.session, jump).use { page ->
                val checks = SearchAnswer({ error("Miss on matching row") }, { accepted = it })
                val actions = SearchActions(index, EmptyCoroutineContext, {}, persistentListOf(), checks)
                exercise(page, actions, target)
            }
        }
        assertTrue(accepted && flag in run.step.world.flags)
        run.verify()
    }

    fun voice() {
        val target =
            run.choice.options[ONE]
                .targets
                .single() as Target.Message
        val flag =
            run.choice.options
                .first()
                .flags
                .single()
        val rows =
            run.state.view
                .items(OpContext.InThread(target.thread))
                .filterIsInstance<Item.Bubble>()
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
                    submit(Input.Submit(run.index, target.thread, note.seq)) { button.click() }
                }
            }
        }
        assertTrue(accepted && flag !in run.step.world.flags)
        run.verify()
    }

    fun unrelated() {
        val answer =
            run.choice.options
                .first()
                .targets
                .single() as Target.Message
        val fragment = Fold.normalize(run.unrelatedMessage(answer.thread).body.displayText())
        val start = run.state
        val feedback = SearchFeedback(run.session)
        val plugin =
            searchSurface(run.session, run.title, EmptyCoroutineContext, { _, _ -> error("Unexpected jump") }, feedback)
        val request = SurfaceRequest(plugin.kind, checkNotNull(start.interaction))
        var hint = ""
        frames.mount { view ->
            view.setContent {
                StudioTheme(dark = false) {
                    use = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
                    confirm = Studio.lexicon.text(LexKeys.DECISION_CONFIRM)
                    hint = start.toolMissLine ?: Studio.lexicon.text(LexKeys.TOOL_MISS_DEFAULT)
                    plugin.Surface(request, NoAnswer)
                }
            }
            val edit = view.nodes().mapNotNull { it.config.getOrNull(SemanticsActions.SetText)?.action }.single()
            assertTrue(edit(AnnotatedString(fragment)))
            val button = view.confirmation(fragment)
            assertTrue(view.nodes().none { it.hasText(hint) })
            button.click()
            run.settle()
            assertTrue(view.nodes().any { it.hasText(hint) })
            frames.advance(BEFORE_EXPIRY)
            assertTrue(view.nodes().any { it.hasText(hint) })
            frames.advance(AFTER_EXPIRY)
            assertTrue(view.nodes().none { it.hasText(hint) })
        }
        assertEquals(start.interaction, run.state.interaction)
        assertEquals(start.committedInputs, run.state.committedInputs)
        assertEquals(mapOf(run.index to ONE), feedback.choices.statistics(run.state))
        run.verify()
    }

    private fun exercise(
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
            submit(Input.Submit(run.index, thread, seq.toInt())) { confirmation.click() }
        }
    }

    private fun ComposeView.confirmation(fragment: String): SemanticsNode {
        val restored = nodes()
        val bounds = restored.result(fragment).boundsInRoot
        restored.single { it.hasText(use) && it.boundsInRoot.center.y in bounds.top..bounds.bottom }.click()
        frames.advance(ViewConfiguration.getDoubleTapTimeout().toLong())
        return nodes().single { it.hasText(confirm) }
    }

    private fun mounted(
        page: SearchResults,
        actions: SearchActions,
        scope: SearchScope,
        verify: (ComposeView) -> Unit,
    ) {
        frames.mount { view ->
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
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { fragment in Fold.normalize(it.text) }
        }

    private fun SemanticsNode.hasText(label: String): Boolean =
        config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label }

    private fun SemanticsNode.click() {
        assertTrue(config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        repeat(PASSES) {
            frames.advance(SETTLE_MS)
            measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(ZERO, ZERO, WIDTH, HEIGHT)
            (getChildAt(ZERO) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(ZERO) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
    }

    private object NoAnswer : SurfaceHost<Target> {
        override fun submit(target: Target) {
            error("A miss must not submit an input")
        }

        override fun choose(optionIndex: Int) {
            error("A miss must not select an option")
        }

        override fun dismiss() {
            error("Search must remain open on a miss")
        }
    }

    private companion object {
        const val BEFORE_EXPIRY = 1_500L
        const val AFTER_EXPIRY = 100L
        const val PASSES = 2
        const val SETTLE_MS = 112L
        const val WIDTH = 412
        const val HEIGHT = 915
    }
}
