plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.testkit"
}

dependencies {
    api(libs.robolectric)
    implementation(project(":ui:kit"))
    implementation(libs.activity.compose)
    implementation(libs.roborazzi)
}
