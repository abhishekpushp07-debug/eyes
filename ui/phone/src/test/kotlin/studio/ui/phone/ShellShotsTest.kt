package studio.ui.phone

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShellSlots
import studio.ui.phone.shell.shellLayers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal val fixtureApp = AppId("alpha")
internal val fixtureQuestion = Overlay("Choose", required = true, coversContext = true)

internal fun sampleSlots(send: (PhoneAction<String>) -> Unit): ShellSlots<String> =
    ShellSlots(
        lock = { BasicText("Unlock", Modifier.clickable { send(PhoneAction.Unlock) }) },
        home = {
            Column {
                BasicText("First", Modifier.clickable { send(PhoneAction.OpenApp(fixtureApp, "Inbox")) })
                BasicText("Second", Modifier.clickable { send(PhoneAction.OpenApp(AppId("beta"), "Other")) })
            }
        },
        app = { screen ->
            BasicText(screen.route, Modifier.clickable { send(PhoneAction.Push("Detail")) })
        },
        scene = { place -> BasicText(place.value) },
        overlay = { sheet -> BasicText(sheet.key, Modifier.clickable { send(PhoneAction.HideOverlay(sheet.key)) }) },
    )

internal fun ComposeView.tapShell(label: String) {
    val node =
        shellNodes().single { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == label } == true
        }
    assertTrue(
        node.config
            .getOrNull(SemanticsActions.OnClick)
            ?.action
            ?.invoke() == true,
    )
    settleShell()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ShellShotsTest {
    @Test
    fun coveredScreensLeaveTheSemanticsTree() {
        val home = PhoneUiState<String>(locked = false)
        val state = androidx.compose.runtime.mutableStateOf(home)
        val slots = sampleSlots {}
        withShell({ shellLayers(state::value, slots) {} }) { view ->
            assertEquals(listOf("First", "Second"), view.shellText())
            state.value = home.copy(scene = PlaceId("park"))
            view.settleShell()
            assertEquals(listOf("park"), view.shellText())
            state.value = home.copy(overlay = fixtureQuestion)
            view.settleShell()
            assertEquals(listOf("Choose"), view.shellText())
            state.value = home.copy(overlay = fixtureQuestion.copy(pinned = true))
            view.settleShell()
            assertEquals(listOf("First", "Second", "Choose"), view.shellText())
            state.value = home.copy(locked = true)
            view.settleShell()
            assertEquals(listOf("Unlock"), view.shellText())
        }
    }
}
