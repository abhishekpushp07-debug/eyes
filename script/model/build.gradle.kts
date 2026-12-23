plugins {
    id("studio.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    api(project(":kernel"))
    api(libs.serialization.json)
}

tasks.withType<Test>().configureEach {
    inputs.files(rootProject.fileTree("titles/_fixtures/golden") { include("**/*.tsv", "**/*.toml") })
}
