plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.kit"
}

dependencies {
    api(project(":kernel"))
    api(project(":script:model"))
    implementation(libs.activity.compose)
}
