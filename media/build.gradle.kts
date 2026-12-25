plugins {
    id("studio.android.library")
}

android {
    namespace = "studio.media"
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":platform"))
    implementation(platform(libs.compose.bom))
    api(libs.compose.runtime)
    api(libs.coroutines.core)
    implementation(libs.coil.compose)
    implementation(libs.media3.exoplayer)
    testImplementation(libs.robolectric)
    testImplementation(project(":engine"))
}

// The pinned Robolectric SDK needs the same test JDK as the Compose screenshot harness.
val testJvm =
    libs.versions.robolectricJvm
        .get()
        .toInt()
val testLauncher =
    extensions.getByType<JavaToolchainService>().launcherFor {
        languageVersion.set(JavaLanguageVersion.of(testJvm))
    }
tasks.withType<Test>().configureEach {
    javaLauncher.set(testLauncher)
    systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
}
