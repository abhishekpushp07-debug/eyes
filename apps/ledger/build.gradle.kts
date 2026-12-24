plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.ledger"
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
}

tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs
        .files(
            rootProject.fileTree("build/titles") {
                include("*/title.pack", "*/s1/e01.pack", "*/s1/e02.pack", "*/s1/e03.pack")
            },
        ).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
}
