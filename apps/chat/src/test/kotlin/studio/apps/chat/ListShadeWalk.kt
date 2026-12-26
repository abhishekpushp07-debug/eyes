package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.EpisodeId
import studio.kernel.ThreadId
import studio.script.model.AttentionMode
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals identify synthetic operations and gesture positions.
@Suppress("MagicNumber")
internal class ListShadeWalk {
    private var held: Float? = null
    private val example = ArtworkEpisode()
    private val original = example.titlePack
    private val hostApp =
        original.cast.threads
            .single()
            .host
    private val contacts = original.cast.contacts
    private val player = contacts.single { it.kind == ContactKind.ME }
    private val peer = contacts.single { it.id != player.id }
    private val header = example.pack.header
    private val desks = List(DESKS) { desk("desk-$it", "Desk $it", preexisting = true) }
    private val rising = desk("rising", "Delivery", preexisting = true)
    private val inserted = desk("inserted", "Dispatch", preexisting = false)
    private val title = original.copy(cast = Cast(contacts, desks + rising + inserted), manifest = manifest())
    private val pack = EpisodePack(header, script()).withAssets(false, emptyList()).withHashes()

    private fun desk(
        id: String,
        name: String,
        preexisting: Boolean,
    ): ThreadDef =
        ThreadDef(
            ThreadId(id),
            name,
            ThreadKind.GROUP,
            name,
            hostApp,
            contacts.map { it.id },
            preexisting = preexisting,
        )

    private fun manifest(): TitleManifest =
        with(original.manifest) {
            val episode = EpisodeRef(EpisodeId("list"), 1, "list.txt")
            TitleManifest(
                id,
                name,
                version,
                engineApi,
                seasons = listOf(SeasonDef(header.season, "List", listOf(episode))),
                pacing = pacing.copy(maxTypingMs = 450L),
                attention = AttentionMode.FREE,
            )
        }

    private fun script(): List<Op> =
        buildList {
            add(Op.Enter(OpContext.InThread(desks.first().id)))
            add(Op.Say(peer.id, Body.Text("Opening")))
            add(Op.Say(player.id, Body.Text("Ready")))
            add(Op.Hold(HOLD))
            add(Op.Enter(OpContext.InThread(rising.id)))
            add(Op.Say(peer.id, Body.Text(DELIVERY)))
            add(Op.Hold(HOLD))
            add(Op.Enter(OpContext.InThread(inserted.id)))
            add(Op.Say(peer.id, Body.Text(FIRST_UNREAD)))
            repeat(UNREAD - 1) {
                val note = "Dispatch note ${it + 2}. Count every box on this shelf before the afternoon pickup."
                add(Op.Say(peer.id, Body.Text(note)))
            }
            add(Op.Say(player.id, Body.Text("Waiting")))
            add(Op.Lock("Finished", true))
        }

    fun run() =
        ExchangeSlot(title, pack).use { slot ->
            val session = slot.open()
            try {
                start(slot, session)
                val before = slot.committed(session)
                assertEquals(listOf(Input.Send), before)
                mount(slot, session)
                assertEquals(before, slot.committed(session))
            } finally {
                slot.release(session)
            }
            val restored = slot.open()
            try {
                assertEquals(inserted.id, restored.state.value.viewState.openThread)
                mount(slot, restored)
            } finally {
                slot.release(restored)
            }
        }

    private fun start(
        slot: ExchangeSlot,
        session: TitleSession,
    ) {
        val clock = slot.timer
        // The first notice is delivered after the opening typing interval.
        clock.advanceUntilIdle()
        session.intent(
            Intent.Unlock(
                session.state.value.director.notices
                    .single { it.seq != null && it.sender == peer.id },
            ),
        )
        clock.advanceUntilIdle()
        assertNotNull(session.state.value.director.ready)
        session.intent(Intent.Play(Input.Send))
        clock.advance(NOW)
        val view = session.state.value.view
        assertTrue(view.items(OpContext.InThread(rising.id)).isEmpty())
    }

    private fun mount(
        slot: ExchangeSlot,
        session: TitleSession,
    ) {
        val graph = InstalledChat(session, title, pack)
        val plugins = Plugins(ChatPlugins.forTitle(title), listOf(ExchangeSheet))
        val phone = PhoneInstallation(session, title, plugins, slot.timer.clock) { graph.services }
        graph.host.use {
            withConversation(ChatViewport(412, 915), {
                StudioTheme(title.manifest.phone, reduceMotion = true) {
                    StoryPhone(phone, { null }, emit = {}, leave = {})
                }
            }) { view ->
                view.settleChat(SETTLE)
                held?.let { return@withConversation assertEquals(it, view.readingPlace()) }
                if (view.visibleLabels().none { it == "Chats" }) SemanticDriver(view).tap("Home")
                SemanticDriver(view).tap("Chats")
                view.readRising(slot, session)
                view.checkInsertionAndShade(slot, session)
            }
        }
    }

