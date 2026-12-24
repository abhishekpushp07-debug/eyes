package studio.ui.kit

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.Surface
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ButtonsShotsTest {
    @Test
    fun allActionsKeepTheirTouchTargets() {
        assertKitTouchTargets(expected = FOUR) {
            StudioTheme {
                Column {
                    PrimaryButton("Save", {})
                    SecondaryButton("Edit", {})
                    QuietButton("Skip", {})
                    OptionChip(SHORT, {})
                }
            }
        }
    }

    @Test
    fun buttonsAtRestPressedAndDisabled() {
        for (scale in listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT)) {
            val config = ShotConfig(WIDTH, BUTTON_HEIGHT, dark = true, fontScale = scale)
            Shot.capturePressed("buttons", config) { source ->
                StudioTheme {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        val size = Studio.dimens
                        Column(
                            Modifier.padding(size.space16),
                            verticalArrangement = Arrangement.spacedBy(size.space12),
                        ) {
                            actions(true, null)
                            actions(true, source)
                            actions(false, null)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun actions(
        enabled: Boolean,
        source: MutableInteractionSource?,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
            PrimaryButton("Save", {}, enabled = enabled, interactionSource = source)
            SecondaryButton("Edit", {}, enabled = enabled, interactionSource = source)
            QuietButton("Skip", {}, enabled = enabled, interactionSource = source)
        }
    }

    @Test
    fun longerChoicesGrowWithoutClipping() {
        assertEquals(listOf(FIVE, TWENTY, FORTY_FIVE), listOf(SHORT, MEDIUM, LONG).map { it.split(' ').size })
        options(ShotConfig(WIDTH, OPTIONS_HEIGHT, dark = true))
        options(ShotConfig(WIDTH, LARGE_HEIGHT, dark = true, fontScale = ShotConfig.ACCESSIBLE_FONT))
    }

    private fun options(config: ShotConfig) {
        var scroll: ScrollState? = null
        Shot.capturePressed("options", config) { source ->
            StudioTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // Measure unbounded height so a too-small screenshot fails instead of cutting off a line.
                    val state = rememberScrollState()
                    SideEffect { scroll = state }
                    Column(
                        Modifier.verticalScroll(state).padding(Studio.dimens.space16),
                        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
                    ) {
                        OptionChip(SHORT, {}, mark = "A")
                        OptionChip(MEDIUM, {}, interactionSource = source)
                        OptionChip(LONG, {})
                        OptionChip(SHORT, {}, tried = true)
                    }
                }
            }
        }
        assertEquals(ZERO, assertNotNull(scroll).maxValue)
    }

    private companion object {
        const val ZERO = 0
        const val FOUR = 4
        const val FIVE = 5
        const val TWENTY = 20
        const val FORTY_FIVE = 45
        const val WIDTH = 412
        const val BUTTON_HEIGHT = 228
        const val OPTIONS_HEIGHT = 496
        const val LARGE_HEIGHT = 824
        const val NORMAL = 1f
        const val SHORT = "Check the morning train schedule"
        const val MEDIUM =
            "Please wait by the ticket counter while I check whether the earlier train still has two seats available for us."
        const val LONG =
            "Before we leave the station, let me check the departure board once more. If the last train has already " +
                "gone, we can walk across the bridge and take the night bus from the stop next to the public library " +
                "on the corner of Park Street."
    }
}
