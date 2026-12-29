plugins {
    id("studio.android.library")
}

android {
    namespace = "studio.media.video"
}

dependencies {
    implementation(project(":kernel"))
    api(libs.coroutines.core)
}
