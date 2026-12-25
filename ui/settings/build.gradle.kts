plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.settings"
}

dependencies {
    api(libs.immutable)
    implementation(project(":ui:kit"))
    testImplementation(libs.activity.compose)
}
