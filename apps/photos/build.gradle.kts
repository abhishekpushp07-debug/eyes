plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.photos"
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
    testImplementation(project(":media:video"))
    testImplementation(libs.activity.compose)
}

tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
}
