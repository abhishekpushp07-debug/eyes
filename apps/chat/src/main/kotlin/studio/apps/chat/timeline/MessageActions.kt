package studio.apps.chat.timeline

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
import studio.apps.chat.chatPlayback
import studio.apps.chat.chatSheetBody
import studio.apps.chat.gesture.MessageActions
import studio.apps.chat.gesture.MessageMenu
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.live.ChatCues
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.live.MessageInfo
import studio.apps.chat.live.ReceiptTimes
import studio.apps.chat.live.messageInfo
import studio.apps.chat.live.messageTime
import studio.apps.chat.live.rememberChatCues
import studio.apps.chat.media.LocalViewerCoverage
import studio.apps.chat.media.ViewerCoverage
import studio.apps.chat.media.pictureInfo
import studio.apps.chat.media.readPicture
import studio.engine.query.InteractionView
import studio.engine.session.Intent
import studio.engine.session.SaveHealth
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.LocalArgumentLinks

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
    val info = details
    val seq = info?.seq ?: selection.activeKey()
    val items = messages.items
    val index = seq?.let { key -> items.binarySearchBy(key) { it.seq.toLong() } } ?: NO_SELECTION
    val row = items.getOrNull(index) as? Item.Bubble
    val actions =
        row?.let { item ->
            BottomSheet(host.lex.text(LexKeys.LIVE_MENU_INFO)) {
                if (info != null) {
                    chatSheetBody { graphics.details(host, info, item, items.getOrNull(index.dec()).typedAt()) }
                } else {
                    selection.options(host, graphics, save = { target ->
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
    CompositionLocalProvider(LocalViewerCoverage provides cover) {
        OverlayHost(overlay, onDismiss = {
            full = false
            details = null
            if (!selection.state.clear()) return@OverlayHost
        }) { timeline(overlay != null) }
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
) {
    val sender = cast.sender(row.from)
    val times = row.messageTime?.let { receipts?.owner?.info(target.seq) ?: ReceiptTimes(it) }
    val file = if (row.body is Body.Media) host.pictureInfo(target.thread, row) else null
    val date = if (row.meta.dated) row.at?.date?.format() else null
    val details = MessageInfo.Details(file, date)
    val info = MessageInfo(sender, times, row.from == cast.player, typed, details)
    val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    messageInfo(target, info, host.lex, style) { host.readPicture(it.thread, row) }
}

@Composable
private fun ConversationSelection.options(
    host: AppPluginHost,
    graphics: MessageGraphics,
    save: (MessageTarget) -> Boolean,
    info: (MessageTarget) -> Unit,
) {
    val interaction by host.session.interaction.collectAsStateWithLifecycle(initialValue = null)
    val thread = graphics.cast.thread.id
    val actions =
        MessageActions(
            save = save,
            pinCue = {},
            submit = { target ->
                val question = interaction
                if (question != null && question.acceptsMessages()) {
                    host.intent(Intent.Play(Input.Submit(question.index, target.thread, target.seq.toInt())))
                }
            },
            info = info,
            acceptsMessage = { interaction?.acceptsMessages() == true },
        )
    val menu = MessageMenu(thread, state, host.lex, actions)
    val style = Studio.type.label.copy(color = Studio.colors.accent)
    val links = LocalArgumentLinks.current
    val attach = state.key?.let { links?.message(thread, it.toInt()) }
    val label: (SelectionAction) -> String = { action ->
        if (action == SelectionAction.USE_AS_ANSWER &&
            attach != null
        ) {
            host.lex.text(LexKeys.ARGUMENT_USE)
        } else {
            menu.label(action)
        }
    }
    selectionActions(this, attach != null || actions.acceptsMessage(), style, label) { key, action ->
        dispatch(key, action, attach, menu)
    }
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

private fun InteractionView.acceptsMessages(): Boolean = tool == "search" || actTargets.any { it is Target.Message }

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
    if (session.canSavePin()) return Input.SavePin(target.thread, target.seq.toInt())
    atLimit()
    return null
}

private suspend fun AppPluginHost.saved(target: MessageTarget): Boolean =
    session.pins
        .first()
        .saved
        .any { it.thread == target.thread && it.seq.toLong() == target.seq }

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
