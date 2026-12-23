import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault(because = "Validates a single configuration value without producing files")
abstract class CheckIdentityTask : DefaultTask() {
    @get:Input
    abstract val applicationId: Property<String>

    @TaskAction
    fun checkIdentity() {
        if (applicationId.get().startsWith("app.placeholder")) {
            throw GradleException("set studio.applicationId before building a release")
        }
    }
}
