plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.hub"
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":engine"))
    testImplementation(libs.activity.compose)
}
