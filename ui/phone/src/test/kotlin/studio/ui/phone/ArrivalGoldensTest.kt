// Fixed device sizes, motion samples and neutral fixtures. Story text stays outside the screenshots.
@file:Suppress("MagicNumber")

package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.kernel.StoryClock
import studio.script.model.Lexicons
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Pill
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.sms
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.notify.AppNotice
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.CallRow
import studio.ui.phone.notify.CallStatus
import studio.ui.phone.notify.Leading
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NoticeTheme
import studio.ui.phone.notify.ReminderRow
import studio.ui.phone.notify.burstSurface
import studio.ui.phone.notify.mountedLeadingPill
import studio.ui.phone.notify.noticeCard
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.homePill
import studio.ui.phone.shell.statusBar
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ArrivalGoldensTest {
    @Test
    fun lockRowsAcrossBothClocksSizesAndThemes() {
        val displays = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)
        val groups = listOf(emptyList(), listOf(1), listOf(2, 1, 2), listOf(4))
        val files =
            listOf(360L, 1422L).flatMap { minute ->
                groups.flatMap { counts ->
                    val name = "notice-lock-$minute-${counts.sum()}"
                    captureThemes(name, displays) {
                        lockSurface(ArrivalExamples.stack(minute, counts), arrivalTheme().lock) {}
                    }
                }
            }
        assertEquals(32, files.distinct().size)
        for ((minute, clock) in mapOf(360L to "06:00", 1422L to "23:42")) {
            for (counts in groups) {
                val lock = figures { lockSurface(ArrivalExamples.stack(minute, counts), arrivalTheme().lock) {} }
                assertEquals(listOf(clock, "10 Feb 2024") + counts.filter { it > 1 }.map { "$it" }, lock)
            }
        }
    }

    private fun captureThemes(
        name: String,
        displays: List<ShotConfig>,
        content: @Composable () -> Unit,
    ) = displays.flatMap { display ->
        listOf(true, false).map { dark ->
            val config = display.copy(dark = dark)
            Shot.capture(name, config) {
                StudioTheme(arrivalTitle.manifest.phone, dark = dark, content = content)
            }
            name to config
        }
    }

    @Test
    fun arrivalMatrix() {
        val samples = noticeSamples()
        assertEquals(22, samples.distinct().size)
        for ((scene, config) in samples) {
            Shot.capture("notice-${scene.name.lowercase()}", config) {
                StudioTheme(
                    arrivalTitle.manifest.phone,
                    dark = config.dark,
                ) { ArrivalExamples.scene(scene, arrivalTheme()) }
            }
        }
    }

    @Test
    fun playerTurnKeepsTheConversationAndHomeControlClear() {
        captureThemes("notice-your-turn", listOf(ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT))) {
            ArrivalExamples.guidance(arrivalTheme(), yourTurn = true)
        }
    }

    @Test
    fun noticesInContext() {
        val files =
            listOf("banners", "calls", "reminders").flatMap { name ->
                captureThemes("notice-$name", listOf(ShotConfig.PhoneSmall)) {
                    val theme = arrivalTheme()
                    Column(
                        Modifier.fillMaxSize().background(Studio.colors.surface0).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ArrivalExamples.cards(name, theme)
                    }
                }
            }
        assertEquals(6, files.distinct().size)
    }
}

internal object ArrivalExamples {
    private val alarm = ReminderRow(3L, "Check the door", StoryClock(1260), chat.id)
    private val journal = AppNotice(AppId("journal"), "Journal", "From the desk “Arrive early”")
    private val weather = AppNotice(AppId("forecast"), "Weather", "2 severe weather alerts")
    private val direct = Arrival<NoticeTarget>(5L, NoticeTarget.Open(chat), "Jo Carter", "Did you see the envelope?")
    private val team = Arrival<NoticeTarget>(4L, NoticeTarget.Open(group), "Work", "Jo: I found it.")
    private val reminder = Arrival<NoticeTarget>(3L, NoticeTarget.Reminder(alarm), alarm.quoted, alarm.clock)
    private val smsRow = Arrival<NoticeTarget>(2L, NoticeTarget.Open(sms), "Jo Carter", "Call when you can.")
    private val rows = listOf(direct, team, smsRow, reminder, external(1L, journal))

