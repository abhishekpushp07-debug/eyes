package studio.apps.evidence

import androidx.compose.runtime.Composable
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.picker.EvidencePicker
import studio.apps.evidence.picker.PickerLayer
import studio.apps.evidence.picker.PickerState
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PickerShotsTest {
    @Test
    fun fullFilteredAndAlreadyShown() {
        capture("full", pickerFixture())
        capture("filtered", pickerFixture().apply { search(FILTER) })
        capture("disabled", pickerFixture(shown = setOf(DISABLED)), dark = true)
    }

    private fun capture(
        name: String,
        model: EvidencePicker,
        dark: Boolean = false,
    ) {
        Shot.capture("picker-$name", ShotConfig.PhoneTall.copy(dark = dark)) {
            PickerHost(model, dark)
        }
    }
}

@Composable
internal fun PickerHost(
    model: EvidencePicker?,
    dark: Boolean = false,
) {
    StudioTheme(dark = dark, reduceMotion = true) {
        PickerLayer(model, open = model != null, dismiss = {}) {}
    }
}

internal fun pickerFixture(
    shown: Set<String> = emptySet(),
    valid: () -> Boolean = { true },
    deliver: (String) -> Unit = {},
): EvidencePicker {
    val state = PickerState(inventory, shown, listOf(DISABLED, "55", "57"))
    return EvidencePicker(state, valid, deliver)
}

private val names =
    listOf("Station map", "Platform ticket", "Clock tower", "Garden gate", "Rain forecast", "Library card", "Bike rack")
private val labels = listOf("Gallery", "Messages", "Notebook", "Files")
private val inventory =
    BoardState(
        List(PIN_COUNT) { index ->
            val name = names[index % names.size]
            val source = PinSource(index.toString(), labels[index % labels.size], null, "day")
            val hint = if (index == HIDDEN_MATCH) "A folded map" else ""
            HeldPin(index.toString(), "$name $index", hint, source, false)
        },
    )

internal const val FILTER = "map"
internal const val DISABLED = "58"
internal const val PIN_COUNT = 60
private const val HIDDEN_MATCH = 59
