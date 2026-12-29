import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension

plugins {
    id("studio.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    api(project(":engine"))
    implementation(libs.serialization.json)
}

// The watch is tested with the practice title and the real engine.
tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
}

// Coverage counts every step of a loop. Finding a mark in a picture takes four million of them, and the 440 pictures of its test
// then need three minutes instead of half a one. The test runs in full; only the counting is left out for these classes.
pluginManager.withPlugin("org.jetbrains.kotlinx.kover") {
    extensions.configure<KoverProjectExtension> {
        currentProject.instrumentation.excludedClasses.addAll(
            "studio.panel.Screen*",
            "studio.panel.Relief*",
            "studio.panel.Reading*",
            "studio.panel.Leaked*",
        )
    }
}
