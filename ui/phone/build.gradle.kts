plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.ui.phone"
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":engine"))
}
