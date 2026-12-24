plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.phone"
}

dependencies {
    api(project(":kernel"))
    implementation(libs.immutable)
    implementation(libs.activity.compose)
    testImplementation(libs.activity.compose)
    implementation(project(":script:model"))
    implementation(project(":ui:kit"))
    implementation(project(":engine"))
}

// The UI bot is test-only. Compile the same internal driver without exposing sim internals
// or pulling the development compiler into the phone's runtime graph.
val botSource = layout.buildDirectory.dir("generated/test/sessionBot")
val prepareSessionBot =
    tasks.register<Sync>("prepareSessionBot") {
        from(rootProject.file("sim/src/main/kotlin")) {
            include("studio/sim/SessionTypes.kt", "studio/sim/SessionBot.kt")
        }
        into(botSource)
    }
android.sourceSets["test"]
    .kotlin.directories
    .add(botSource.get().asFile.absolutePath)
tasks.matching { it.name.startsWith("compile") && it.name.endsWith("UnitTestKotlin") }.configureEach {
    dependsOn(prepareSessionBot)
}

tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
}
