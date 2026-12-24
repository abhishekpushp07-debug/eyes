package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.apps.chat.gesture.MessageActions
import studio.apps.chat.gesture.MessageMenu
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.live.MessageInfo
import studio.apps.chat.live.ReceiptTimes
import studio.apps.chat.live.messageInfo
import studio.engine.query.InteractionView
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.AppPluginHost

/** Keep the selected id independent of the newest row and retire all actions when its frame leaves. */
@Composable
internal fun messageActions(
    host: AppPluginHost,
    selection: ConversationSelection,
    graphics: MessageGraphics,
    items: List<Item>,
    timeline: @Composable (Boolean) -> Unit,
) {
    var details by remember(selection) { mutableStateOf<MessageTarget?>(null) }
    val info = details
    val seq = info?.seq ?: selection.activeKey()
    val row = seq?.let { key -> items.getOrNull(items.binarySearchBy(key) { it.seq.toLong() }) as? Item.Bubble }
    val overlay =
        row?.let { item ->
            BottomSheet(host.lex.text(LexKeys.LIVE_MENU_INFO)) {
                if (info != null) {
                    graphics.details(host, info, item)
                } else {
                    selection.options(host, graphics) { details = it }
                }
            }
        }
    OverlayHost(overlay, onDismiss = {
        details = null
        if (!selection.state.clear()) return@OverlayHost
    }) { timeline(overlay != null) }
}

@Composable
private fun MessageGraphics.details(
    host: AppPluginHost,
    target: MessageTarget,
    row: Item.Bubble,
) {
    val sender = cast.sender(row.from)
    val times = receipts?.owner?.info(target.seq) ?: row.at?.let(::ReceiptTimes)
    if (times == null) {
        Text(sender)
    } else {
        val info = MessageInfo(sender, times, row.from == cast.player)
        val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
        messageInfo(target, info, host.lex, style) {}
    }
}

@Composable
private fun ConversationSelection.options(
    host: AppPluginHost,
    graphics: MessageGraphics,
    info: (MessageTarget) -> Unit,
) {
    val interaction by host.session.interaction.collectAsStateWithLifecycle(initialValue = null)
    val thread = graphics.cast.thread.id
    val actions =
        MessageActions(
            save = { target ->
                host.intent(Intent.Play(Input.SavePin(target.thread, target.seq.toInt())))
                true
            },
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
    selectionActions(this, actions.acceptsMessage(), style, menu::label) { key, action ->
        if (!menu.choose(key, action)) return@selectionActions
    }
}

private fun InteractionView.acceptsMessages(): Boolean = tool == "search" || actTargets.any { it is Target.Message }
