package studio.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.OpContext
import studio.ui.kit.StudioTheme
import studio.ui.phone.notify.AppNotice
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.LocalNoticeIcons
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.noticeCard
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.shell.PhoneTitle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Identifiers and image digest represent two independent sample apps.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class AppNoticesShotsTest {
    private val digest = "a".repeat(64)
    private val book = PhoneTitle(arrivalTitle.copy(assets = mapOf("logo" to digest)))
    private val first = AppNotice(AppId("one"), "Journal", "From desk “New”", AssetId("logo"))
    private val second = AppNotice(AppId("two"), "Weather", "2 reports", AssetId("missing"))
    private val icons = mutableSetOf<PhoneImage>()
    private val dismissed = mutableListOf<Long>()
    private val slot =
        object : ImageSlot {
            @Composable
            override fun Image(
                asset: PhoneImage,
                sizePx: IntSize,
                modifier: Modifier,
                contentDescription: String?,
            ) {
                assertEquals(IntSize(36, 36), sizePx)
                SideEffect { icons.add(asset) }
                Spacer(modifier)
            }

            override fun prefetch(
                asset: AssetRef,
                sizePx: IntSize,
            ) = Unit
        }

    @Test
    fun externalAssetAndLetteredFallback() {
        withShell({
            StudioTheme(arrivalTitle.manifest.phone) {
                CompositionLocalProvider(LocalNoticeIcons provides slot) {
                    Column {
                        card(1L, first)
                        card(2L, second)
                    }
                }
            }
        }) { view ->
            assertEquals(AssetRef("logo", "image", false, hash = digest), icons.single().ref)
            assertEquals("W", second.letter)
            val cards = view.shellNodes().filter { it.noticeDescription() != null }
            assertEquals(
                listOf("Journal, From desk\n“New”", "Weather, 2 reports"),
                cards.map { it.noticeDescription() },
            )
            val click = cards.last().config[SemanticsActions.OnClick].action
            assertTrue(click?.invoke() == true)
            assertEquals(listOf(2L), dismissed)
            assertEquals<List<OpContext>>(listOf(OpContext.InApp(second.app)), opened)
        }
    }

    private val opened = mutableListOf<OpContext>()

    @Composable
    private fun card(
        seq: Long,
        app: AppNotice,
    ) {
        val theme = rememberNoticeTheme(book) {}
        val row = Arrival<NoticeTarget>(seq, NoticeTarget.External(seq, app), app.label, app.lines.joinToString("\n"))
        noticeCard(NoticeGroup(row, 1), theme.alert, announce = true) {
            it.context.tap(opened::add, dismissed::add)
        }
    }
}
