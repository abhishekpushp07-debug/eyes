// The Compose modules on a computer without Android: Compose for the desktop from Maven Central, same packages, same Skia.
// A result here is called "desk". It never stands for the Android build.
pluginManagement {
    includeBuild("../../../build-logic")
    repositories { mavenCentral() }
    val kotlin = Regex("kotlin = \"(.+)\"").find(file("../../../gradle/libs.versions.toml").readText())!!.groupValues[1]
    plugins { id("org.jetbrains.kotlin.plugin.compose") version kotlin }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
    versionCatalogs { create("libs") { from(files("../../../gradle/libs.versions.toml")) } }
}

val root = settingsDir.resolve("../../..").canonicalFile
rootProject.name = "studio-desk"
rootProject.projectDir = root
rootProject.buildFileName = "tools/book3/desk/root.gradle.kts"

for (path in listOf("kernel", "script:model", "script:compiler", "script:cli", "engine", "sim", "testkit", "panel")) {
    include(":$path")
    project(":$path").projectDir = root.resolve(path.replace(':', '/'))
}
for (path in listOf("ui:kit", "ui:phone", "surfaces", "apps:files", "apps:ledger", "render:fx")) {
    include(":$path")
    project(":$path").projectDir = root.resolve(path.replace(':', '/'))
    project(":$path").buildFileName = root.toPath().relativize(settingsDir.resolve("compose.gradle.kts").toPath()).let { path.replace(Regex("[^:]+:?"), "../") + it }
}
for (name in listOf("androidx", "stub", "bench")) {
    include(":$name")
    project(":$name").projectDir = settingsDir.resolve(name)
}
