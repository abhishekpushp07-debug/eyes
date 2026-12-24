package studio.ui.phone

import androidx.compose.runtime.Composable
import org.junit.Test
import studio.kernel.AppId
import studio.kernel.Level
import studio.kernel.Log
import studio.kernel.LogEvent
import studio.script.model.AppDef
import studio.script.model.ir.Target
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class PluginsTest {
    @Test
    fun duplicateIsNamedAndUnknownToolGetsTheRegisteredCard() {
        val card = Tool("card")
        val known = Tool("clock")
        val plugins = Plugins(emptyList(), listOf(card, known))
        assertSame(known, plugins.surface("clock"))
        assertSame(card, plugins.surface("future"))
        val duplicate =
            assertFailsWith<IllegalArgumentException> {
                Plugins(emptyList(), listOf(card, known, Tool("clock")))
            }
        assertTrue("clock" in duplicate.message.orEmpty())
        assertFailsWith<IllegalArgumentException> { Plugins(emptyList(), listOf(known)) }
    }

    @Test
    fun unregisteredAppsAreOmittedAndTheWarningContainsNoAuthoredText() {
        val previous = Log.sink
        val minimum = Log.minLevel
        val warnings = mutableListOf<String>()
        try {
            Log.minLevel = Level.WARN
            Log.sink = { level, _, message -> if (level == Level.WARN) warnings.add(message) }
            val plugins = Plugins(emptyList(), listOf(Tool("card")))
            assertTrue(plugins.launcher(listOf(AppDef(AppId("other"), "unknown", "Private"))).isEmpty())
            assertEquals(listOf(LogEvent.PLUGIN_APP_UNAVAILABLE.name), warnings)
        } finally {
            Log.sink = previous
            Log.minLevel = minimum
        }
    }

    private class Tool(
        override val kind: String,
    ) : SurfacePlugin {
        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }
}
