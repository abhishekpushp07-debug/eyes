plugins { `kotlin-dsl` }

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.serialization.plugin)
    runtimeOnly(libs.binary.validator)
    compileOnly(variantOf(libs.detekt.cli) { classifier("all") }) { isTransitive = false }
}

val real = file("../../../../build-logic")
kotlin.sourceSets.named("main") {
    kotlin.srcDir(real.resolve("convention/src/main/kotlin"))
    kotlin.srcDir("stub")
    // What needs the Android plugin or joins the whole gate stays with the real build.
    kotlin.exclude("studio/build/NativeReport*", "studio/build/SizeBudget*", "StudioAndroid*", "CheckNativeLibs*", "CheckReleaseContents*", "SizeReport*", "StudioGate*", "StudioCoverage*", "GateScope*", "ReleaseInspection*")
    kotlin.exclude("StudioSettings*", "ComposeReport*", "StudioShots*", "StudioClocks*", "LedgerCheck*", "ReleasePack*")
}
sourceSets.main { resources.srcDir(real.resolve("convention/src/main/resources")) }

gradlePlugin {
    plugins {
        for ((name, type) in mapOf("titlepack" to "TitlePack", "sim" to "Sim", "kotlin.jvm" to "KotlinJvm", "quality" to "Quality", "pure" to "Pure")) {
            register(name.replace('.', '-')) {
                id = "studio.$name"
                implementationClass = "Studio${type}Plugin"
            }
        }
    }
}
