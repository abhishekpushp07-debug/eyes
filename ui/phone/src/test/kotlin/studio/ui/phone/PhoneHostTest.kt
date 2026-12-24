package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.kernel.Lexicon
import studio.ui.phone.plugin.PhoneHost
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.ShellNavigator
import kotlin.test.Test
import kotlin.test.assertEquals

private typealias FixtureHost = PhoneHost<State<String>, AppId, String, String, String, Unit>

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PhoneHostTest {
    @Test
    fun readsSelectorThenDispatchesThroughTheOnlyBoundary() {
        val events = mutableListOf<String>()
        val actions = mutableListOf<PhoneAction<String>>()
        val host =
            object : FixtureHost {
                override val session = mutableStateOf("ready")
                override val title = AppId("sample")
                override val lex = Lexicon(mapOf("route" to "main"))
                override val services = Unit
                override val nav = ShellNavigator<String, String>({ actions.add(it) }, {}, { events.add(it) })

                override fun intent(intent: String) {
                    events.add(intent)
                }

                override fun cue(id: String) {
                    events.add(id)
                }
            }
        withShell({ plugin(host) }) {
            assertEquals(listOf("ready", "tap"), events)
            assertEquals(listOf<PhoneAction<String>>(PhoneAction.OpenApp(host.title, "main")), actions)
        }
    }
}

@Composable
private fun plugin(host: FixtureHost) {
    val value = host.session.value
    LaunchedEffect(value) {
        host.intent(value)
        host.nav.open(host.title, host.lex.text("route"))
        host.cue("tap")
    }
}
