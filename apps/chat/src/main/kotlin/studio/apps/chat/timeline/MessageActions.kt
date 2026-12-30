package studio.apps.chat.timeline

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import studio.apps.chat.chatLinks
import studio.apps.chat.chatPlayback
import studio.apps.chat.chatSheetBody
import studio.apps.chat.gesture.MessageActions
import studio.apps.chat.gesture.MessageMenu
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.live.ChatCues
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.live.LocalSenderOrder
import studio.apps.chat.live.MessageInfo
import studio.apps.chat.live.alsoTold
import studio.apps.chat.live.messageInfo
import studio.apps.chat.live.messageTime
import studio.apps.chat.live.rememberChatCues
import studio.apps.chat.media.LocalViewerCoverage
import studio.apps.chat.media.ViewerCoverage
import studio.apps.chat.media.pictureInfo
import studio.apps.chat.media.readPicture
import studio.apps.chat.savedLine
import studio.engine.edit.sources
import studio.engine.session.Intent
import studio.engine.session.SaveHealth
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.rememberAnswerPrompt
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.PhoneOverlayHost

private const val NO_SELECTION = -1
private const val EMPTY_WIDTH = 0

/** Keep the selected id independent of the newest row and retire all actions when its frame leaves. */
@Composable
internal fun messageActions(
    host: AppPluginHost,
    selection: ConversationSelection,
    graphics: MessageGraphics,
    messages: RevealedRows,
    timeline: @Composable (Boolean) -> Unit,
) {
    var full by remember(selection) { mutableStateOf(false) }
    var details by remember(selection) { mutableStateOf<MessageTarget?>(null) }
    val cues = rememberChatCues(host)
    val scope = rememberCoroutineScope()

    fun leave() {
        full = false
        details = null
        if (!selection.state.clear()) return
    }
    val info = details
    val seq = info?.seq ?: selection.activeKey()
    val items = messages.items
    val index = seq?.let { key -> items.binarySearchBy(key) { it.seq.toLong() } } ?: NO_SELECTION
    val row = items.getOrNull(index) as? Item.Bubble
    val actions =
        row?.let { item ->
            BottomSheet(host.lex.text(LexKeys.LIVE_MENU_INFO)) {
                if (info != null) {
                    val typed = items.getOrNull(index.dec()).typedAt()
                    chatSheetBody { graphics.details(host, info, item, typed, messages.edit(item), ::leave) }
                } else {
                    selection.messageOptions(host, graphics.cast.thread.id, item, save = { target ->
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            host.saveMessage(target, cues) { full = true }
                        }
                        true
                    }) { details = it }
                }
            }
        }
    val overlay = if (full) limitSheet(host) else actions
    val cover = remember(selection) { ViewerCoverage() }
    if (overlay != null) cover.cover()
    CompositionLocalProvider(LocalViewerCoverage provides cover, LocalSenderOrder provides graphics.cast.order) {
        PhoneOverlayHost(overlay, onDismiss = ::leave) { timeline(overlay != null) }
    }
}

private fun limitSheet(host: AppPluginHost) =
    BottomSheet(host.lex.text(LexKeys.EVIDENCE_TITLE)) {
        chatSheetBody { Text(host.lex.text(LexKeys.EVIDENCE_LIMIT)) }
    }

@Composable
private fun MessageGraphics.details(
    host: AppPluginHost,
    target: MessageTarget,
    row: Item.Bubble,
    typed: StoryInstant?,
    edit: Reworded?,
    leave: () -> Unit,
) {
    val sender = cast.sender(row.from)
    val receipt = if (row.from == cast.player) receipts?.owner?.status(target.seq) else null
    val file = if (row.body is Body.Media) host.pictureInfo(target.thread, row) else null
    val date = if (row.meta.dated) row.at?.date?.format() else null
    val details = MessageInfo.Details(file, date, row.meta.setAt, edit)
    val info = MessageInfo(sender, row.messageTime, receipt, typed, details)
    val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    Column(Modifier.verticalScroll(rememberScrollState())) {
        messageInfo(target, info, host.lex, style) { host.readPicture(it.thread, row) }
        alsoTold(host, target, style, leave)
    }
}

