package studio.ui.phone.examine

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.ThreadRow
import studio.kernel.StoryInstant
import studio.script.model.ir.AssetRef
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
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.shell.PageBackHandler
import studio.ui.phone.shell.PhoneTitle
import studio.ui.phone.shell.WallpaperLayer
import studio.ui.phone.shell.phoneWallpaperPalette
import studio.ui.phone.shell.wallpaper

/** Somebody else's phone as he left it: his picture, his hour, and what nobody has read. */
@Immutable
public class StrangerPhone(
    internal val title: TitlePack,
    internal val device: Device,
    internal val minute: StoryInstant?,
    /** Whether he lets his lock tell what a message says. */
    internal val previews: Boolean,
    rows: List<ThreadRow>,
) {
    internal val unread = rows.filter { it.id in device.threads && it.unread > NONE }.sortedByDescending { it.at }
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

/** Nothing here asks for a tap. Whatever the hand does with a closed phone brings the pad; Back puts it down again. */
@Composable
public fun strangerLock(
    phone: StrangerPhone,
    images: ImageSlot?,
    pad: @Composable (Modifier) -> Unit,
) {
    var raised by rememberSaveable(phone.device.id.value) { mutableStateOf(false) }
    val closed = Studio.lexicon.text(P58Words.LOCK_CLOSED)
    val screen = remember(phone, closed) { LockScreen(phone.minute, phone.notices(closed)) }
    val book = remember(phone.title) { PhoneTitle(phone.title) }
    val theme = rememberNoticeTheme(book, remember(phone, images) { { picture(phone, images) } })
    val style = remember(theme) { theme.lock.spoken() }
    Crossfade(raised, Modifier.fillMaxSize(), Studio.motion.pillIn.spec) { up ->
        if (up) {
            PageBackHandler { raised = false }
            Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { pad(Modifier.fillMaxSize()) }
        } else {
            // A full stack may reach the date, never touch it.
            lockSurface(screen, style, widgets = { Spacer(Modifier.height(Studio.dimens.space12)) }) { raised = true }
        }
    }
}

/** A notice on a closed phone promises no chat, so its spoken text ends with the message. */
private fun LockStyle<NoticeTarget>.spoken(): LockStyle<NoticeTarget> =
    LockStyle(NoticeStyle(card.palette, card.icon) { "${it.sender}. ${it.preview}" }, heading, insertionMs, wallpaper)

@Composable
private fun picture(
    phone: StrangerPhone,
    images: ImageSlot?,
) {
    val asset = remember(phone) { phone.wallpaper() }
    if (asset == null || images == null) return wallpaper({ null }, phoneWallpaperPalette(), WallpaperLayer.Locked)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        images.Image(asset, IntSize(constraints.maxWidth, constraints.maxHeight), Modifier.fillMaxSize(), null)
    }
}

private fun StrangerPhone.wallpaper(): PhoneImage? {
    val id = device.profile?.run { lockWallpaper ?: wallpaper } ?: return null
    return title.assets[id.value]
        ?.takeIf {
            it.isNotBlank()
        }?.let { PhoneImage(AssetRef(id.value, "image", false, hash = it)) }
}

private const val NONE = 0
