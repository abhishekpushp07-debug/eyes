plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.serialization.plugin)
    implementation(libs.agp)
    compileOnly(libs.bundletool) { isTransitive = false }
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

kotlin.sourceSets.named("main") {
    kotlin.srcDir("../src/main/kotlin")
}
