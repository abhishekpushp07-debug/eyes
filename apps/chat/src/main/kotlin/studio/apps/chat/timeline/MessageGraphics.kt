package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.chatPlayback
import studio.apps.chat.composer.sendLanding
import studio.apps.chat.live.GroupMember
import studio.apps.chat.live.SenderOrder
import studio.apps.chat.live.groupAppearance
import studio.apps.chat.live.groupBubble
import studio.apps.chat.live.messageTime
import studio.apps.chat.live.rememberDirectorReceipts
import studio.apps.chat.live.senderColor
import studio.apps.chat.media.registeredRow
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.ui.kit.Studio
import studio.ui.kit.components.Avatar
import studio.ui.kit.components.GroupAvatar
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.maskedNumber
import java.util.concurrent.ForkJoinPool
import kotlin.math.roundToInt

private const val STYLED_BODIES = 128
private const val FIRST_WINDOW = 24
private const val FIRST = 0
private const val PLAIN = 0L
private const val BETWEEN = " · "

/** Hold the same bounded glyph and shape caches for every row in this conversation. */
@Stable
internal class MessageGraphics(
    private val layouts: RowLayouts<TextLayoutResult>,
    private val paths: BubblePaths<Path>,
    private val emoji: EmojiTypography,
    val receipts: BubbleReceipts?,
    val cast: MessageCast,
) {
    private var warmed = FIRST
    private var tail: Item? = null

    fun warm(messages: RevealedRows) {
        val items = messages.items
        val start = if (items.getOrNull(warmed.dec()) === tail) warmed else FIRST
        cast.order?.include(items, start, messages.earlier)
        for (index in maxOf(start, items.size - FIRST_WINDOW) until items.size) {
            val row = items[index] as? Item.Bubble ?: continue
            if (row.body !is Body.Text) continue
            val previous = items.getOrNull(index.dec())
            val first = (previous as? Item.Bubble)?.from != row.from
            val input = cast.input(row, first, previous.typedAt(), messages.edit(row))
            layouts.prepare(input, row.from == cast.player && receipts != null)
        }
        warmed = items.size
        tail = items.lastOrNull()
    }

    @Composable
    fun groupRow(
        item: Item.Bubble,
        first: Boolean,
        last: Boolean,
        content: @Composable () -> Unit,
    ) {
        if (cast.thread.kind != ThreadKind.GROUP) {
            content()
            return
        }
        val colors = Studio.colors
        val contact = cast.contact(item.from)
        val appearance =
            remember(cast, item.from, first, last, colors) {
                val color = cast.nameColor(item.from, colors)
                val member = GroupMember(item.from, cast.sender(item.from), color, contact?.avatar)
                groupAppearance(member, cast.player, first, last)
            }
        groupBubble(appearance, avatar = {
            val side = Studio.dimens.space24
            if (contact?.kind == ContactKind.PERSON) Avatar(contact, side) else GroupAvatar(side)
        }) { name, color ->
            if (name == null || item.body is Body.Text) {
                content()
            } else {
                Column {
                    Text(name, style = Studio.type.label, color = color)
                    content()
                }
            }
        }
    }

    @Composable
    fun drawMessage(
        item: Item.Bubble,
        input: BubbleInput,
        last: Boolean,
        modifier: Modifier,
        selection: ConversationSelection,
    ) {
        val skin = LocalChatSkin.current
        val outgoing = item.from == cast.player
        val liveOutgoing = outgoing && input.key > PLAIN
        val ticks = receipts.takeIf { outgoing && input.key != PLAIN && skin.ticks }
        if (TimelineBuild.COUNTERS) observePreparation(input.key) { layouts.cached(input, ticks != null) != null }
        val ready = layouts.prepare(input, ticks != null)
        val ink = Studio.colors
        val density = LocalDensity.current.density
        val style =
            remember(this, input, item.from, last, ink, density, skin) {
                val shape = BubbleSpec.corners(outgoing, last, density)
                val corners = if (skin.ticks) shape else shape.copy(standard = (skin.radiusDp * density).roundToInt())
                val description = cast.description(input)
                val palette = ink.messageInk(outgoing)
                val name = input.name?.let { cast.nameColor(item.from, ink).value.toLong() }
                val bubble = if (name == null) palette else palette.copy(name = name)
                emoji.bubble(input, BubbleStyle(corners, bubble, description))
            }
        val placed =
            if (liveOutgoing) {
                modifier.sendLanding(input.key) { conversationBubble(ready, style, paths, it) }
            } else {
                modifier
            }
        registeredRow("text", ready.layout.size) {
            if (ticks == null) {
                conversationBubble(ready, style, paths, placed) { selection.tint(input.key) }
            } else {
                receiptBubble(ready, style, paths, ticks, placed)
            }
        }
    }
}

