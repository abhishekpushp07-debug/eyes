package studio.ui.phone.notify

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import studio.kernel.Lexicon
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.Words
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.script.model.words.P53Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Avatar
import studio.ui.kit.components.GroupAvatar
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.MotionTokens
import studio.ui.kit.tokens.TypeTokens
import studio.ui.phone.lock.LockHeading
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.shell.PhoneTitle

private const val ICON_DP = 36
private const val CLOCK_SCALE = 2.5f
private const val OPEN_TIME_MS = 300

private val NoticeTarget.action: NoticeAction
    get() =
        when (this) {
            is NoticeTarget.Open -> if (context is OpContext.InApp) NoticeAction.OPEN_APP else NoticeAction.OPEN_CHAT
            is NoticeTarget.External -> NoticeAction.OPEN_APP
            is NoticeTarget.Reminder, is NoticeTarget.DismissBurst -> NoticeAction.DISMISS
        }

/** Resolve title overrides once. Changes to the palette or text scale replace both surfaces together. */
@Stable
internal class NoticeTheme(
    title: TitlePack,
    private val colors: ColorTokens,
    type: TypeTokens,
    movement: MotionTokens,
    wallpaper: @Composable () -> Unit,
) {
    private val words = title.lexicon
    private val labels =
        NotifyA11y(
            NoticeLabels(
                words["notice.opens"] ?: "opens chat",
                words["notice.dismiss"] ?: "dismiss",
                Lexicon.layered(Words.of(title.manifest.locale), Lexicon(words)).text(P53Words.OPENS_APP),
            ) { sender -> (words["notice.from"] ?: "New message from {sender}").replace("{sender}", sender) },
        )
    private val icons = NoticeIcons(title)
    private val palette =
        NoticePalette(
            colors.surface2,
            type.label.copy(color = colors.onSurfaceHigh, fontWeight = FontWeight.SemiBold),
            type.bodySmall.copy(color = colors.onSurfaceMedium),
            type.label.copy(color = colors.accent),
        )
    private val clock =
        type.title.copy(
            color = Color.White,
            fontSize = type.title.fontSize * CLOCK_SCALE,
            lineHeight = type.title.lineHeight * CLOCK_SCALE,
            fontWeight = FontWeight.Light,
        )
    private val date = type.body.copy(color = Color.White)
    private val card =
        NoticeStyle<NoticeTarget>(palette, { icons.draw(it, palette) }) {
            labels.lock(it, it.context.action)
        }

    val earlier = words["notice.earlier"] ?: "Earlier"
    private val turn = words["notice.yourTurn"] ?: "Your turn"
    val pill =
        AlertLabel(
            words["notice.new"] ?: "1 new",
            { if (it.yourTurn) "$turn, ${it.sender}" else labels.pill(it) },
            turn,
        )
    val alert = NoticeStyle(palette, card.icon, labels::banner)
    val motion = BannerMotion(movement.bannerIn.durationMs ?: OPEN_TIME_MS, movement.reduced, movement.bannerIn.spec)
    private val heading = LockHeading(clock, date, words["lock.unlock"]?.takeIf { it.isNotBlank() } ?: "Unlock")
    val lock = LockStyle(card, heading, motion.durationMs, wallpaper)
    val ending =
        LockStyle(
            NoticeStyle<Unit>(palette, { Icon(Icons.Lock, null, Modifier.size(ICON_DP.dp)) }, labels::banner),
            heading,
            motion.durationMs,
            wallpaper,
        )

    fun shade(date: String): ShadePresentation =
        ShadePresentation(date, words["notice.empty"] ?: "No notifications", colors.surface0, palette.title, card)
}

/** Attach an avatar only if its public name is already on this row. Hidden contacts never reveal a photo. */
@Stable
private class NoticeIcons(
    title: TitlePack,
) {
    private val assets = title.assets
    private val threads = title.cast.threads.associateBy { it.id }
    private val contacts =
        title.cast.contacts
            .filterNot { it.kind == ContactKind.UNKNOWN_NUMBER }
            .associateBy { it.name }

    @Composable
    fun draw(
        row: Arrival<NoticeTarget>,
        palette: NoticePalette,
    ) {
        val target = row.context
        val context = (target as? NoticeTarget.Open)?.context
        val thread = (context as? OpContext.InThread)?.id?.let(threads::get)
        val contact = contacts[row.sender]
        val size = ICON_DP.dp
        when {
            target is NoticeTarget.Reminder -> {
                Icon(Icons.Clock, null, Modifier.size(size), Studio.colors.accent)
            }

            target is NoticeTarget.External -> {
                externalNoticeIcon(
                    target.app,
                    target.app.icon?.let { assets[it.value] },
                    palette,
                )
            }

            row.glyph == "call.missed" -> {
                Icon(Icons.Phone, null, Modifier.size(size), Studio.colors.danger)
            }

            row.glyph?.startsWith("call.") == true -> {
                Icon(Icons.Phone, null, Modifier.size(size))
            }

            thread?.kind == ThreadKind.GROUP -> {
                GroupAvatar(size)
            }

            contact != null && thread?.members?.contains(contact.id) == true -> {
                Avatar(contact, size)
            }

            else -> {
                Icon(Icons.Bell, null, Modifier.size(size), Studio.colors.onSurfaceMedium)
            }
        }
    }
}

@Composable
internal fun rememberNoticeTheme(
    source: PhoneTitle,
    wallpaper: @Composable () -> Unit,
): NoticeTheme {
    val title = source.pack
    val colors = Studio.colors
    val type = Studio.type
    val motion = Studio.motion
    return remember(title, colors, type, motion, wallpaper) { NoticeTheme(title, colors, type, motion, wallpaper) }
}
