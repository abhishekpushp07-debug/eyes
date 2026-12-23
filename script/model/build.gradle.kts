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

// Load real title data in the compiler without a reverse project dependency on it.
tasks.withType<Test>().configureEach {
    val file = project(":script:compiler").layout.buildDirectory.file("fixtures/loaded-title.json")
    val names = project.file("src/test/fixtures/catalog-ids.txt")
    val golden = "${names.readLines().first()}.title.json"
    dependsOn(":script:compiler:loadedTitleFixture")
    inputs.file(file).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files(project.fileTree("src/test/golden") { include("*.json") })
    systemProperty("studio.loadedTitle", file.get().asFile.absolutePath)
    systemProperty("studio.titleGolden", golden)
}
