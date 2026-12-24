plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.evidence"
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
    testImplementation(project(":script:model"))
    testImplementation(project(":script:compiler"))
    testImplementation(libs.tomlj)
    testImplementation(libs.activity.compose)
}

tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
    inputs.files(rootProject.fileTree("titles") { include("*/lexicon.toml", "*/title.toml") })
    inputs.files(fileTree("src/main/kotlin") { include("**/*.kt") })
    inputs.files(rootProject.fileTree("surfaces/src/main/kotlin") { include("**/*.kt") })
}
