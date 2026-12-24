plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.chat"
}

dependencies {
    implementation(project(":script:model"))
    implementation(libs.emoji2)
    testImplementation(libs.activity.compose)
    testImplementation(project(":apps:evidence"))
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
}

// The chat motion contract compares the production tokens with the published table.
tasks.withType<Test>().configureEach {
    inputs
        .file(layout.projectDirectory.file("../../docs/chat-motion.md"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .files(
            fileTree("src/main/kotlin/studio/apps/chat") {
                include("**/*.kt")
            },
        ).withPathSensitivity(PathSensitivity.RELATIVE)
}

tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
}
