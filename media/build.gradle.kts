plugins {
    id("studio.android.library")
}

android {
    namespace = "studio.media"
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":platform"))
}
