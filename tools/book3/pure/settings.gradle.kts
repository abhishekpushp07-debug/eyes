pluginManagement { repositories { mavenCentral() } }
dependencyResolutionManagement {
    repositories { mavenCentral() }
    versionCatalogs { create("libs") { from(files("../../gradle/libs.versions.toml")) } }
}
rootProject.name = "pure"
val repo = settingsDir.resolve("../..").canonicalFile
for (path in listOf("kernel", "script/model", "script/compiler", "script/cli", "engine", "sim", "testkit")) {
    val name = ":" + path.replace('/', ':')
    include(name)
    project(name).projectDir = repo.resolve(path)
    project(name).buildFileName = "pure.gradle.kts" // there is none: everything stands in the root script
}
project(":script").projectDir = repo.resolve("script")
project(":script").buildFileName = "pure.gradle.kts"
