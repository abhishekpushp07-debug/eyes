package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.pack.TitlePack
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.sessionAlerts
import studio.ui.phone.notify.sessionLock

/** Test-only host with opaque notice identifiers. Routing is still dispatched by the live surface. */
public class OpeningNotices(
    session: TitleSession,
    title: TitlePack,
    clock: WallClock,
    scope: CoroutineScope,
) {
    private val notices = SessionNotices(session, title, clock, scope)
    private val sample = lockStyle(false)
    private val card = NoticeStyle<NoticeTarget>(sample.card.palette, {}, ::key)
    private val style = LockStyle(card, sample.clock, sample.date, sample.insertionMs, sample.wallpaper)
    private val frame get() = notices.state.value

    @Composable
    public fun content(open: (Ctx) -> Unit) {
        Box {
            sessionAlerts(notices, card, BannerMotion(0, true), "New", open)
            sessionLock(notices, style, "Earlier", open) {}
        }
    }

    private fun row(): Arrival<NoticeTarget>? {
        val now = frame
        return now.opening?.rows?.firstOrNull()?.newest
            ?: now.lock?.rows?.firstOrNull()?.newest
            ?: now.center.banner
            ?: now.leading.pill
    }

    private fun key(item: Arrival<NoticeTarget>): String = "notice-${item.seq}"

    private fun Arrival<NoticeTarget>.project(): Arrival<Ctx> =
        Arrival(seq, (context as NoticeTarget.Open).context, sender, preview, glyph)

    internal fun lockRows(): List<NoticeGroup<Ctx>> {
        val now = frame
        val stack = now.opening?.rows ?: now.lock?.rows.orEmpty()
        return stack.map { NoticeGroup(it.newest.project(), it.count) }
    }

    internal fun banner(): Arrival<Ctx>? = frame.center.banner?.project()

    public fun label(context: Ctx): String? = row()?.takeIf { it.context == NoticeTarget.Open(context) }?.let(::key)
    public fun badges(): Map<ThreadId, Int> = frame.center.badges.threads
    public fun appBadges(): Map<AppId, Int> = frame.center.badges.apps
    public fun visible(): Ctx? = (row()?.context as? NoticeTarget.Open)?.context
    public fun locked(): Boolean = frame.opening != null || frame.lock != null
    public fun description(): String? = row()?.preview
    public fun sender(): String? = row()?.sender
}
