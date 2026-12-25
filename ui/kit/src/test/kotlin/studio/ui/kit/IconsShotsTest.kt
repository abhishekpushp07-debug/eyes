package studio.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class IconsShotsTest {
    @Test
    fun allIconsUseOneGridAndBothThemes() {
        val assets = allIcons()
        assertEquals(COUNT, assets.distinctBy { it.name }.size)
        for ((first, second) in assets.zip(allIcons())) {
            assertSame(first, second)
            assertEquals(SIDE.dp, first.defaultHeight)
            assertEquals(SIDE.dp, first.defaultWidth)
        }
        for (dark in listOf(false, true)) {
            Shot.capture("icons", ShotConfig(WIDTH, HEIGHT, dark)) {
                StudioTheme(dark = dark) {
                    Column(
                        Modifier.fillMaxSize().background(Studio.colors.surface0),
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        for (row in assets.chunked(COLUMNS)) {
                            Row(Modifier.fillMaxWidth()) {
                                for (icon in row) {
                                    Column(
                                        Modifier.width(CELL.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(icon, null)
                                        Text(icon.name, style = Studio.type.meta, color = Studio.colors.onSurfaceMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun allIcons() =
        with(Icons) {
            listOf(
                Back,
                Search,
                Send,
                Attach,
                Mic,
                Camera,
                Phone,
                Video,
                More,
                Pin,
                PinFilled,
                Check,
                DoubleCheck,
                Clock,
                Lock,
                Unlock,
                File,
                Folder,
                Image,
                Play,
                Pause,
                Info,
                Close,
                Chevron,
                Keyboard,
                Bell,
                Home,
                Grid,
                Compare,
                Timeline,
                Scale,
                ChatBubble,
                Reply,
            )
        }

    private companion object {
        const val COUNT = 33
        const val SIDE = 24
        const val COLUMNS = 4
        const val CELL = 100
        const val WIDTH = CELL * COLUMNS
        const val HEIGHT = 448
    }
}
