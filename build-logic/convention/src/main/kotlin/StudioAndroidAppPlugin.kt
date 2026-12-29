import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class StudioAndroidAppPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply(StudioNativeLibsPlugin::class.java)
            configureAndroid()
            configureCompose()
            dependencies.add("implementation", androidCatalog.findLibrary("activity-compose").get())
            configureAppVariants()
            installReleaseInspection()
            // Local assembly is usable without credentials. Release artifacts always require an explicit request.
            afterEvaluate {
                tasks.named("assemble") {
                    description = "Assembles the debug and benchmark APKs."
                    setDependsOn(listOf("assembleDebug", "assembleBenchmark"))
                }
            }
        }
}

private fun Project.configureAppVariants() {
    val sdk = androidCatalog.level("targetSdk")
    val store = providers.environmentVariable("STUDIO_KEYSTORE").orNull
    val storePassword = providers.environmentVariable("STUDIO_KEYSTORE_PASSWORD").orNull
    val alias = providers.environmentVariable("STUDIO_KEY_ALIAS").orNull
    val keyPassword = providers.environmentVariable("STUDIO_KEY_PASSWORD").orNull
    val credentials = listOf(store, storePassword, alias, keyPassword)
    val configured = credentials.none { it.isNullOrBlank() }
    val internalUnsigned = providers.gradleProperty("studio.internalUnsigned").orNull == "true"
    val allowUnsigned = internalUnsigned && credentials.all { it.isNullOrEmpty() }
    extensions.configure<ApplicationExtension> {
        defaultConfig.targetSdk = sdk
        // A title's asset is named by its digest and has no ending of its own, so its last digit stands for one. Films and
        // recordings then lie open in the APK and play from their place. checkReleaseContents holds this.
        androidResources.noCompress += DIGITS.map(Char::toString)
        if (configured) {
            signingConfigs.create("release") {
                storeFile = file(requireNotNull(store))
                this.storePassword = storePassword
                keyAlias = alias
                this.keyPassword = keyPassword
            }
        }
        configureBuildTypes()
    }
    val signing =
        tasks.register("checkReleaseSigning") {
            group = "verification"
            doLast {
                if (internalUnsigned && !allowUnsigned) {
                    throw GradleException("unsigned export requires an empty signing configuration")
                }
                if (!configured && !allowUnsigned) throw GradleException("release signing not configured")
            }
        }
    tasks.configureEach {
        if (name in releaseTasks) dependsOn(signing)
    }
}

private const val DIGITS = "0123456789abcdef"

private val releaseTasks =
    setOf(
        "assembleRelease",
        "bundleRelease",
        "packageRelease",
        "packageReleaseBundle",
        "signReleaseBundle",
    )

private fun ApplicationExtension.configureBuildTypes() {
    val arm = listOf("arm64-v8a", "armeabi-v7a")
    val optimize = getDefaultProguardFile("proguard-android-optimize.txt")
    val releaseKey = signingConfigs.findByName("release")
    val debugKey = signingConfigs.getByName("debug")
    buildTypes.getByName("debug") {
        ndk.abiFilters.addAll(arm + "x86_64")
    }
    val release =
        buildTypes.getByName("release") {
            ndk.abiFilters.addAll(arm)
            signingConfig = releaseKey
            // R8 full mode is the AGP default.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(optimize, "proguard-rules.pro")
        }
    buildTypes.create("benchmark") {
        initWith(release)
        matchingFallbacks.add("release")
        isDebuggable = false
        isProfileable = true
        signingConfig = debugKey
    }
}