internal class MessageCast(
    host: AppPluginHost,
    val thread: ThreadDef,
    val player: ContactId,
    private val accent: Color,
) {
    private val people =
        host.title.cast.contacts
            .associateBy { it.id }
    private val words = host.lex
    private val group = thread.kind == ThreadKind.GROUP
    val order = if (group) SenderOrder(host.title.cast, thread) else null
    private val styled = BoundedCache<String, StyledBody>(STYLED_BODIES)
    private val members = thread.mentionNames(people)
    private val spans = Spans(members, player, group, words.text(LexKeys.CHAT_LINK_DISABLED))

    fun style(text: String): StyledBody = styled.getOrPut(text) { styleBody(text, spans.collect(text), accent) }

    /** A line of its own, so that a message may end in any sign. */
    fun description(input: BubbleInput): String =
        listOfNotNull(style(input.body).description, input.spoken).joinToString("\n")

    fun contact(id: ContactId) = people[id]

    fun nameColor(
        id: ContactId,
        colors: ColorTokens,
    ): Color = colors.senderColor(id, people[id]?.colourSeed, order?.get(id))

    fun sender(id: ContactId): String {
        val contact = people[id]
        if (contact == null || contact.kind == ContactKind.UNKNOWN_NUMBER) return maskedNumber(contact?.name.orEmpty())
        return contact.name
    }

    fun input(
        item: Item.Bubble,
        first: Boolean,
        typed: StoryInstant? = null,
        edit: Reworded? = null,
    ): BubbleInput {
        val name = if (group && first && item.from != player) sender(item.from) else null
        val sent = typed ?: item.messageTime
        val print = listOfNotNull(sent?.clock?.format(), edit?.let { words.edited(it, sent) })
        val spoken = listOfNotNull(item.spokenMark(words), edit?.let { words.spokenEdit(it, sent) })
        return BubbleInput(
            item.seq.toLong(),
            (item.body as Body.Text).text,
            name,
            print.joinToString(BETWEEN),
            mark = if (typed == null) item.mark else TimeMark.TYPED,
            spoken = spoken.joinToString("\n").ifEmpty { null },
        )
    }
}

@Composable
internal fun rememberMessageGraphics(
    host: AppPluginHost,
    thread: ThreadDef,
    width: Int,
    player: ContactId,
    selection: ConversationSelection,
): MessageGraphics {
    val ink = Studio.colors
    val type = Studio.type
    val cast = remember(host, thread, ink) { MessageCast(host, thread, player, ink.link) }
    val emoji = rememberEmojiTypography(ForkJoinPool.commonPool()::execute)
    val layouts =
        key(cast, type) {
            rememberRowLayouts(
                width,
                PLAIN,
                conversationBudget,
                style = { key ->
                    when (key.role) {
                        TextRole.BODY -> emoji.measurement(key, type.body)
                        TextRole.NAME -> type.label
                        TextRole.META -> type.meta
                    }
                },
                annotated = { key ->
                    if (key.role == TextRole.BODY) cast.style(key.text).text else AnnotatedString(key.text)
                },
            )
        }
    val paths = rememberBubblePaths()
    val owner = host.chatPlayback()?.let { rememberDirectorReceipts(it, thread.id) }
    val receipts =
        remember(owner, ink, selection) {
            owner?.let { BubbleReceipts(it, TickStyle(ink.onSurfaceLow, ink.readTick(ink.bubbleOut)), selection::tint) }
        }
    return remember(cast, layouts, paths, emoji, receipts) { MessageGraphics(layouts, paths, emoji, receipts, cast) }
}

internal fun ColorTokens.messageInk(outgoing: Boolean): BubbleInk =
    BubbleInk(
        (if (outgoing) bubbleOut else bubbleIn).value.toLong(),
        accent.value.toLong(),
        (if (outgoing) onBubbleOut else onBubbleIn).value.toLong(),
        onSurfaceLow.value.toLong(),
        accent.value.toLong(),
    )