    private fun external(
        seq: Long,
        app: AppNotice,
    ) = Arrival<NoticeTarget>(seq, NoticeTarget.External(seq, app), app.label, app.lines.joinToString("\n"))

    fun stack(
        minute: Long,
        counts: List<Int>,
    ) = LockScreen(arrivalTime(minute), counts.mapIndexed { index, count -> NoticeGroup(rows[index], count) })

    @Composable
    fun scene(
        scene: NoticeScene,
        theme: NoticeTheme,
    ) {
        when (scene) {
            NoticeScene.STACK -> lockSurface(stack(1422L, listOf(1, 2, 1, 1, 1)), theme.lock) {}
            NoticeScene.HOLD -> arrivalEnding(EndingStage.HELD, theme)
            NoticeScene.CONTINUE -> arrivalEnding(EndingStage.CONTINUE, theme)
            NoticeScene.LEADING -> guidance(theme)
            else -> overConversation { overlay(scene, theme) }
        }
    }

    @Composable
    fun guidance(
        theme: NoticeTheme,
        yourTurn: Boolean = false,
    ) {
        val colors = Studio.colors
        val time = arrivalTime(360L)
        Column(Modifier.fillMaxSize().background(colors.surface0)) {
            val profile = StatusProfile("Network", 75, time)
            statusBar(mutableStateOf(time), profile, Studio.type.meta.copy(color = colors.onSurfaceHigh), Modifier) {}
            mountedLeadingPill(
                Leading(direct.copy(yourTurn = yourTurn)),
                theme.alert,
                theme.pill,
                reducedMotion = true,
            ) {}
            Column(Modifier.weight(1f)) { overConversation {} }
            homePill("Home", colors.onSurfaceHigh, "Story waiting") {}
        }
    }

    @Composable
    private fun overlay(
        scene: NoticeScene,
        theme: NoticeTheme,
    ) {
        val style = theme.alert
        when (scene) {
            NoticeScene.BANNER -> {
                noticeCard(NoticeGroup(direct, 1), style, announce = true) {}
            }

            NoticeScene.BURST -> {
                val burst = BannerBurst("\"You left the light on.\" \"The door is open.\" \"Look outside.\"")
                burstSurface(burst.visible(700L), style.palette, theme.motion)
            }

            NoticeScene.REMINDER -> {
                noticeCard(NoticeGroup(reminder, 1), style, announce = true) {}
            }

            NoticeScene.MISSED -> {
                callNotice(CallStatus.Missed(3), theme, inThread = false)
            }

            else -> {
                error("Expected an overlay")
            }
        }
    }

    @Composable
    fun cards(
        name: String,
        theme: NoticeTheme,
    ) {
        when (name) {
            "banners" -> {
                examples(theme)
            }

            "calls" -> {
                callNotice(CallStatus.Missed(1), theme)
                callNotice(CallStatus.Missed(3), theme)
                callNotice(CallStatus.Dialing, theme)
                callNotice(CallStatus.Ended(67L), theme)
            }

            else -> {
                noticeCard(NoticeGroup(reminder, 1), theme.alert, announce = true) {}
                noticeCard(NoticeGroup(reminder, 1), theme.lock.card) {}
                Pill(checkNotNull(alarm.pill(chat.id)), Icons.Clock)
            }
        }
    }

    @Composable
    private fun examples(theme: NoticeTheme) {
        val long = direct.copy(preview = "A very long preview, with the rest of the sentence hidden. ".repeat(4))
        val cards = listOf(direct, team, external(4L, journal), external(2L, weather), reminder, long)
        for (row in cards) noticeCard(NoticeGroup(row, 1), theme.alert) {}
    }

    @Composable
    fun callNotice(
        status: CallStatus,
        theme: NoticeTheme,
        inThread: Boolean = true,
    ) {
        val row = CallRow(chat.id, direct.sender, StoryClock(480), status)
        val glyph =
            when (status) {
                is CallStatus.Missed -> "call.missed"
                CallStatus.Dialing -> "call.dialing"
                is CallStatus.Ended -> "call.ended"
            }
        val text = checkNotNull(row.pill(chat.id, Lexicons.defaults))
        val notice = Arrival<NoticeTarget>(7L, NoticeTarget.Open(chat), row.contact, text, glyph)
        noticeCard(NoticeGroup(notice, 1), theme.alert, announce = true) {}
        if (inThread) Pill(text, Icons.Phone)
    }
}
