plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.calls"
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
    implementation(project(":media:video"))
    testImplementation(libs.activity.compose)
}
