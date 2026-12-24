plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.surfaces"
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
}

// The fallback route deliberately uses the compiler's binding-free episode fixtures.
tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles", ":script:compiler:engineTraceFixture")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.dir(rootProject.file("script/compiler/build/fixtures/engine-level-zero"))
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
}
