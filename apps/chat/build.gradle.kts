plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.chat"
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
}
