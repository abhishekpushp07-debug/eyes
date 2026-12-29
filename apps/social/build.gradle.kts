plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.social"
}

dependencies {
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
    testImplementation(libs.activity.compose)
}
