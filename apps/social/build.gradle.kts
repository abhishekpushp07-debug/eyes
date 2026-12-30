plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.social"
    val measuredRelease = buildTypes.getByName("release")
    buildTypes.create("benchmark") {
        initWith(measuredRelease)
        matchingFallbacks.add("release")
    }
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
    implementation(project(":media:video"))
    testImplementation(libs.activity.compose)
}

tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
}
