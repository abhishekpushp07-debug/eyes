// The pure modules alone, without Android: kernel, script, engine, sim. For computers that cannot reach dl.google.com.
// Use tools/book3/pure.sh. The real build stays the judge; this one only tells you early.
pluginManagement { repositories { mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositories { mavenCentral() }
    versionCatalogs { create("libs") { from(files("../../../gradle/libs.versions.toml")) } }
}
rootProject.name = "pure"
val repo = file("../../..")
listOf("kernel", "script/model", "script/compiler", "engine", "testkit", "sim", "script/cli").forEach { path ->
    val id = ":" + path.replace('/', ':')
    include(id)
    project(id).projectDir = repo.resolve(path)
    project(id).buildFileName = "../".repeat(path.count { it == '/' } + 1) + "tools/book3/pure/module.gradle.kts"
}
project(":script").projectDir = repo.resolve("script")
