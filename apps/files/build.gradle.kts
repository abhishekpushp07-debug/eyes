plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.files"
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
}
