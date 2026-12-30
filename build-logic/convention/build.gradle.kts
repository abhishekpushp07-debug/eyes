plugins {
    `kotlin-dsl`
}

// Without Google's repository the Android plugins stay out and build-logic/pure stands in for the few names the rest uses.
val pure = providers.environmentVariable("STUDIO_PURE").isPresent

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.serialization.plugin)
    if (!pure) implementation(libs.agp)
    if (!pure) compileOnly(libs.bundletool) { isTransitive = false }
    implementation(libs.compose.compiler)
    implementation(libs.kover.gradle.plugin)
    runtimeOnly(libs.binary.validator)
    testImplementation(libs.junit)
    compileOnly(variantOf(libs.detekt.cli) { classifier("all") }) { isTransitive = false }
}

gradlePlugin {
    plugins {
        register("titlepack") {
            id = "studio.titlepack"
            implementationClass = "StudioTitlePackPlugin"
        }
        register("sim") {
            id = "studio.sim"
            implementationClass = "StudioSimPlugin"
        }
        register("jvm") {
            id = "studio.kotlin.jvm"
            implementationClass = "StudioKotlinJvmPlugin"
        }
        register("android-library") {
            id = "studio.android.library"
            implementationClass = "StudioAndroidLibraryPlugin"
        }
        register("android-compose") {
            id = "studio.android.compose"
            implementationClass = "StudioAndroidComposePlugin"
        }
        register("android-app") {
            id = "studio.android.app"
            implementationClass = "StudioAndroidAppPlugin"
        }
        register("settings") {
            id = "studio.settings"
            implementationClass = "StudioSettingsPlugin"
        }
        register("quality") {
            id = "studio.quality"
            implementationClass = "StudioQualityPlugin"
        }
    }
}

// GateScopeTest reads how the modules name the tasks of others, StudioModulesTest which of them need no Android.
tasks.test {
    inputs.files(fileTree("../..") { include("settings.gradle.kts", "*/build.gradle.kts", "*/*/build.gradle.kts") })
}

kotlin.sourceSets.named("main") {
    kotlin.srcDir("../src/main/kotlin")
    if (pure) {
        kotlin.srcDir("../pure")
        kotlin.exclude("StudioAndroid*.kt", "StudioShots.kt", "SizeReportTask.kt", "**/SizeBudget.kt", "**/NativeReport.kt")
    }
}
if (pure) {
    kotlin.sourceSets.named("test") {
        kotlin.exclude("SizeReportTaskTest.kt", "PackagedProfileTest.kt", "**/SizeBudget*.kt", "**/NativeReport*.kt")
    }
}
