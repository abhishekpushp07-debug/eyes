package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineScope
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.pack.TitlePack
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.notify.AlertLabel
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.notify.sessionAlerts
import studio.ui.phone.notify.sessionLock
import studio.ui.phone.shell.PhoneTitle

/** Test-only host with opaque notice identifiers. Routing is still dispatched by the live surface. */
internal class OpeningNotices(
    session: TitleSession,
    private val title: TitlePack,
    clock: WallClock,
    scope: CoroutineScope,
) {
    private val notices = SessionNotices(session, title, clock, scope)
    private val frame get() = notices.state.value

    @Composable
    fun content(open: (Ctx) -> Unit) {
        val theme = rememberNoticeTheme(PhoneTitle(title)) {}
        val card = NoticeStyle(theme.alert.palette, theme.alert.icon, ::key)
        val style = LockStyle(card, theme.lock.heading, theme.lock.insertionMs, theme.lock.wallpaper)
        val pill = AlertLabel(theme.pill.text, ::key, theme.pill.turn)
        Box {
            sessionAlerts(notices, card, theme.motion, pill, open)
            sessionLock(notices, style, theme.earlier, open) {}
        }
    }

    fun waitOnColdLock(advance: (Long) -> Unit) {
        advance(FIRST_NOTICE_MS)
        val initial = checkNotNull(frame.opening)
        check(initial.screen.clock == "06:00" && initial.rows.singleOrNull() != null)
        advance(ONE_MINUTE_MS)
        check(frame.opening?.rows == initial.rows && banner() == null)
    }

    private fun row(): Arrival<NoticeTarget>? {
        val now = frame
        return now.opening
            ?.rows
            ?.firstOrNull()
            ?.newest
            ?: now.lock
                ?.rows
                ?.firstOrNull()
                ?.newest
            ?: now.center.banner
            ?: now.leading.pill
    }

    private fun key(item: Arrival<NoticeTarget>): String = "notice-${item.seq}"

    private fun Arrival<NoticeTarget>.project(): Arrival<Ctx> =
        Arrival(seq, (context as NoticeTarget.Open).context, sender, preview, glyph, yourTurn)

    fun checkTurn(
        view: ComposeView,
        expected: Arrival<Ctx>,
    ) {
        check(frame.center.banner == null && frame.leading.pill?.project() == expected)
        val turn = title.lexicon["notice.yourTurn"] ?: "Your turn"
        check(
            view.shellNodes(unmerged = true).any { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { it.text == turn }
            },
        ) { "Missing player turn label" }
    }

    internal fun lockRows(): List<NoticeGroup<Ctx>> {
        val now = frame
        val stack = now.opening?.rows ?: now.lock?.rows.orEmpty()
        return stack.map { NoticeGroup(it.newest.project(), it.count) }
    }

    internal fun banner(): Arrival<Ctx>? = frame.center.banner?.project()

    fun label(context: Ctx): String? = row()?.takeIf { it.context == NoticeTarget.Open(context) }?.let(::key)

    fun badges(): Map<ThreadId, Int> = frame.center.badges.threads

    fun appBadges(): Map<AppId, Int> = frame.center.badges.apps

    fun visible(): Ctx? = (row()?.context as? NoticeTarget.Open)?.context
}

private const val FIRST_NOTICE_MS = 3_578L
private const val ONE_MINUTE_MS = 60_000L
