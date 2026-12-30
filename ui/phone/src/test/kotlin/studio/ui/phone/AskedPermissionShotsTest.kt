package studio.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.AskedPermission
import studio.ui.phone.shell.askedPermission
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@Suppress("MagicNumber") // A narrow phone in dp.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AskedPermissionShotsTest {
    private val short =
        AskedPermission(
            "Halt",
            "Read your texts and put what matters on the trip card",
            "Halt asks for your texts.",
            persistentListOf("Allow", "Not now"),
        )
    private val long =
        AskedPermission(
            "Halt, the ticket for all of the north",
            "Read your texts, look for tickets, times and places in them, and put what matters on a card. "
                .repeat(
                    4,
                ).trim(),
            "Halt asks for your texts.",
            persistentListOf("Allow", "Not before the train has left"),
        )

    @Test
    fun aShortRequestAndALongOne() {
        val card = short.copy(shown = persistentListOf("Trip card \"Summer\"", "Ona, Tove, Rask · still valid"))
        val every = listOf("permission-short" to short, "permission-card" to card, "permission-long" to long)
        for ((name, asked) in every) {
            for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                for (dark in listOf(false, true)) {
                    Shot.capture(name, ShotConfig(360, 640, dark = dark, fontScale = scale)) {
                        StudioTheme(dark = dark, reduceMotion = true) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Studio.colors.surface0,
                                    ).padding(Studio.dimens.space24),
                                contentAlignment = Alignment.Center,
                            ) { askedPermission(asked, {}) { Icon(Icons.Grid, null) } }
                        }
                    }
                }
            }
        }
    }
}
