plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.apps.chat"
}

dependencies {
    implementation(project(":script:model"))
    implementation(libs.emoji2)
    testImplementation(libs.activity.compose)
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
}
