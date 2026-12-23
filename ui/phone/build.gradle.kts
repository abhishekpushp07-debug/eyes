plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.phone"
}

dependencies {
    api(project(":kernel"))
    implementation(libs.immutable)
    implementation(libs.activity.compose)
    testImplementation(libs.activity.compose)
    implementation(project(":ui:kit"))
    implementation(project(":engine"))
}
