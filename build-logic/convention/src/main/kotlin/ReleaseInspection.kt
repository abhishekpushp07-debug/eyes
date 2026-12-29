import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register

internal fun Project.installReleaseInspection() {
    val components = extensions.getByType<ApplicationAndroidComponentsExtension>()
    val practice =
        rootProject.fileTree("titles") { include("_template/title.toml", "_fixtures/*/title.toml") }
    val seeds = rootProject.layout.projectDirectory.file("config/genericity/seed.txt")
    val honest = rootProject.layout.projectDirectory.file("config/genericity/harmless.txt")
    val requested = providers.gradleProperty("studio.solo").orElse(providers.gradleProperty("studio.titles"))
    components.onVariants(components.selector().withBuildType("release")) { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val output = variant.artifacts.get(SingleArtifact.APK)
        val obfuscation = variant.artifacts.get(SingleArtifact.OBFUSCATION_MAPPING_FILE)
        val outputBundle = variant.artifacts.get(SingleArtifact.BUNDLE)

        fun inspection(
            task: String,
            choose: CheckReleaseContentsTask.() -> Unit,
        ) = tasks.register<CheckReleaseContentsTask>(task) {
            group = "verification"
            choose()
            mapping.set(obfuscation)
            seed.set(seeds)
            sealedBuild.set(providers.gradleProperty(SEALED_TITLES).isPresent)
            harmless.set(honest)
            fixtures.from(practice)
            requestedTitles.set(
                requested.orNull
                    .orEmpty()
                    .split(',')
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                    .toSet(),
            )
        }

        val validation = inspection("checkReleaseContents$name") { packages.set(output) }
        val bundleCheck = inspection("checkBundleContents$name") { bundle.set(outputBundle) }
        tasks.matching { it.name == "assemble$name" || it.name == "bundle$name" }.configureEach {
            dependsOn(validation)
            if (this.name == "bundle$name") dependsOn(bundleCheck)
        }
    }
}
