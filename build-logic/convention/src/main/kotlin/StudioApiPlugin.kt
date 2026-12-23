import org.gradle.api.Plugin
import org.gradle.api.Project

class StudioApiPlugin : Plugin<Project> {
    override fun apply(root: Project) {
        for (path in listOf(":kernel", ":script:model", ":engine")) {
            val module = root.project(path)
            module.pluginManager.withPlugin("studio.kotlin.jvm") {
                module.pluginManager.apply("binary-compatibility-validator")
                // An explicit refresh may be followed by a check. A gate never refreshes its own baseline.
                module.tasks.named("apiCheck").configure { mustRunAfter("apiDump") }
            }
        }
    }
}
