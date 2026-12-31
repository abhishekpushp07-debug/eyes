package studio.ui.phone.examine

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.ThreadRow
import studio.kernel.StoryInstant
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.shell.PhoneTitle
import studio.ui.phone.shell.WallpaperLayer
import studio.ui.phone.shell.phoneWallpaperPalette
import studio.ui.phone.shell.wallpaper

/** Somebody else's phone as he left it: his picture, his hour, and what nobody has read. */
@Immutable
internal class StrangerPhone(
    internal val title: TitlePack,
    internal val device: Device,
    internal val minute: StoryInstant?,
    /** Whether he lets his lock tell what a message says. */
    internal val previews: Boolean,
    rows: List<ThreadRow>,
) {
    /** The rows come as in the list of his chats: what came last is first, whatever hour the story gave it. */
    internal val unread = rows.filter { it.id in device.threads && it.unread > NONE }
}

/** One notice for each conversation, the newest first. What was read on this phone before is not here. */
internal fun StrangerPhone.notices(closed: String): PersistentList<NoticeGroup<NoticeTarget>> =
    unread
        .map { row ->
            val target = NoticeTarget.Open(OpContext.InThread(row.id))
            val said = if (previews) row.preview else closed
            NoticeGroup(
                Arrival<NoticeTarget>(device.threads.indexOf(row.id).toLong(), target, row.title, said),
                row.unread,
            )
        }.toPersistentList()

/** Nothing here asks for a tap. Whatever the hand does with a closed phone is [touch]. */
@Composable
internal fun strangerLock(
    phone: StrangerPhone,
    touch: () -> Unit,
) {
    val closed = Studio.lexicon.text(P58Words.LOCK_CLOSED)
    val screen = remember(phone, closed) { LockScreen(phone.minute, phone.notices(closed)) }
    val book = remember(phone.title) { PhoneTitle(phone.title) }
    // The wall is the one that the shell has brought with this phone, or there would be two pictures of one wall.
    val theme = rememberNoticeTheme(book, wall)
    val style = remember(theme) { theme.lock.spoken() }
    // A full stack may reach the date, never touch it.
    lockSurface(screen, style, widgets = { Spacer(Modifier.height(Studio.dimens.space12)) }) { touch() }
}

/** A notice on a closed phone promises no chat, so its spoken text ends with the message. */
private fun LockStyle<NoticeTarget>.spoken(): LockStyle<NoticeTarget> =
    LockStyle(NoticeStyle(card.palette, card.icon) { "${it.sender}. ${it.preview}" }, heading, insertionMs, wallpaper)

private val wall: @Composable () -> Unit = { wallpaper({ null }, phoneWallpaperPalette(), WallpaperLayer.Locked) }
private const val NONE = 0
