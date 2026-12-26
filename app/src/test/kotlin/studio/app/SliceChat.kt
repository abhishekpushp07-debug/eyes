package studio.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import studio.engine.query.earlierMessageGrant
import studio.engine.query.selectors
import studio.engine.world.Item
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target

internal fun SlicePlayer.chat(id: ThreadId) {
    val initial = state.committedInputs
    if (state.director.focus == OpContext.InThread(id)) return
    val thread = title.cast.threads.single { it.id == id }
    tap("home", "Home")
    settle(APP_OPEN)
    val app = title.manifest.apps.single { it.id == thread.host }
    tap("app", app.label)
    settle(APP_OPEN)
    val target = findRow { it.labels().any { label -> label.startsWith(thread.title) } && it.action() != null }
    press("chats", target)
    advanceUntil("chat at input $initial, reveal ${state.view.revealed}") {
        state.director.focus == OpContext.InThread(id) || state.committedInputs > initial
    }
    settle(MENU_OPEN)
}

internal fun SlicePlayer.proof(
    pack: EpisodePack,
    key: PinId,
    open: (SemanticsNode) -> Unit = { check(it.config[SemanticsActions.CustomActions].single().action()) },
) {
    val anchor = checkNotNull(state.interaction?.anchor)
    chat(anchor.thread)
    val messages = state.view.items(OpContext.InThread(anchor.thread))
    val quote = messages.single { it.seq == anchor.seq } as Item.Bubble
    val words = (quote.body as Body.Text).text
    val attach = title.lexicon[LexKeys.EVIDENCE_ATTACH] ?: Lexicons.defaults.text(LexKeys.EVIDENCE_ATTACH)
    val unique = messages.count { ((it as? Item.Bubble)?.body as? Body.Text)?.text == words } == ONE
    val visible = if (unique) nodes().singleOrNull { it.offersProof(words, attach) } else null
    val line = visible ?: proofAnchor(anchor.seq, words, ::nodes, attach) { settle(ONE) }
    mark("conversation")
    open(line)
    settle(PICKER_OPEN)
    val card = pack.pins.single { it.id == key }.title
    mark("picker")
    press("proof", evidenceCard(card))
}

private fun SemanticsNode.offersProof(
    words: String,
    attach: String,
): Boolean =
    !boundsInWindow.isEmpty &&
        config.getOrNull(SemanticsActions.CustomActions)?.singleOrNull()?.label == attach &&
        containsLabel(words)

// The reverse timeline can open at an unread divider or a saved offset on either side of the quote.
internal fun proofAnchor(
    seq: Int,
    words: String,
    nodes: () -> List<SemanticsNode>,
    attach: String = Lexicons.defaults.text(LexKeys.EVIDENCE_ATTACH),
    step: () -> Unit,
): SemanticsNode {
    val key = seq.toLong()
    val targets =
        nodes().mapNotNull { node ->
            if (node.boundsInWindow.isEmpty || !node.config.contains(SemanticsProperties.VerticalScrollAxisRange)) {
                return@mapNotNull null
            }
            val scroll = node.config.getOrNull(SemanticsActions.ScrollToIndex)?.action ?: return@mapNotNull null
            val index = node.config.getOrNull(SemanticsProperties.IndexForKey)?.invoke(key) ?: return@mapNotNull null
            if (index < FIRST_INDEX) null else Triple(node.id, scroll, index)
        }
    val (list, scroll, index) = checkNotNull(targets.singleOrNull()) { "Proof timelines matching key: ${targets.size}" }
    check(scroll(index)) { "Proof timeline rejected the jump" }
    repeat(MENU_OPEN) { step() }
    val candidates =
        nodes().filter { node ->
            node.offersProof(words, attach) && generateSequence(node.parent) { it.parent }.any { it.id == list }
        }
    return checkNotNull(candidates.singleOrNull()) { "Visible proof targets after jump: ${candidates.size}" }
}

// The picker contains a grid, a scrollable sheet and sometimes a horizontal row of recent cards.
private fun SlicePlayer.evidenceCard(card: String): SemanticsNode {
    fun target() =
        nodes().firstOrNull { node ->
            !node.boundsInRoot.isEmpty && node.action() != null &&
                node.labels().any { it == card || it.startsWith("$card, ") }
        }
    val key = LexKeys.EVIDENCE_PICKER_SEARCH
    val label = title.lexicon[key] ?: Lexicons.defaults.text(key)

    fun search() =
        nodes().firstOrNull { node ->
            !node.boundsInRoot.isEmpty && label in node.labels() && node.config.contains(SemanticsActions.SetText)
        }
    advanceUntil("evidence picker") { search() != null }
    target()?.let { return it }
    val field = checkNotNull(search())
    check(field.config[SemanticsActions.SetText].action?.invoke(AnnotatedString(card)) == true)
    advanceUntil("evidence search") { target() != null }
    return checkNotNull(target())
}

internal fun SlicePlayer.findRow(match: (SemanticsNode) -> Boolean): SemanticsNode {
    repeat(SCROLL_LIMIT) {
        nodes().firstOrNull(match)?.let { return it }
        scroll(LIST_STEP)
    }
    error("Missing row at input ${state.committedInputs}")
}

private fun SemanticsNode.containsLabel(words: String): Boolean =
    labels().any { words in it } || children.any { it.containsLabel(words) }

internal fun SlicePlayer.saveOffer(
    thread: ThreadId,
    pin: PinId,
) {
    val rows = state.view.items(OpContext.InThread(thread)).filterIsInstance<Item.Bubble>()
    if (rows.isEmpty()) {
        check(state.earlierMessageGrant(thread) == pin) { "Earlier offer unavailable at ${state.director.mode}" }
        val earlier = Lexicons.defaults.text(LexKeys.CHAT_EARLIER_MESSAGE)
        val line = nodes().single { earlier in it.labels() }
        check(line.config[SemanticsActions.OnLongClick].action?.invoke() == true)
        settle(MENU_OPEN)
        tap("save", Lexicons.defaults.text(LexKeys.EVIDENCE_SAVE))
        return
    }
    val target = rows.single { session.selectors.matchingOffer(thread, it.seq) == pin }
    val words = (target.body as Body.Text).text
    val message = findRow { it.config.contains(SemanticsActions.OnLongClick) && it.containsLabel(words) }
    check(message.config[SemanticsActions.OnLongClick].action?.invoke() == true)
    settle(MENU_OPEN)
    val lex = Lexicons.defaults
    val evidence = lex.text(LexKeys.EVIDENCE_TITLE)
    tap("save", lex.text(LexKeys.LIVE_MENU_SAVE, "evidence" to evidence))
}

private const val ONE = 1
private const val FIRST_INDEX = 0
private const val APP_OPEN = 32
private const val MENU_OPEN = 24
private const val PICKER_OPEN = 28
private const val SCROLL_LIMIT = 12
