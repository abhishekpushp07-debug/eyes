plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.files"
}

dependencies {
    testImplementation(libs.activity.compose)
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
}
