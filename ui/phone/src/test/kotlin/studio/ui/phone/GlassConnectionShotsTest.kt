package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Text
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.GlassWallpaper
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.noticeCard
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.shell.PhoneTitle
import studio.ui.phone.shell.QuestionBar
import studio.ui.phone.shell.ShadeContent
import studio.ui.phone.shell.questionFrame
import studio.ui.phone.shell.shadePanel
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.captureHardware

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GlassConnectionShotsTest {
    private val target: NoticeTarget = NoticeTarget.Open(NoticePlayback.chat)
    private val arrival = Arrival(FIRST, target, "Mina", "I sent the address.")

    @Test
    fun lockAndPulledShadeUseTheStaticWallpaper() {
        capture("lock") {
            val style = rememberNoticeTheme(PhoneTitle(ShellGallery.mini)) { Paper() }
            val lock = LockScreen(StoryInstant(MORNING), listOf(NoticeGroup(arrival, SINGLE)))
            lockSurface(lock, style.lock, onUnlock = {})
        }
        capture("shade") {
            Paper()
            val style = rememberNoticeTheme(PhoneTitle(ShellGallery.mini)) { Paper() }.shade("10 Feb 2024")
            val content = ShadeContent(style.date, style.empty, listOf(listOf(arrival)), style.background, style.text)
            shadePanel({ content }, { HALF }, { it.seq }, {}) { row ->
                noticeCard(NoticeGroup(row, SINGLE), style.card, onTap = null)
            }
        }
    }

    @Test
    fun questionAndSheetUseTheStaticWallpaper() {
        capture("question") {
            val question = QuestionBar.visible("When did the call end?", "search", false)
            questionFrame(question) { Paper() }
        }
        capture("sheet") {
            val sheet =
                BottomSheet("Share with") {
                    Column(Modifier.padding(Studio.dimens.space24)) {
                        Text("Messages", style = Studio.type.title)
                        Text("Save to files", style = Studio.type.body)
                    }
                }
            OverlayHost(sheet, onDismiss = {}) { Paper() }
        }
    }

    private fun capture(
        name: String,
        content: @Composable () -> Unit,
    ) {
        Shot.captureHardware("phone-glass-$name", ShotConfig.PhoneSmall.copy(dark = true)) {
            StudioTheme(dark = true, reduceMotion = true) {
                CompositionLocalProvider(LocalDeviceTier provides DeviceTier.STANDARD) {
                    GlassWallpaper({ null }, { Paper() }, content)
                }
            }
        }
    }

    @Composable
    private fun Paper() {
        val ink = Studio.colors
        val colors = listOf(ink.accent, ink.surface0, ink.pin, ink.surface1, ink.accent)
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)))
    }

    private companion object {
        const val MORNING = 420L
        const val FIRST = 1L
        const val SINGLE = 1
        const val HALF = 0.5f
    }
}
