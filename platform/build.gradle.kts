plugins {
    id("studio.android.library")
}

android {
    namespace = "studio.platform"
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":engine"))
}
