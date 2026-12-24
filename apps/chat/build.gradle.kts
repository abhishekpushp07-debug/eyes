import com.android.build.api.variant.HostTestBuilder

plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.chat"
    val optimized = buildTypes.getByName("release")
    buildTypes.create("benchmark") {
        initWith(optimized)
        matchingFallbacks.add("release")
    }
    // The device fixture uses precisely the same disabled counters as the release timeline.
    sourceSets
        .getByName("benchmark")
        .kotlin.directories
        .add("src/release/kotlin")
}

// AGP enables only debug host tests by default. Also test the release-like benchmark fixture.
androidComponents {
    beforeVariants(selector().withBuildType("benchmark")) { variant ->
        variant.hostTests.getValue(HostTestBuilder.UNIT_TEST_TYPE).enable = true
    }
}

dependencies {
    implementation(project(":script:model"))
    implementation(libs.emoji2)
    testImplementation(libs.activity.compose)
    testImplementation(project(":apps:evidence"))
    implementation(project(":render:fx"))
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
}

// The chat motion contract compares the production tokens with the published table.
tasks.withType<Test>().configureEach {
    // Share the normal test helpers without replaying debug-only counter checks against a release build.
    if (name == "testBenchmarkUnitTest") include("**/BenchmarkConversationTest.class")
    dependsOn(":compileTitles")
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
    inputs
        .files(
            rootProject.fileTree("build/titles") {
                include("*/title.pack", "*/s1/e01.pack")
            },
        ).withPathSensitivity(PathSensitivity.RELATIVE)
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
