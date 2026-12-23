import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings

class StudioSettingsPlugin : Plugin<Settings> {
    override fun apply(target: Settings) {
        target.gradle.rootProject {
            pluginManager.apply(StudioModuleGraphPlugin::class.java)
            pluginManager.apply(StudioPurityPlugin::class.java)
            pluginManager.apply(StudioGenericityPlugin::class.java)
            pluginManager.apply(StudioCoveragePlugin::class.java)
            pluginManager.apply(StudioApiPlugin::class.java)
            pluginManager.apply(StudioGatePlugin::class.java)
            pluginManager.apply(StudioLedgerPlugin::class.java)
            pluginManager.apply(StudioSecretsPlugin::class.java)
        }
    }
}
