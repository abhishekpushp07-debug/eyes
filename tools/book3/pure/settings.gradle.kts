// The modules without Android, on a computer that cannot reach Google's Maven. Same folders, same plugins, same checks.
pluginManagement {
    includeBuild("logic")
    repositories { mavenCentral() }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
    versionCatalogs { create("libs") { from(files("../../../gradle/libs.versions.toml")) } }
}

val root = settingsDir.resolve("../../..").canonicalFile
rootProject.name = "studio-pure"
rootProject.projectDir = root
rootProject.buildFileName = "tools/book3/pure/root.gradle.kts"

for (path in listOf("kernel", "script:model", "script:compiler", "script:cli", "engine", "sim", "testkit", "desk", "panel")) {
    include(":$path")
    project(":$path").projectDir = root.resolve(path.replace(':', '/'))
}
