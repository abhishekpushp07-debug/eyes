package studio.apps.chat

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.LocalConversationProof
import studio.apps.chat.proof.ConversationProof
import studio.apps.chat.proof.ProofPresentation
import studio.apps.chat.timeline.EarlierAccess
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.apps.chat.timeline.LocalTextRoute
import studio.apps.chat.timeline.QuoteGestures
import studio.engine.director.Pace
import studio.engine.query.Pins
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalEvidenceAnchors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber")
internal class ProofMenuTest :
    ProofSessionFixture(),
    ProofPresentation {
    private val fixture = MediaSessionFixture()
    private val target = "Receipt number fifteen with the correct amount printed clearly"
    private lateinit var current: ConversationProof

    @Composable
    override fun Picker(
        proof: ConversationProof,
        inventory: Pins,
        unrelated: () -> Unit,
        quote: @Composable () -> Unit,
        content: @Composable () -> Unit,
    ) {
        current = proof
        content()
    }

    @Composable
    override fun Pin(
        key: String,
        inventory: Pins,
    ) = BasicText(key)

    private fun passage(): EpisodePack {
        val other =
            fixture.cast.contacts
                .single { it.kind != ContactKind.ME }
                .id
        val pin = PinId("item")
        val options = listOf(OptionDef("Proof", pins = listOf(pin)))
        val question = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Show", null, options)
        val ops =
            buildList {
                add(Op.Enter(fixture.context))
                add(Op.Grant(pin))
                repeat(36) { add(Op.Say(other, Body.Text(if (it == 15) target else "Note $it"))) }
                add(Op.Ask(0))
                add(Op.Lock("Done", true))
            }
        return EpisodePack(fixture.pack.header, ops, listOf(question), pins = listOf(PinDef(pin, "Test", "")))
    }

    @Test
    fun onlyTheProofThreadCanOfferItsTextActions() =
        exercise { time, owner ->
            val host = time.director
            val row =
                host.state.value.view
                    .items(context)
                    .single { it.seq == host.anchorLine() } as Item.Bubble
            val proof = ConversationProof(checkNotNull(owner.open()), emptySet()) { time.nowMs }
            val gestures = QuoteGestures({}, { error("Unexpected Reply") }, selectableText = true) { false }
            val routes = mutableMapOf<ThreadId, Int?>()
            val other = ThreadId("other")
            val headers = listOf(other, proof.thread).associateWith { EarlierAccess(it, EvidenceAnchors()) { true } }
            withConversation(content = {
                StudioTheme(reduceMotion = true) {
                    for ((thread, access) in headers) {
                        CompositionLocalProvider(
                            LocalConversationProof provides proof,
                            LocalEarlierAccess provides access,
                        ) {
                            gestures.bubble(row, false) {
                                val seq = LocalTextRoute.current?.seq
                                SideEffect { routes[thread] = seq }
                            }
                        }
                    }
                }
            }) {
                assertEquals(mapOf(other to null, proof.thread to row.seq), routes)
                assertFalse(proof.picking())
            }
        }

    @Test
    fun clippedProofKeepsAttachAndSelectionOnTheSameMessage() {
        val pack = passage()
        fixture.playing(pack).use { time ->
            val chat = TimelinePassage(fixture, time, pack)
            chat.session.intent(Intent.SetPace(Pace.INSTANT))
            chat.open()
            chat.until { it.interaction != null }
            chat.readThrough(chat.items.size)
            val seq =
                chat.items
                    .filterIsInstance<Item.Bubble>()
                    .single { it.body == Body.Text(target) }
                    .seq
            val graph = InstalledChat(chat.session, fixture.title, pack, tools = ChatTools(proof = this))
            graph.host.use { host ->
                val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
                val route =
                    AppRoute(
                        fixture.cast.threads
                            .single()
                            .host,
                        fixture.thread,
                    )
                val anchors = EvidenceAnchors()
                withConversation(ChatViewport(412, 640, 1.3f), {
                    StudioTheme(reduceMotion = true) {
                        CompositionLocalProvider(
                            LocalStudioLexicon provides host.lex,
                            LocalEvidenceAnchors provides anchors,
                        ) { plugin.Screen(route, host) }
                    }
                }) { it.checkCut(seq) }
            }
        }
    }

    private fun ComposeView.checkCut(seq: Int) {
        settleChat(30)
        assertTrue(checkNotNull(timelineNode().config[SemanticsActions.ScrollToIndex].action)(10))
        settleChat(36)
        val stale = position(48)
        position(47)
        assertTrue(stale.none { it() })
        openMore()
        val saved = options()
        position(48)
        assertTrue(saved.none { it() })
        position(1)
        val (attach, hold) = options()
        assertTrue(saved.none { it() })
        assertTrue(attach())
        assertFalse(hold() || attach())
        checkQuote(seq)
        settleChat(12)
        val (fresh, longPress, tap) = position(48)
        assertTrue(stale.none { it() })
        assertTrue(longPress())
        assertFalse(stale.last()())
        assertTrue(tap())
        assertTrue(fresh())
        checkQuote(seq)
        position(47)
        openMore()
        val (_, choose) = options()
        assertTrue(choose())
        settleChat(12)
        assertTrue(fixture.words.text(LexKeys.LIVE_MENU_INFO) in mediaLabels())
        assertFalse(current.picking())
    }

    private fun checkQuote(seq: Int) {
        assertTrue(current.picking())
        assertEquals(seq, current.quote)
        current.dismiss()
    }

    private fun ComposeView.position(visible: Int): List<() -> Boolean> {
        val history = timelineNode()
        val scroll = checkNotNull(history.config[SemanticsActions.ScrollBy].action)
        assertTrue(scroll(0f, history.boundsInRoot.top + visible - messageNode(target).boundsInRoot.bottom))
        settleChat(40)
        val owners =
            listOf(false, true).map { merged ->
                val row = mediaNodes(merged).single { it.chatLabel()?.contains(target) == true }
                assertEquals(visible.toFloat(), row.boundsInWindow.height)
                if (visible < 48) {
                    assertFalse(SemanticsActions.CustomActions in row.config)
                    assertFalse(SemanticsActions.OnClick in row.config)
                    assertFalse(SemanticsActions.OnLongClick in row.config)
                    emptyList()
                } else {
                    row.checkTarget()
                    val action = row.config[SemanticsActions.CustomActions].single()
                    assertEquals(fixture.words.text(LexKeys.EVIDENCE_ATTACH), action.label)
                    listOf(
                        action.action,
                        checkNotNull(row.config[SemanticsActions.OnLongClick].action),
                        checkNotNull(row.config[SemanticsActions.OnClick].action),
                    )
                }
            }
        assertEquals(owners.first(), owners.last())
        return owners.first()
    }

    private fun ComposeView.openMore() {
        val more = messageNode(fixture.words.text(LexKeys.CHAT_MORE))
        more.checkTarget()
        TimelineFinger(this, more.boundsInRoot.center).lift()
        settleChat(12)
    }

    private fun ComposeView.options(): List<() -> Boolean> {
        val options = popupNodes(this).filter { target in it.text() }
        assertTrue(options.none { it.text().startsWith(fixture.words.text(LexKeys.LIVE_REPLY_ACTION)) })
        return listOf(LexKeys.EVIDENCE_ATTACH, LexKeys.DECISION_SHOW_OPTIONS).map { key ->
            val option = options.single { it.text().startsWith(fixture.words.text(key)) }
            option.checkTarget()
            checkNotNull(option.config[SemanticsActions.OnClick].action)
        }
    }

    private fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }

    private fun SemanticsNode.checkTarget() {
        assertTrue(layoutInfo.isPlaced && computeEffectiveAlpha() == 1f)
        assertTrue(boundsInWindow.width >= 48f && boundsInWindow.height >= 48f)
        val touch = touchBoundsInRoot.intersect(boundsInRoot)
        assertTrue(touch.width >= 48f && touch.height >= 48f)
    }
}
