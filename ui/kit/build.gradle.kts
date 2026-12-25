plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.kit"
}

dependencies {
    api(project(":kernel"))
    api(project(":script:model"))
    implementation(libs.activity.compose)
    testImplementation(libs.roborazzi)
}

tasks.withType<Test>().configureEach {
    inputs.file(layout.projectDirectory.file("src/test/fixtures/avatar-examples.tsv"))
}
