plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.surfaces"
}

dependencies {
    debugImplementation(libs.activity.compose)
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
}
