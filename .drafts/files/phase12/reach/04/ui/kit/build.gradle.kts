plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.kit"
}

dependencies {
    api(project(":kernel"))
    testImplementation(libs.activity.compose)
}
