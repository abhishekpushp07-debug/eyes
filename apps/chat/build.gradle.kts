plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.chat"
}

dependencies {
    implementation(project(":script:model"))
    testImplementation(libs.activity.compose)
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
}
