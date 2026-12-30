package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.liveConversation
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.ContactId
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.concurrent.thread
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals

private const val ONE = "Send row 1."
private const val OTHER = "Keep row 1."

/**
 * He was killed while he had to choose (decision 161). After "Continue" the story stands still at once and nothing is told any
 * more, so the page gets no second frame that could mend it. A slow phone draws the page before it is awake.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ReplyAfterContinueTest {
    private val fixture = ArtworkEpisode()
    private val chat = OpContext.InThread(fixture.thread)

    private class Page(
        first: Lifecycle.State,
    ) : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = first }
    }

    private class Story(
        val session: TitleSession,
        private val time: VirtualDirector<TitleSession, *>,
    ) {
        fun does(
            intent: Intent,
            ms: Long = 1_000,
        ) {
            session.intent(intent)
            time.advance(ms)
        }

        /** Another thread is faster than the page: the page hears of it only when its own turn comes. */
        fun doesBehindThePage(intent: Intent) = thread { does(intent, ms = 0) }.join()
    }

    /** With [asked] false the question opens only when [check] lets it. */
    private fun openReply(
        page: Page,
        asked: Boolean = true,
        beside: @Composable (Story) -> Unit = {},
        check: ComposeView.(Story) -> Unit,
    ) {
        val options =
            listOf(
                ONE,
                OTHER,
            ).map { OptionDef(it, outcome = listOf(Op.Say(ContactId("artist"), Body.Text(it)))) }
        val question = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Pick", null, options)
        val pack =
            EpisodePack(fixture.pack.header, listOf(Op.Enter(chat), Op.Ask(0), Op.Lock("End", true)), listOf(question))
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, fixture.titlePack, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            val story = Story(session, time)
            story.does(Intent.Unlock())
            if (asked) story.asks()
            val graph = InstalledChat(session, fixture.titlePack, pack)
            val host = SessionPhoneHost(session, fixture.titlePack, graph, graph.services) {}
            withConversation(content = {
                StudioTheme {
                    CompositionLocalProvider(
                        LocalStudioLexicon provides Words.of("en"),
                        LocalLifecycleOwner provides page,
                    ) {
                        beside(story)
                        liveConversation(host, fixture.thread) {}
                    }
                }
            }) { view -> view.check(story) }
        }
    }

    /** As a save that was taken here comes back: the question is open, and no line will come that moves anything. */
    private fun Story.asks() {
        does(Intent.Focus(chat))
        assertEquals(
            DirectorMode.IDLE to chat,
            session.state.value.director
                .run { mode to focus },
        )
    }

    private fun ComposeView.replies(): List<String> =
        chatNodes()
            .mapNotNull {
                it.chatLabel() ?: it.config
                    .getOrNull(SemanticsProperties.Text)
                    ?.first()
                    ?.text
            }.filter { it == ONE || it == OTHER }

    @Test
    fun aPageThatIsAwakeOffersTheReplies() =
        openReply(Page(Lifecycle.State.RESUMED)) {
            assertEquals(listOf(ONE, OTHER), replies())
        }

    @Test
    fun aPageThatWasDrawnBeforeItWokeOffersThemToo() {
        val page = Page(Lifecycle.State.STARTED)
        openReply(page) {
            page.lifecycle.currentState = Lifecycle.State.RESUMED
            layoutChat()
            assertEquals(listOf(ONE, OTHER), replies())
        }
    }

    @Test
    fun aPageThatSleptForAMomentStillOffersThem() {
        val page = Page(Lifecycle.State.RESUMED)
        openReply(page) {
            for (state in listOf(Lifecycle.State.STARTED, Lifecycle.State.RESUMED)) {
                page.lifecycle.currentState = state
                layoutChat()
            }
            assertEquals(listOf(ONE, OTHER), replies())
        }
    }

    /**
     * The page draws the open question, but the story has just been paused and nobody has told the page. When the story goes on,
     * it stands exactly where it stood, so no other frame comes. What is drawn may only ask the frame that is drawn.
     */
    @Test
    fun aPageThatIsAMomentBehindTheStoryOffersThemToo() {
        var draws by mutableIntStateOf(0)
        val seen = mutableListOf<DirectorMode>()
        val faster: @Composable (Story) -> Unit = { story ->
            if (draws == 1) {
                story.doesBehindThePage(Intent.Pause)
                seen += story.session.state.value.director.mode
                SideEffect { story.doesBehindThePage(Intent.Resume) }
            }
        }
        openReply(Page(Lifecycle.State.RESUMED), asked = false, beside = faster) { story ->
            assertEquals(emptyList(), replies())
            story.asks()
            draws = 1
            layoutChat()
            assertEquals(listOf(DirectorMode.PAUSED), seen, "the story was ahead once, while the question was drawn")
            assertEquals(DirectorMode.IDLE, story.session.state.value.director.mode)
            assertEquals(listOf(ONE, OTHER), replies())
        }
    }
}
