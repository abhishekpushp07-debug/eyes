package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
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

private const val CACHE_ROWS = 36
private const val CACHE_TEXTS = 128
private const val FIRST_WINDOW = 24
private const val FIRST = 0
private const val PLAIN = 0L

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

    fun warm(items: List<Item>) {
        val start = if (items.getOrNull(warmed.dec()) === tail) warmed else FIRST
        for (index in maxOf(start, items.size - FIRST_WINDOW) until items.size) {
            val row = items[index] as? Item.Bubble ?: continue
            if (row.body !is Body.Text) continue
            val previous = items.getOrNull(index.dec())
            val input = cast.input(row, (previous as? Item.Bubble)?.from != row.from, previous.typedAt())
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
                groupAppearance(member, cast.player, first, last, emptyList())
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
        val ticks = receipts.takeIf { outgoing && skin.ticks }
        val ready = layouts.prepare(input, ticks != null)
        val ink = Studio.colors
        val density = LocalDensity.current.density
        val style =
            remember(this, input, item.from, last, ink, density, skin) {
                val shape = BubbleSpec.corners(outgoing, last, density)
                val corners = if (skin.ticks) shape else shape.copy(standard = (skin.radiusDp * density).roundToInt())
                val description = cast.style(input.body).description
                val palette = ink.messageInk(outgoing)
                val name = input.name?.let { cast.nameColor(item.from, ink).value.toLong() }
                val bubble = if (name == null) palette else palette.copy(name = name)
                emoji.bubble(input, BubbleStyle(corners, bubble, description))
            }
        val placed = if (outgoing) modifier.sendLanding(input.key) else modifier
        registeredRow("text", ready.layout.size) {
            if (ticks == null) {
                conversationBubble(ready, style, paths, placed) { selection.tint(input.key) }
            } else {
                item.messageTime?.let { time -> SideEffect { ticks.owner.sent(input.key, time) } }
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
    private val group = thread.kind == ThreadKind.GROUP
    private val styled = BoundedCache<String, StyledBody>(CACHE_TEXTS)
    private val members =
        buildMap {
            for (id in thread.members) {
                val contact = people[id]?.takeUnless { it.kind == ContactKind.UNKNOWN_NUMBER } ?: continue
                put(contact.name, id)
                for (alias in contact.aliases) put(alias, id)
            }
        }
    private val spans = Spans(members, player, group, host.lex.text(LexKeys.CHAT_LINK_DISABLED))

    fun style(text: String): StyledBody = styled.getOrPut(text) { styleBody(text, spans.collect(text), accent) }

    fun contact(id: ContactId) = people[id]

    fun nameColor(
        id: ContactId,
        colors: ColorTokens,
    ): Color = colors.senderColor(id, people[id]?.colourSeed)

    fun sender(id: ContactId): String {
        val contact = people[id]
        if (contact == null || contact.kind == ContactKind.UNKNOWN_NUMBER) return maskedNumber(contact?.name.orEmpty())
        return contact.name
    }

    fun input(
        item: Item.Bubble,
        first: Boolean,
        typed: StoryInstant? = null,
    ): BubbleInput {
        val name = if (group && first && item.from != player) sender(item.from) else null
        return BubbleInput(
            item.seq.toLong(),
            (item.body as Body.Text).text,
            name,
            typed?.let { "◷ ${it.clock.format()}" } ?: item.messageTime
                ?.clock
                ?.format()
                .orEmpty(),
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
                RowCacheBudget(CACHE_ROWS, CACHE_TEXTS),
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
            owner?.let { BubbleReceipts(it, TickStyle(ink.onSurfaceLow, ink.accent), selection::tint) }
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
