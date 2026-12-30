package studio.ui.phone.plugin

import studio.kernel.Log
import studio.kernel.LogEvent
import studio.kernel.Registry
import studio.script.model.AppDef

/** Resolve once at boot. An unsupported app is absent from the launcher, never an inert tile. */
public class Plugins(
    applications: Iterable<AppPlugin>,
    tools: Iterable<SurfacePlugin>,
    /** The first room that opens is drawn. */
    public val scenes: List<ScenePlugin> = emptyList(),
) {
    public val apps: Registry<String, AppPlugin> = registry(applications, AppPlugin::kind)
    public val surfaces: Registry<String, SurfacePlugin> = registry(tools, SurfacePlugin::kind)
    private val card = requireNotNull(surfaces["card"]) { "Missing fallback surface: card" }

    public fun app(kind: String): AppPlugin? {
        val plugin = apps[kind]
        if (plugin == null) Log.w { LogEvent.PLUGIN_APP_UNAVAILABLE }
        return plugin
    }

    public fun launcher(definitions: List<AppDef>): List<AppDef> = definitions.filter { app(it.kind) != null }

    public fun surface(kind: String): SurfacePlugin = surfaces[kind] ?: card
}

private fun <P : Any> registry(
    values: Iterable<P>,
    kind: (P) -> String,
): Registry<String, P> {
    val result =
        Registry.build<String, P> {
            values.forEach { plugin ->
                val key = kind(plugin)
                require(key.isNotBlank()) { "A plugin kind must not be blank" }
                register(key, plugin)
            }
        }
    return requireNotNull(result.getOrNull()) { result.problemsOrEmpty().joinToString { it.message } }
}