    private fun ComposeView.readRising(
        slot: ExchangeSlot,
        session: TitleSession,
    ) {
        assertTrue(listRows().first().chatLabel()?.contains(DELIVERY) != true)

        fun arrivals() =
            session.state.value.view
                .items(OpContext.InThread(rising.id))
        advanceUntil(slot) { arrivals().isNotEmpty() }
        val row = listRows().first()
        val label = assertNotNull(row.chatLabel())
        assertTrue(label.contains(DELIVERY) && label.contains("1 unread"), label)
        val seq = arrivals().single().seq
        assertNull(session.state.value.readThrough[rising.id])
        SemanticDriver(this).tap(label)
        advanceUntil(slot) { session.state.value.readThrough[rising.id] == seq }
        back()
        val read = assertNotNull(listRows().first().chatLabel())
        assertTrue(DELIVERY in read && "1 unread" !in read, read)
    }

    private fun ComposeView.checkInsertionAndShade(
        slot: ExchangeSlot,
        session: TitleSession,
    ) {
        scrollTo(ANCHOR_INDEX)
        val vertical = chatNodes().single { it.config.contains(SemanticsActions.ScrollBy) }
        assertTrue(vertical.config[SemanticsActions.ScrollBy].action?.invoke(0f, ANCHOR_OFFSET) == true)
        settleChat(SETTLE)
        val before = listAnchor()
        val context = OpContext.InThread(inserted.id)
        advanceUntil(slot) {
            session.state.value.view
                .items(context)
                .size == UNREAD
        }
        assertEquals(before, listAnchor())
        pullShade()
        val notice =
            chatNodes().single { node ->
                node.config.contains(SemanticsActions.OnClick) && node.chatLabel()?.contains(LAST_UNREAD) == true
            }
        assertTrue(notice.config[SemanticsActions.OnClick].action?.invoke() == true)
        advanceUntil(slot) { session.state.value.viewState.openThread == inserted.id }
        val shown = listRows().mapNotNull { it.chatLabel() }
        assertTrue(shown.any { FIRST_UNREAD in it }, "First unread row missing from $shown")
        assertTrue(shown.none { LAST_UNREAD in it }, "Shade jump left the newest row in view")
        val list = timelineNode().boundsInRoot
        val finger = TimelineFinger(this, Offset(list.right - 12f, list.center.y))
        finger.moveBy(-34f)
        finger.moveBy(-182f)
        settleChat()
        slot.timer.advance(NOW)
        held = readingPlace()
        back()
        slot.timer.advance(NOW)
        finger.lift()
        assertEquals(before, listAnchor())
        scrollTo(0)
        val latest = listRows().single { it.chatLabel()?.contains(LAST_UNREAD) == true }
        SemanticDriver(this).tap(assertNotNull(latest.chatLabel()))
        advanceUntil(slot) { session.state.value.viewState.openThread == inserted.id }
        assertEquals(held, readingPlace())
    }

    // Compare to the dock, as the keyboard can change height when the process is rebuilt.
    private fun ComposeView.readingPlace(): Float {
        val row = listRows().single { it.chatLabel()?.startsWith("Dispatch note 10.") == true }
        return timelineNode().boundsInRoot.bottom - row.boundsInRoot.top
    }

    private fun ComposeView.advanceUntil(
        slot: ExchangeSlot,
        ready: () -> Boolean,
    ) {
        repeat(ATTEMPTS) {
            if (ready()) {
                settleChat(SETTLE)
                return
            }
            slot.timer.advance(TICK)
            settleChat()
        }
        error("The expected playback state was never reached")
    }

    private fun ComposeView.listRows() =
        chatNodes()
            .filter {
                it.config.contains(SemanticsActions.OnLongClick) && !it.boundsInRoot.isEmpty && it.chatLabel() != null
            }.sortedBy { it.boundsInRoot.top }

    private fun ComposeView.listAnchor(): Pair<String?, Float> {
        val row = listRows().filter { it.chatLabel()?.startsWith("Desk ") == true }[1]
        return row.chatLabel() to row.boundsInRoot.top
    }

    private fun ComposeView.back() {
        (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        settleChat(SETTLE)
    }

    private fun ComposeView.scrollTo(index: Int) {
        val list = chatNodes().single { it.config.contains(SemanticsActions.ScrollToIndex) }
        assertTrue(list.config[SemanticsActions.ScrollToIndex].action?.invoke(index) == true)
        settleChat(SETTLE)
    }

    private fun ComposeView.pullShade() {
        val start = timelineText("${title.manifest.phone.battery}%").boundsInRoot.center
        val distance = (height - start.y) * 0.75f
        val finger = TimelineFinger(this, start)
        repeat(2) { finger.moveBy(distance / 2) }
        finger.lift()
        settleChat(SETTLE)
    }

    private companion object {
        const val DESKS = 14
        const val HOLD = 8
        const val UNREAD = 18
        const val DELIVERY = "Parcel reached the desk"
        const val FIRST_UNREAD = "First dispatch note"
        const val LAST_UNREAD = "Dispatch note 18"
        const val NOW = 0L
        const val TICK = 160L
        const val ATTEMPTS = 260
        const val SETTLE = 36
        const val ANCHOR_INDEX = 5
        const val ANCHOR_OFFSET = 24f
    }
}
