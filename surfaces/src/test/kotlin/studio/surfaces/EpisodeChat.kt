package studio.surfaces

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import studio.apps.chat.ChatPlugins
import studio.apps.chat.ChatServices
import studio.engine.query.earlierMessageGrant
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator

/** Mount a public messenger plugin against the same session that journals every other tool. */
internal class EpisodeChat(
    private val phone: ToolSession,
) : PhoneNavigator<AppRoute, SurfaceRequest>,
    AutoCloseable {
    private val services = ChatServices(phone.session, phone.pack, EpisodeMedia, EpisodeMedia)
    private val host = SessionPhoneHost(phone.session, phone.title, this, services) {}
    private val plugins = ChatPlugins.forTitle(phone.title)
    private val opened = mutableListOf<AppRoute>()

    fun send() {
        val route = checkNotNull(phone.state.director.ready).context as OpContext.InThread
        val count = phone.state.committedInputs
        withChat(route.id) { activateLabel(host.lex.text(LexKeys.LIVE_SEND)) }
        check(phone.state.committedInputs == count.inc()) { "Send ignored at input $count" }
    }

    fun reply(label: String) {
        val focus = phone.state.director.focus as OpContext.InThread
        withChat(focus.id) { activateLabel(label) }
    }

    fun openDirect(id: ThreadId) {
        val thread =
            phone.title.cast.threads
                .single { it.id == id }
        withChat(id, list = true) {
            val before = phone.state.committedInputs
            val row = threadCell(thread.title, phone.title.cast.threads.size)
            val open = checkNotNull(row.config.getOrNull(SemanticsActions.OnClick)?.action)
            check(open())
            check(!open())
            phone.time.advanceUntilIdle()
            advance(FRAME)
            phone.time.advanceUntilIdle()
            advance(FRAME)
            val current = phone.state
            check(opened == listOf(AppRoute(thread.host, id)) && current.committedInputs == before.inc()) {
                "Thread input $before -> ${current.committedInputs}, opened ${opened.size}, " +
                    "mode ${current.director.mode}, reveal ${current.view.revealed}/${current.director.revealed}"
            }
        }
    }

    fun save(pin: PinId) {
        val thread = checkNotNull(opened.single().thread)
        val rows =
            phone.state.view
                .items(OpContext.InThread(thread))
                .filterIsInstance<Item.Bubble>()
        if (rows.isEmpty()) {
            saveEarlier(thread, pin)
            return
        }
        val offer = rows.single { phone.session.selectors.matchingOffer(thread, it.seq) == pin }
        val message = (offer.body as Body.Text).text
        withChat(thread, at = offer.seq.toLong()) {
            val action =
                nodes()
                    .filter { message in it.description || message in it.label }
                    .mapNotNull { it.config.getOrNull(SemanticsActions.OnLongClick)?.action }
                    .single()
            check(action())
            val evidence = host.lex.text(LexKeys.EVIDENCE_TITLE)
            activateLabel(host.lex.text(LexKeys.LIVE_MENU_SAVE, "evidence" to evidence))
        }
    }

    private fun saveEarlier(
        thread: ThreadId,
        pin: PinId,
    ) {
        withChat(thread) {
            val before = phone.state
            check(before.earlierMessageGrant(thread) == pin)
            val label = host.lex.text(LexKeys.CHAT_EARLIER_MESSAGE)
            val source = nodes().single { it.label == label || it.description == label }
            check(!source.boundsInRoot.isEmpty)
            val open = checkNotNull(source.config.getOrNull(SemanticsActions.OnLongClick)?.action)
            check(open())
            advance(FRAME)
            phone.time.advanceUntilIdle()
            // The mounted read tracker publishes a receipt while the sheet is open.
            val after = phone.state
            check(checkNotNull(after.readThrough[thread]) > (before.readThrough[thread] ?: UNREAD))
            check(after.committedInputs == before.committedInputs && after.earlierMessageGrant(thread) == pin)
            val save = host.lex.text(LexKeys.EVIDENCE_SAVE)
            val button = nodes().single { it.clickable && (it.label == save || it.description == save) }
            check(!button.boundsInRoot.isEmpty)
            button.activate()
        }
    }

    private fun withChat(
        thread: ThreadId,
        list: Boolean = false,
        at: Long? = null,
        use: SpokenScreen.() -> Unit,
    ) {
        val definition =
            phone.title.cast.threads
                .single { it.id == thread }
        val app =
            phone.title.manifest.apps
                .single { it.id == definition.host }
        val screen = plugins.single { it.kind == app.kind }
        val route = AppRoute(app.id, thread.takeUnless { list }, at)
        val focus = if (list) OpContext.InApp(app.id) else OpContext.InThread(thread)
        if (phone.state.director.focus != focus) {
            phone.session.intent(Intent.Focus(focus))
            phone.time.advanceUntilIdle()
        }
        spokenScreen({ screen.Screen(route, host) }) {
            nodes()
            phone.time.advanceUntilIdle()
            nodes()
            use()
            phone.time.advanceUntilIdle()
            advance(FRAME)
            phone.time.advanceUntilIdle()
        }
    }

    override fun push(route: AppRoute) {
        opened.add(route)
        phone.session.intent(Intent.Focus(OpContext.InThread(checkNotNull(route.thread))))
    }

    override fun open(
        app: AppId,
        route: AppRoute,
    ) = error("Unexpected cross-app navigation")

    override fun back() = error("Unexpected back")

    override fun home() = error("Unexpected home")

    override fun showSurface(request: SurfaceRequest) = error("Unexpected question overlay")

    override fun close() = host.close()

    private fun SpokenScreen.threadCell(
        title: String,
        limit: Int,
    ): SemanticsNode {
        repeat(limit) {
            val page = nodes()
            page.singleOrNull { it.clickable && it.description.startsWith(title) }?.let { return it }
            val scroll = page.firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
            check(
                scroll?.invoke(HORIZONTAL, SCROLL) == true,
            ) { "Could not reach '$title' from ${page.map { it.description }}" }
            advance(SCROLL_MS)
        }
        error("The thread list never reached '$title'")
    }

    private companion object {
        const val UNREAD = 0
        const val HORIZONTAL = 0f
        const val SCROLL = 420f
        const val SCROLL_MS = 400L
        const val FRAME = 80L
    }
}

private fun SpokenScreen.activateLabel(text: String) {
    val candidates = nodes().filter(SemanticsNode::clickable)
    checkNotNull(candidates.singleOrNull { it.label == text || it.description == text }) {
        "Missing control '$text', found ${candidates.map { it.description.ifBlank { it.label } }}"
    }.activate()
}
