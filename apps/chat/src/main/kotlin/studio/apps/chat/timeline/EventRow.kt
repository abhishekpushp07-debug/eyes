package studio.apps.chat.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.apps.chat.ChatServices
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.chatPlayback
import studio.apps.chat.composer.LocalInventory
import studio.apps.chat.live.boundAction
import studio.apps.chat.media.LocalMedia
import studio.apps.chat.media.RIDE_SHARE
import studio.apps.chat.media.RIDE_UPDATE
import studio.apps.chat.media.attachmentBody
import studio.apps.chat.media.liveRide
import studio.apps.chat.media.messageDocument
import studio.apps.chat.proof.LocalPinDoor
import studio.apps.chat.watch.watcherPill
import studio.engine.query.mediaPreview
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.ActionGlyph
import studio.script.model.ir.Body
import studio.script.model.membershipText
import studio.ui.kit.Studio
import studio.ui.kit.components.Pill
import studio.ui.kit.icons.Icons
import studio.ui.phone.cards.EarnedCardRow
import studio.ui.phone.notify.callLabel
import studio.ui.phone.notify.reminderLabel
import studio.ui.phone.plugin.AppPluginHost

private const val DELETED_DRAFT = "draft.deleted"
private val deletionEvents = setOf("msg.deleted", DELETED_DRAFT)

@Composable
internal fun eventRow(
    source: Item,
    host: AppPluginHost,
    events: PillRegistry,
    thread: ThreadId,
    next: Item? = null,
) {
    val item = source.replacedByCall(next, thread)
    if (item.precedesEarnedCard(next)) return
    when (item) {
        is Item.Narration -> pastNarration(item, host)
        is Item.PlayerAction -> boundAction(item.label, item.glyph, null, host.lex)
        is Item.CardEarned -> earnedCard(item, host, thread)
        is Item.PinDrop -> grantedPin(item, host)
        is Item.SceneHeader -> sceneHeader(item, host)
        is Item.Deleted -> deletedEvent(host.lex.text(LexKeys.CHAT_DELETED))
        is Item.Pill -> eventPill(item, host, thread, events)
        is Item.Bubble -> return
    }
}

@Composable
private fun sceneHeader(
    item: Item.SceneHeader,
    host: AppPluginHost,
) {
    host.title.places[item.place.value]?.let { Pill(it) }
}

@Composable
private fun deletedEvent(text: String) {
    val ink = Studio.colors
    val label = Studio.type.bodySmall.copy(color = ink.onSurfaceMedium)
    val radius = LocalChatSkin.current.radiusDp.dp
    val inset = Studio.dimens.space8 + Studio.dimens.space2
    Box(Modifier.background(ink.surface1, RoundedCornerShape(radius)).padding(inset)) {
        messageDecoration(text, label, true)
    }
}

@Composable
private fun pastNarration(
    item: Item.Narration,
    host: AppPluginHost,
) {
    if (item.forwardedCount != null) {
        boundAction("", ActionGlyph.FORWARDED, item.forwardedCount, host.lex)
        return
    }
    val ink = Studio.colors
    val type = Studio.type
    val label = type.bodySmall.copy(color = ink.onSurfaceMedium)
    val palette = NarrationInk(type.narration.copy(color = ink.onSurfaceHigh), label, ink.surface1, ink.outline)
    val row = NarrationProgress(item.beats, hasNextBeat = false, history = true)
    storyNarration(row, palette, host.lex.text(LexKeys.LIVE_FINISH)) { host.intent(Intent.Hurry) }
}

@Composable
private fun eventPill(
    item: Item.Pill,
    host: AppPluginHost,
    thread: ThreadId,
    events: PillRegistry,
) {
    val event = item.event
    if (handlesRide(item)) return
    if (event.kind.startsWith("call.")) {
        val label = remember(item, thread, host.lex) { item.callLabel(thread, host.lex) }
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
    val line = remember(item, host, events, thread) { item.message(host, events, thread) }
    renderEventLine(item, host, line)
}

@Composable
private fun renderEventLine(
    item: Item.Pill,
    host: AppPluginHost,
    line: PillContent,
) {
    if (item.event.kind in deletionEvents) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { deletedEvent(line.text) }
    } else {
        if (TimelineBuild.COUNTERS && line.generic && line.text.isNotBlank()) {
            recordFallback(host, item.seq, "event", item.event.kind)
        }
        watcherPill(item, line)
    }
}

@Composable
private fun handlesRide(item: Item.Pill): Boolean {
    val event = item.event
    return when (event.kind) {
        RIDE_SHARE -> {
            liveRide(item)
            true
        }

        RIDE_UPDATE -> {
            LocalMedia.current?.rides?.updated(item) == true &&
                event.fields["label"].isNullOrBlank() && event.fields["text"].isNullOrBlank()
        }

        else -> {
            false
        }
    }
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

private fun Item.Pill.message(
    host: AppPluginHost,
    events: PillRegistry,
    thread: ThreadId,
): PillContent {
    if (event.kind == "msg.media") return PillContent(host.mediaEventLabel(thread, this))
    if (event.kind == DELETED_DRAFT) return PillContent(draftLabel(host.lex))
    val raw = event.fields["label"] ?: event.fields["text"].orEmpty()
    val membership = host.title.cast.membershipText(event, host.lex)
    if (membership != null) return PillContent(membership)
    val kind = if (event.kind == "msg.private") PillKind.PRIVATE_MESSAGE.wire else event.kind
    return events.format(PillEvent(kind, raw, event.fields))
}

private fun Item.Pill.draftLabel(words: Lexicon): String {
    val label = words.text(LexKeys.LIVE_DRAFT_DELETED, "body" to event.fields["text"].orEmpty())
    val clock = StoryClock.parse(event.fields["at"].orEmpty()).getOrNull() ?: at?.clock ?: return label
    return words.text(LexKeys.LIVE_DRAFT_DELETED_AT, "draft" to label, "time" to clock.format())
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
            LocalPinDoor.current.Around(item.pin, host.nav::showSurface) { display.Pin(item.pin.value, inventory) }
            return
        }
    }
    Pill(host.lex.text(LexKeys.EVIDENCE_TITLE), Icons.Pin)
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
