import org.gradle.api.Plugin
import org.gradle.api.Project

/** The source guards that need no Android module. */
class StudioPurePlugin : Plugin<Project> {
    override fun apply(root: Project) {
        root.pluginManager.apply(StudioPurityPlugin::class.java)
        root.pluginManager.apply(StudioGenericityPlugin::class.java)
        root.pluginManager.apply(StudioApiPlugin::class.java)
        // Only the name that :kernel hangs its own check on. The graph of all modules is checked by the real build.
        root.tasks.register("checkModuleGraph")
    }
}
