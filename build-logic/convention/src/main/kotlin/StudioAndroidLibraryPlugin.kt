import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

class StudioAndroidLibraryPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("com.android.library")
            configureAndroid()
        }
}

internal val Project.androidCatalog: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.level(name: String): Int = findVersion(name).get().requiredVersion.toInt()

internal fun Project.configureAndroid() {
    pluginManager.apply("studio.quality")
    dependencies.add("testImplementation", dependencies.project(":testkit"))
    val catalog = androidCatalog
    val java = JavaVersion.toVersion(catalog.level("jvm"))
    extensions.configure<CommonExtension> {
        compileSdk = catalog.level("compileSdk")
        compileSdkMinor = catalog.level("compileSdkMinor")
        defaultConfig.minSdk = catalog.level("minSdk")
        compileOptions.sourceCompatibility = java
        compileOptions.targetCompatibility = java
        buildFeatures.apply {
            buildConfig = false
            aidl = false
            resValues = false
            shaders = false
            viewBinding = false
        }
        testOptions.unitTests.isIncludeAndroidResources = true
        // All pictures of `:surfaces` in one process need more than the 512 MB that Gradle gives a test by itself.
        testOptions.unitTests.all { it.maxHeapSize = "1536m" }
    }
    extensions.configure<KotlinAndroidProjectExtension> {
        jvmToolchain(catalog.level("jvm"))
        explicitApi()
        compilerOptions.allWarningsAsErrors.set(true)
    }
}
