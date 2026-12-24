import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault(because = "Validates a single configuration value without producing files")
abstract class CheckIdentityTask : DefaultTask() {
    @get:Input
    abstract val applicationId: Property<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val identityStrings: RegularFileProperty

    @TaskAction
    fun checkIdentity() {
        if ("STUDIO_PLACEHOLDER_ICON" in identityStrings.get().asFile.readText()) {
            throw GradleException("replace the placeholder icon")
        }
        if (applicationId.get().startsWith("app.placeholder")) {
            throw GradleException("set studio.applicationId before building a release")
        }
    }
}
