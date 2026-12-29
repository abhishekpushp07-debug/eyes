// The pure modules of the studio, without the Android plugin: for a computer that cannot reach dl.google.com.
// It proves Kotlin and JVM tests. It is not the gate, and nothing the app builds may depend on it.
pluginManagement { repositories { mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositories { mavenCentral() }
    versionCatalogs { create("libs") { from(files("../../../gradle/libs.versions.toml")) } }
}

rootProject.name = "lane"
val repo = rootDir.resolve("../../..").canonicalFile
for (path in listOf("kernel", "script:model", "script:compiler", "script:cli", "engine", "sim", "testkit", "panel", "platform")) {
    val folder = repo.resolve(path.replace(':', '/'))
    if (!folder.isDirectory) continue
    include(":$path")
    project(":$path").projectDir = folder
    project(":$path").buildFileName = "lane.gradle.kts"
}
include(":script")
project(":script").projectDir = repo.resolve("script")
project(":script").buildFileName = "lane.gradle.kts"
include(":rules")
project(":rules").projectDir = rootDir.resolve("build/rules").apply { mkdirs() }
include(":stage")
include(":screens")
