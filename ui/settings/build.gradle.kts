plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.settings"
}

dependencies {
    implementation(project(":ui:kit"))
}