@Composable
internal fun ConversationSelection.messageOptions(
    host: AppPluginHost,
    thread: ThreadId,
    row: Item.Bubble,
    save: (MessageTarget) -> Boolean,
    info: (MessageTarget) -> Unit,
) {
    val frame =
        host
            .chatPlayback()
            ?.session
            ?.state
            ?.collectAsStateWithLifecycle()
            ?.value
    val answer = frame?.let { MessageAnswer(host, it, thread, row) }
    val miss = LocalAnswerMiss.current
    val actions =
        MessageActions(
            save = save,
            pinCue = {},
            submit = { answer?.submit(it, miss) },
            info = info,
            acceptsMessage = { answer?.available() == true },
        )
    val menu = MessageMenu(thread, state, host.lex, actions)
    val links = LocalArgumentLinks.current
    val attach = state.key?.let { links?.message(thread, it.toInt()) }
    val style = Studio.type.label.copy(color = Studio.colors.accent)
    val label = menu.labels(host, attach != null)
    key(frame, row, attach) {
        val prompt = rememberAnswerPrompt()
        if (prompt.visible) {
            prompt.Show()
        } else {
            selectionActions(this, attach != null || actions.acceptsMessage(), style, label) { id, action ->
                if (action == SelectionAction.USE_AS_ANSWER && attach == null && answer != null) {
                    if (menu.canChoose(id, action)) prompt.select(answer.preview()) { menu.choose(id, action) }
                } else {
                    dispatch(id, action, attach, menu)
                }
            }
        }
    }
}

private fun MessageMenu.labels(
    host: AppPluginHost,
    argument: Boolean,
): (SelectionAction) -> String =
    { action ->
        if (action == SelectionAction.USE_AS_ANSWER && argument) host.lex.text(LexKeys.ARGUMENT_USE) else label(action)
    }

private fun ConversationSelection.dispatch(
    key: Long,
    action: SelectionAction,
    attach: (() -> Boolean)?,
    menu: MessageMenu,
) {
    if (action == SelectionAction.USE_AS_ANSWER && attach != null) {
        if (state.key == key && attach()) state.clear()
    } else {
        menu.choose(key, action)
    }
}

/** Cue only the committed grant. Failed writes, duplicate bookmarks and replaced sessions stay silent. */
internal suspend fun AppPluginHost.saveMessage(
    target: MessageTarget,
    cues: ChatCues,
    atLimit: () -> Unit = {},
) {
    val playback = chatPlayback() ?: return
    val state = playback.session.state
    val before = state.value
    val input = pinInput(target, atLimit) ?: return
    intent(Intent.Play(input))
    val result =
        state.first {
            it !== before && (it.lastRejection != null || !playback.owns(it) || holds(input, target))
        }
    // A manual story grant has its own director cue and dock receipt.
    if (input is Input.SavePin && result.lastRejection == null &&
        result.saveHealth == SaveHealth.OK && chatPlayback() === playback
    ) {
        cues.request(ChatEvent.PIN)
    }
}

private suspend fun AppPluginHost.holds(
    input: Input,
    target: MessageTarget,
): Boolean = if (input is Input.PinIt) input.pin in session.pins.first().held else saved(target)

private suspend fun AppPluginHost.pinInput(
    target: MessageTarget,
    atLimit: () -> Unit,
): Input? {
    val offered = session.matchingOffer(target.thread, target.seq.toInt())
    if (offered != null) return Input.PinIt(offered)
    if (saved(target)) return null
    if (session.canSavePin()) return Input.SavePin(target.thread, sources(target).last())
    atLimit()
    return null
}

private suspend fun AppPluginHost.saved(target: MessageTarget): Boolean {
    val thread = title.cast.threads.singleOrNull { it.id == target.thread } ?: return false
    val view =
        chatPlayback()
            ?.session
            ?.state
            ?.value
            ?.view ?: return false
    return thread.chatLinks(view).savedLine(target, session, sources(target)) != null
}

/** An edited message has a line for each of its wordings. The last of them is what it says now. */
private fun AppPluginHost.sources(target: MessageTarget): List<Int> {
    val seq = target.seq.toInt()
    val view =
        chatPlayback()
            ?.session
            ?.state
            ?.value
            ?.view
    return view?.sources(OpContext.InThread(target.thread), seq) ?: listOf(seq)
}

/** Measure the padded rows while letting a modal occupy the entire conversation. */
@Composable
internal fun conversationViewport(content: @Composable (Int, Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val inset = Studio.dimens.space12
        val edge = with(LocalDensity.current) { inset.roundToPx() }
        val width = (constraints.maxWidth - edge - edge).coerceAtLeast(EMPTY_WIDTH)
        content(width, Modifier.fillMaxSize().padding(horizontal = inset))
    }
}
