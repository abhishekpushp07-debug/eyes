plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.media.video"
}

dependencies {
    api(project(":kernel"))
    api(project(":script:model"))
    api(libs.coroutines.core)
    implementation(project(":platform"))
    implementation(project(":media"))
    implementation(libs.media3.exoplayer)
}
