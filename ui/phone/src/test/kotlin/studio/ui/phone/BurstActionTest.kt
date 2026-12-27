package studio.ui.phone

import android.view.View.MeasureSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.burstSurface
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.pageLayout
import studio.ui.phone.shell.phonePage
import studio.ui.phone.shell.reportPhoneHeader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class BurstActionTest : BannerFixture() {
    private val burst = BannerBurst(listOf("One", "Two", "Three"), mapOf(0 to "A", 1 to "B", 2 to "C"))

    @Test
    fun transparentStackReservesItsSpaceWithoutAnnouncingOrDismissing() {
        val rows = mutableStateOf(burst.visible(-1L))
        val palette = noticeStyle(false).palette
        var dismissals = 0
        withShell({
            Column {
                burstSurface(rows.value, palette, BannerMotion(180, reduceMotion = true)) {
                    dismissals++
                    true
                }
                Box(Modifier.fillMaxSize().testTag("body"))
            }
        }) { view ->
            fun top() =
                view
                    .shellNodes()
                    .single { it.config.getOrNull(SemanticsProperties.TestTag) == "body" }
                    .boundsInRoot.top

            assertEquals(0f, top())
            rows.value = burst.visible(700L)
            view.settleShell(1)
            val reserved = top()
            assertTrue(reserved > 0f)
            val hidden = view.shellNodes()
            assertTrue(
                hidden.none {
                    it.config
                        .getOrNull(SemanticsActions.OnClick)
                        ?.action
                        ?.invoke() == true
                },
            )
            assertEquals(0, dismissals)
            assertTrue(hidden.none { SemanticsProperties.LiveRegion in it.config })

            val x = view.width / 2f
            val y = reserved / 2f
            view.gesture(x, y, frameAfterDown = true)
            view.settleShell(50)
            assertEquals(0, dismissals)
            assertEquals(reserved, top())
            view.stackActions()
            view.gesture(x, y)
            assertEquals(1, dismissals)
        }
    }

    @Test
    fun immediateActivityResumeRetiresAllThreeStackActions() {
        val rows = burst.visible(700L)
        val palette = noticeStyle(false).palette
        var dismissals = 0
        withShellActivity({
            burstSurface(rows, palette, BannerMotion(0, true)) {
                dismissals++
                true
            }
        }) { activity, view ->
            val retained = view.stackActions()
            activity.pause().resume()
            assertTrue(retained.none { it() })
            assertEquals(0, dismissals)
            view.settleShell()
            assertTrue(retained.none { it() })
            assertEquals(0, dismissals)
            assertTrue(view.stackActions().first()())
            assertEquals(1, dismissals)
        }
    }

    @Test
    fun refusedStackRetiresAllThreeActionsEvenAfterItFitsAgain() {
        val app = AppId("chat")
        val home = PhoneUiState<AppRoute>(locked = false)
        val inbox = PhoneReducer.reduce(home, PhoneAction.OpenApp(app, AppRoute(app)))
        val rows = burst.visible(700L)
        val palette = noticeStyle(false).palette
        var dismissals = 0
        withShell({
            phonePage(inbox.pageLayout(), {
                burstSurface(rows, palette, BannerMotion(0, true)) {
                    dismissals++
                    true
                }
            }, Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.reportPhoneHeader().fillMaxWidth().height(48.dp))
                    Box(Modifier.fillMaxSize().testTag("body"))
                }
            }
        }) { view ->
            fun body() =
                view.shellNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == "body" }.boundsInRoot
            val limit = body().top.toInt() + 48
            view.resizeShell(view.width, limit)
            assertEquals(48f, body().height)
            val retained = view.stackActions()

            fun assertRetired() {
                assertTrue(retained.none { it() })
                assertEquals(0, dismissals)
            }

            fun exact(px: Int) = MeasureSpec.makeMeasureSpec(px, MeasureSpec.EXACTLY)
            view.layoutParams = view.layoutParams.apply { height = limit - 1 }
            view.measure(exact(view.width), exact(limit - 1))
            view.layout(0, 0, view.width, limit - 1)
            assertRetired()
            view.settleShell(1)
            assertEquals(48f, body().top)
            assertRetired()

            view.resizeShell(view.width, limit)
            assertEquals(48f, body().height)
            assertRetired()
            assertTrue(view.stackActions().first()())
            assertEquals(1, dismissals)
        }
    }

    private fun ComposeView.stackActions(): List<() -> Boolean> {
        val cards = shellNodes().filter { it.config.contains(SemanticsProperties.LiveRegion) }
        assertEquals(3, cards.size)
        return cards.map {
            assertTrue(it.layoutInfo.isPlaced)
            checkNotNull(it.config[SemanticsActions.OnClick].action)
        }
    }
}
