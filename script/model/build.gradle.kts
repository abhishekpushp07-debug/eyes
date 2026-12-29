plugins {
    id("studio.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Crews add words every day. WordsTest checks them, so they stay out of the frozen signatures (ADR-3065B).
configure<kotlinx.validation.ApiValidationExtension> {
    ignoredPackages.add("studio.script.model.words")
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
