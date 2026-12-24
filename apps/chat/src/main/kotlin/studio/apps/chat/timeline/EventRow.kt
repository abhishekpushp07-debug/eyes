package studio.apps.chat.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.apps.chat.ChatServices
import studio.apps.chat.ChatStrings
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.chatPlayback
import studio.apps.chat.composer.LocalInventory
import studio.apps.chat.media.RIDE_SHARE
import studio.apps.chat.media.attachmentBody
import studio.apps.chat.media.liveRide
import studio.apps.chat.media.messageDocument
import studio.apps.chat.thread.MembershipKind
import studio.apps.chat.thread.MembershipLine
import studio.engine.query.mediaPreview
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.SysEvent
import studio.ui.kit.Studio
import studio.ui.kit.components.Pill
import studio.ui.kit.icons.Icons
import studio.ui.phone.cards.EarnedCardRow
import studio.ui.phone.notify.callLabel
import studio.ui.phone.notify.reminderLabel
import studio.ui.phone.plugin.AppPluginHost

@Composable
internal fun eventRow(
    source: Item,
    host: AppPluginHost,
    events: PillRegistry,
    thread: ThreadId,
    next: Item? = null,
) {
    val item = source.replacedByCall(next, thread)
    val ink = Studio.colors
    val type = Studio.type
    val label = type.bodySmall.copy(color = ink.onSurfaceMedium)
    when (item) {
        is Item.Narration -> {
            val palette = NarrationInk(type.narration.copy(color = ink.onSurfaceHigh), label, ink.surface1, ink.outline)
            val row = NarrationProgress(item.beats, hasNextBeat = false, history = true)
            storyNarration(row, palette, host.lex.text(LexKeys.LIVE_FINISH)) { host.intent(Intent.Hurry) }
        }

        is Item.PlayerAction -> {
            storyAction(item.label, label)
        }

        is Item.CardEarned -> {
            earnedCard(item, host, thread)
        }

        is Item.PinDrop -> {
            grantedPin(item, host)
        }

        is Item.SceneHeader -> {
            host.title.places[item.place.value]?.let { Pill(it) }
        }

        is Item.Deleted -> {
            val radius = LocalChatSkin.current.radiusDp.dp
            val inset = Studio.dimens.space8 + Studio.dimens.space2
            Box(Modifier.background(ink.surface1, RoundedCornerShape(radius)).padding(inset)) {
                messageDecoration(host.lex.text(LexKeys.CHAT_DELETED), label, true)
            }
        }

        is Item.Pill -> {
            eventPill(item, host, thread, events, next)
        }

        is Item.Bubble -> {
            return
        }
    }
}

@Composable
private fun eventPill(
    item: Item.Pill,
    host: AppPluginHost,
    thread: ThreadId,
    events: PillRegistry,
    next: Item?,
) {
    if (item.precedesEarnedCard(next)) return
    val event = item.event
    if (event.kind == RIDE_SHARE) {
        liveRide(item)
        return
    }
    if (event.kind.startsWith("call.")) {
        val label = remember(item, thread) { item.callLabel(thread) }
        if (label != null) {
            conversationCall(item, label)
            return
        }
    }
    if (event.kind == LexKeys.LIVE_DELAYED || event.kind == "reminder") {
        val label =
            remember(item, host.lex, thread) {
                if (event.kind == "reminder") item.reminderLabel(thread) else item.delayLabel(host.lex)
            }
        if (label != null) {
            Pill(label, Icons.Clock)
            return
        }
    }
    val document = remember(item) { event.attachmentBody() as? Body.Doc }
    if (document != null) {
        messageDocument(document.name, host.lex)
        return
    }
    val line =
        remember(item, host, thread) {
            if (event.kind == "msg.media") {
                host.mediaEventLabel(thread, item)
            } else {
                event.message(host, events)
            }
        }
    eventLabel(line)
}

private fun AppPluginHost.mediaEventLabel(
    thread: ThreadId,
    item: Item.Pill,
): String {
    val playback = chatPlayback()
    val frame = playback?.session?.state?.value
    val preview = frame?.view?.mediaPreview(thread, item, lex)
    return preview?.text ?: item.event.fields["desc"]
        .orEmpty()
        .ifBlank { lex.text(LexKeys.MEDIA_ATTACHMENT) }
}

@Composable
private fun eventLabel(text: String) {
    if (text.isNotBlank()) Pill(text)
}

private fun SysEvent.message(
    host: AppPluginHost,
    events: PillRegistry,
): String {
    val raw = fields["label"] ?: fields["text"].orEmpty()
    val actor = fields["actor"] ?: fields["who"]
    val target = fields["target"] ?: fields["member"].orEmpty()
    val membership = membershipKind(kind)
    if (actor != null && membership != null) {
        val words = ChatStrings(host.lex).membership
        return words.text(MembershipLine(membership, actor, target))
    }
    return events.format(PillEvent(kind, raw, fields)).text
}

private fun membershipKind(kind: String): MembershipKind? =
    when (kind) {
        "group.created" -> MembershipKind.CREATED
        "group.added" -> MembershipKind.ADDED
        "group.removed" -> MembershipKind.REMOVED
        "group.left" -> MembershipKind.LEFT
        "group.joined" -> MembershipKind.JOINED
        else -> null
    }

@Composable
private fun grantedPin(
    item: Item.PinDrop,
    host: AppPluginHost,
) {
    val display = (host.services as? ChatServices)?.proof
    if (display != null && host.chatPlayback() != null) {
        val inventory = LocalInventory.current?.value
        if (inventory != null && item.pin in inventory.held) {
            display.Pin(item.pin.value, inventory)
            return
        }
    }
    Pill(host.lex.text(LexKeys.EVIDENCE_TITLE), studio.ui.kit.icons.Icons.Pin)
}

@Composable
private fun earnedCard(
    item: Item.CardEarned,
    host: AppPluginHost,
    thread: ThreadId,
) {
    val series =
        remember(host.title, item.series) {
            host.title.manifest.cardSeries
                .firstOrNull { it.id == item.series }
        }
    if (series == null) Pill(item.text) else EarnedCardRow(thread, item.series, item.n, item.text, series.label)
}

/** The revealed marker and its typed award occupy adjacent addresses. Only the latter prints the quotation. */
internal fun Item.precedesEarnedCard(next: Item?): Boolean {
    if (this !is Item.Pill || next !is Item.CardEarned) return false
    if (next.seq != seq.inc() || next.at != at || event.kind != "card") return false
    val fields = event.fields
    return fields["series"] == next.series.value && fields["n"]?.toIntOrNull() == next.n
}
