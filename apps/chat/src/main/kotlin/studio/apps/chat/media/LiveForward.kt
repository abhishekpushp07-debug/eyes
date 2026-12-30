package studio.apps.chat.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import studio.apps.chat.chatLinks
import studio.apps.chat.chatPlayback
import studio.engine.director.RevealedWorld
import studio.engine.phone.Phones
import studio.engine.query.mediaPreview
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute

private val counted = Regex("""(.+), ([1-9][0-9]*) (messages?)""")
private const val ONE = 1

/** Only the documented count suffix and spaced item separator carry structure. */
internal fun Body.Forward.card(): ForwardCard {
    val match = counted.matchEntire(what)
    if (match != null) {
        val (name, amount, unit) = match.destructured
        val count = amount.toIntOrNull()
        if (count != null && (count == ONE) == (unit == "message")) {
            return ForwardCard.Bundle(name, count, null)
        }
    }
    return ForwardCard.Items(what.split(" · "))
}

internal fun Cast.forwardSource(bundle: ForwardCard.Bundle): ThreadDef? {
    val declared = thread(bundle.sourceName) ?: return null
    return threads.singleOrNull { it.written == declared.written }
}

private data class Source(
    val route: AppRoute,
    val lines: List<String>,
)

private fun SessionState.source(
    thread: ThreadId,
    item: Item.Bubble,
    origin: ThreadDef,
    count: Int,
    lex: Lexicon,
): Source? {
    // From a chat on another phone only the card itself came along: not its last lines, and no way there.
    if (!allowsMedia() || !Phones.holds(this, OpContext.InThread(origin.id))) return null
    val current = view.items(OpContext.InThread(thread))
    val index = current.binarySearchBy(item.seq) { it.seq }
    if (current.getOrNull(index) !== item) return null
    val rows = view.items(OpContext.InThread(origin.id))
    if (rows.isEmpty()) return null
    val lines = view.preview(origin.id, rows, item.seq, count, lex)
    val route = origin.chatLinks(view).route(origin.id, rows.last().seq.toLong()) ?: return null
    return Source(route.asRoute(), lines)
}

/** With no explicit range, older messages are only attributable when the whole prefix matches. */
private fun RevealedWorld.preview(
    source: ThreadId,
    rows: List<Item>,
    before: Int,
    count: Int,
    lex: Lexicon,
): List<String> {
    val messages = rows.asSequence().takeWhile { it.seq < before }.filterIsInstance<Item.Bubble>()
    if (messages.count() != count) return emptyList()
    return messages
        .mapNotNull { (it.body as? Body.Text)?.text ?: mediaPreview(source, it, lex)?.text }
        .flatMap { it.lineSequence() }
        .take(PREVIEW_LIMIT)
        .toList()
}

@Composable
internal fun liveForward(
    host: AppPluginHost,
    thread: ThreadId,
    message: Item,
) {
    val item = message as? Item.Bubble ?: return
    val body = item.body as? Body.Forward ?: return
    val card = remember(body) { body.card() }
    val cast = host.title.cast
    val definition = remember(cast, card) { (card as? ForwardCard.Bundle)?.let(cast::forwardSource) }
    val active = host.chatPlayback() ?: return
    if (card !is ForwardCard.Bundle || definition == null) {
        forwardCardView(card, false, { emptySequence() }, {})
        return
    }
    val state = active.session.state.collectAsState()
    val source by remember(host, thread, active, definition, card, item) {
        derivedStateOf { state.value.source(thread, item, definition, card.count, host.lex) }
    }
    val route = source?.route
    val target = route?.let { ForwardTarget(definition.id.value, it.at) }
    val bundle = card.copy(source = target)
    forwardPreview(
        bundle,
        { bundle.visible(target != null) { source?.lines.orEmpty().asSequence() } },
        { host.openForward(thread, checkNotNull(route)) },
        current = { requested ->
            val latest = active.session.state.value
            requested == target && host.chatPlayback() === active &&
                latest.focusedSource(thread, item, definition, card.count, host.lex)?.route == route
        },
    )
}

private fun SessionState.focusedSource(
    thread: ThreadId,
    item: Item.Bubble,
    origin: ThreadDef,
    count: Int,
    lex: Lexicon,
): Source? {
    if (director.focus != OpContext.InThread(thread)) return null
    return source(thread, item, origin, count, lex)
}

private fun AppPluginHost.openForward(
    origin: ThreadId,
    route: AppRoute,
) {
    val app =
        title.cast.threads
            .singleOrNull { it.id == origin }
            ?.host ?: return
    if (app == route.app) nav.push(route) else nav.open(route.app, route)
}

private const val PREVIEW_LIMIT = 2
