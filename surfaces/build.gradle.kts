plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.surfaces"
    val measuredRelease = buildTypes.getByName("release")
    buildTypes.create("benchmark") {
        initWith(measuredRelease)
        matchingFallbacks.add("release")
    }
}

dependencies {
    testImplementation(libs.activity.compose)
    testImplementation(project(":apps:chat"))
    testImplementation(project(":apps:files"))
    testImplementation(project(":apps:evidence"))
    testImplementation(project(":apps:ledger"))
    testImplementation(project(":script:compiler"))
    add("benchmarkImplementation", libs.activity.compose)
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
    implementation(project(":media:video"))
    implementation(project(":render:fx"))
    implementation(project(":render:scene3d"))
}

// The fallback route deliberately uses the compiler's binding-free episode fixtures.
tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles", ":script:compiler:engineTraceFixture")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.dir(rootProject.file("script/compiler/build/fixtures/engine-level-zero"))
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
}
