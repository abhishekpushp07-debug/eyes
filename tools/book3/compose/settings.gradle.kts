// Compiles the real Compose sources for the desktop and draws them into PNG files, on a computer without Google's Maven. See README.md.
pluginManagement {
    repositories { mavenCentral() }
    val kotlin = file("../../../gradle/libs.versions.toml").readLines().first { it.startsWith("kotlin = ") }.split('"')[1]
    plugins {
        id("org.jetbrains.kotlin.jvm") version kotlin
        id("org.jetbrains.kotlin.multiplatform") version kotlin
        id("org.jetbrains.kotlin.plugin.compose") version kotlin
        id("org.jetbrains.kotlin.plugin.serialization") version kotlin
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
    versionCatalogs { create("libs") { from(files("../../../gradle/libs.versions.toml")) } }
}

rootProject.name = "studio-look"
include(":collection", ":stand")

// The real modules, with one build script of ours instead of their own.
val root = settingsDir.resolve("../../..").canonicalFile
listOf("script", "ui", "apps", "media").forEach { include(":$it"); project(":$it").projectDir = root.resolve(it) }
project(":media").buildFileName = "only-a-folder-here"
for (path in listOf("kernel", "script:model", "engine", "ui:kit", "ui:phone", "ui:testkit", "media:video", "surfaces", "apps:files", "apps:photos")) {
    include(":$path")
    project(":$path").run {
        projectDir = root.resolve(path.replace(':', '/'))
        buildFileName = settingsDir.resolve("module.gradle.kts").relativeTo(projectDir).path
    }
}
