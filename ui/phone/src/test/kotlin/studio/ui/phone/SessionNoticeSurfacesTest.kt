package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.sessionAlerts
import studio.ui.phone.notify.sessionLock
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Fixed synthetic story times, pause lengths and pointer coordinates exercise a 412 x 915 dp phone.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class SessionNoticeSurfacesTest {
    private val ops =
        listOf(
            Op.Enter(chat),
            Op.Say(sender, Body.Text("First"), StoryInstant(360L)),
            Op.Enter(group),
            Op.Say(sender, Body.Text("Second"), StoryInstant(361L)),
        )

    private class Phone(
        script: List<Op>,
        opening: StoryInstant? = null,
    ) : AutoCloseable {
        private val program = NoticeProgram(script, follow = true, opening = opening)
        val time =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, program.title, program.episode, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        val session = time.director
        val notices = SessionNotices(session, program.title, time.clock, time.scope)
        val routes = mutableListOf<Ctx?>()
        var draws = 0
        val gap = with(program.title.manifest.pacing) { bubbleGapMs + minTypingMs }
        private val sample = lockStyle(false)
        private val card = NoticeStyle<NoticeTarget>(sample.card.palette, {}, { it.preview })
        private val style = LockStyle(card, sample.heading, sample.insertionMs, sample.wallpaper)

        private fun open(context: Ctx) {
            routes.add(context)
            session.intent(Intent.Focus(context))
        }

        @Composable
        fun content(minute: State<StoryInstant?>? = null) {
            SideEffect { draws++ }
            Box {
                sessionAlerts(notices, card, BannerMotion(0, true), "New", ::open)
                notices.sessionLock(style, "Earlier", ::open, minute) { routes.add(null) }
            }
        }

        override fun close() = time.close()
    }

    private fun ComposeView.tapNotice(label: String) {
        val row = shellNodes().single { it.noticeDescription()?.contains(label) == true }
        assertTrue(row.config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    @Test
    fun tappingTheBurstOverAnOpenConversationDismissesItInPlace() {
        val batch = SysEvent("banners", mapOf("list" to "\"Desk: Notice\""))
        val script = ops.take(2) + Op.Sys(batch)
        Phone(script).use { phone ->
            phone.time.advance(phone.gap)
            withShell({ phone.content() }) { view ->
                view.tapNotice("First")
                phone.time.advance(0L)
                val deadline = phone.time.nowMs + 2_000L
                while (phone.notices.state.value.burst == null && phone.time.nowMs < deadline) phone.time.advance(10L)
                assertNotNull(phone.notices.state.value.burst)
                view.settleShell()
                val row =
                    view.shellNodes().single {
                        val text = it.config.getOrNull(SemanticsProperties.Text).orEmpty()
                        it.config.getOrNull(SemanticsActions.OnClick) != null &&
                            text.any { line -> line.text == "Desk: Notice" }
                    }
                assertTrue(row.config[SemanticsActions.OnClick].action?.invoke() == true)
                phone.time.advance(0L)
                view.settleShell()
                assertNull(phone.notices.state.value.burst)
                assertEquals(listOf<Ctx?>(chat), phone.routes)
                assertEquals(chat, phone.session.state.value.director.focus)
            }
        }
    }

    @Test
    fun theOpeningAndThePersistentPillRouteOnlyOnceWithoutRedrawingTheirHost() =
        Phone(ops, StoryInstant(360L)).use { phone ->
            withShell({ phone.content() }) { view ->
                val draws = phone.draws
                phone.time.advance(phone.gap - 1L)
                view.settleShell()
                assertTrue(view.shellNodes().none { it.noticeDescription() != null })
                assertTrue("06:00" in view.shellText())
                phone.time.advance(1L)
                view.settleShell(42)
                view.tapNotice("First")
                phone.time.advanceUntilIdle()
                view.settleShell()
                assertEquals(chat, phone.session.state.value.director.focus)
                assertTrue(phone.notices.state.value.leading.homeDot)
                view.tapNotice("Second")
                phone.time.advanceUntilIdle()
                view.settleShell()
                assertEquals(listOf<Ctx?>(chat, group), phone.routes)
                assertEquals(group, phone.session.state.value.director.focus)
                assertFalse(phone.notices.state.value.leading.homeDot)
                assertTrue(view.shellNodes().none { it.noticeDescription() != null })
                assertEquals(draws, phone.draws)
            }
        }

    @Test
    fun sevenHoursAwayMountsARecapAndTheOutstandingRowResumesThePriorContext() =
        Phone(ops + ops).use { phone ->
            phone.time.advance(phone.gap)
            phone.notices.tap(phone.notices.state.value.playback, NoticeTarget.Open(chat)) {}
            phone.time.advanceUntilIdle()
            for (focus in listOf(group, chat)) {
                phone.session.intent(Intent.Focus(focus))
                phone.time.advanceUntilIdle()
            }
            phone.session.intent(Intent.Pause)
            phone.time.advance(0L)
            phone.time.advance(7 * 3_600_000L)
            phone.session.intent(Intent.Resume)
            phone.time.advanceUntilIdle()
            withShell({ phone.content() }) { view ->
                val rows = view.shellNodes().filter { it.noticeDescription() != null }
                assertEquals(4, rows.size)
                assertEquals(3, rows.count { it.noticeDescription()?.startsWith("Earlier") == true })
                val fresh = rows.single { it.noticeDescription()?.startsWith("Earlier") == false }
                assertTrue(fresh.config[SemanticsActions.OnClick].action?.invoke() == true)
                phone.time.advance(0L)
                view.settleShell()
                assertNull(phone.notices.state.value.recap)
                assertEquals(chat, phone.session.state.value.director.focus)
                assertTrue(phone.routes.isEmpty())
                assertTrue(view.shellNodes().none { it.noticeDescription()?.startsWith("Earlier") == true })
            }
        }

    private fun withGroupBanner(check: Phone.(ComposeView, () -> Boolean) -> Unit) =
        Phone(ops).use { phone ->
            phone.time.advance(phone.gap)
            phone.notices.tap(phone.notices.state.value.playback, NoticeTarget.Open(chat)) {}
            val end = phone.time.nowMs + 10_000L
            while (phone.notices.state.value.center.banner == null && phone.time.nowMs < end) phone.time.advance(10L)
            val banner = assertNotNull(phone.notices.state.value.center.banner)
            assertEquals(NoticeTarget.Open(group), banner.context)
            withShell({ phone.content() }) { view ->
                val alert = view.shellNodes().single { SemanticsProperties.LiveRegion in it.config }
                assertEquals(banner.preview, alert.noticeDescription())
                phone.check(view, assertNotNull(alert.config[SemanticsActions.OnClick].action))
            }
        }

    @Test
    fun retainedBannerCannotConsumePressWhilePaused() =
        withGroupBanner { _, press ->
            session.intent(Intent.Pause)
            time.advance(0L)
            assertNull(notices.state.value.center.banner)
            assertFalse(press())
            assertTrue(routes.isEmpty())
        }

    @Test
    fun bannerCannotOpenTheWaitingPillBeforeTheNextFrame() =
        withGroupBanner { view, retained ->
            val center = notices.state.value.center
            val banner = assertNotNull(center.banner)
            time.advance(assertNotNull(center.queue.deadlineMs()) - time.nowMs)
            val next = notices.state.value
            assertNull(next.center.banner)
            assertEquals(banner, next.leading.pill)
            assertFalse(retained())
            assertTrue(routes.isEmpty())
            assertEquals(chat, session.state.value.director.focus)
            view.settleShell()
            view.tapNotice(banner.preview)
            assertEquals(listOf<Ctx?>(group), routes)
        }

    @Test
    fun swipingTheBannerLeavesTheThreadWaitingAndDoesNotClearItsShadeRow() =
        withGroupBanner { view, _ ->
            val before = notices.state.value
            val banner = assertNotNull(before.center.banner)
            view.swipeNotice(70f, 26f, 60f, 0f)
            time.advance(0L)
            view.settleShell()
            val after = notices.state.value
            assertNull(after.center.banner)
            assertEquals(before.shade, after.shade)
            assertEquals(banner, after.leading.pill)
            assertTrue(routes.isEmpty())
            assertEquals(chat, session.state.value.director.focus)
        }

    @Test
    fun anUntimedOpeningKeepsItsKnownDateAndUnlockButtonWithoutInventingAClock() =
        Phone(listOf(Op.Enter(chat), Op.Say(sender, Body.Text("First")))).use { phone ->
            phone.time.advance(phone.gap - 1L)
            val screen = assertNotNull(phone.notices.state.value.opening).screen
            assertNull(screen.clock)
            assertEquals(assertNotNull(phone.session.state.value.view.episodeDate).format(), screen.date)
            withShell({ phone.content() }) { view ->
                view.settleShell(42)
                assertTrue("Unlock" in view.shellText())
                view.tapShell("Unlock")
                phone.time.advance(0L)
                view.settleShell()
                assertFalse(phone.session.state.value.director.locked)
                assertEquals(listOf<Ctx?>(null), phone.routes)
            }
        }

    @Test
    fun theMountedLockUsesTheSharedPhoneMinute() =
        Phone(ops).use { phone ->
            val before = StoryInstant(1_439L)
            val minute = mutableStateOf<StoryInstant?>(before)
            withShell({ phone.content(minute) }) { view ->
                phone.time.advance(phone.gap)
                view.settleShell(42)
                assertTrue("23:59" in view.shellText())
                assertTrue(before.date.format() in view.shellText())
                minute.value = before + 1L
                view.settleShell()
                assertTrue("00:00" in view.shellText())
                assertTrue((before + 1L).date.format() in view.shellText())
                assertTrue(view.shellNodes().any { it.noticeDescription()?.contains("First") == true })
            }
        }

    @Test
    fun aSwipeOnTheEmptyLockUnlocksToHomeAndDoesNotFocusAnyThread() =
        Phone(ops).use { phone ->
            phone.time.advance(phone.gap)
            withShell({ phone.content() }) { view ->
                view.swipeNotice(208f, 460f, 0f, -48f)
                phone.time.advance(0L)
                view.settleShell()
                assertEquals(listOf<Ctx?>(null), phone.routes)
                assertFalse(phone.session.state.value.director.locked)
                assertNull(phone.session.state.value.director.focus)
                assertTrue(
                    phone.session.state.value.readThrough
                        .isEmpty(),
                )
            }
        }
}
