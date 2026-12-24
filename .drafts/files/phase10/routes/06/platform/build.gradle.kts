plugins {
    id("studio.android.library")
}

android {
    namespace = "studio.platform"
    defaultConfig.testInstrumentationRunner = "android.test.InstrumentationTestRunner"
    sourceSets["test"].kotlin.srcDir("src/sharedTest/kotlin")
    sourceSets["androidTest"].kotlin.srcDir("src/sharedTest/kotlin")
    useLibrary("android.test.base", false)
    useLibrary("android.test.runner", false)
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":engine"))
    testImplementation(libs.robolectric)
}

val testVm = javaToolchains.launcherFor {
    languageVersion.set(JavaLanguageVersion.of(libs.versions.robolectricJvm.get().toInt()))
}

tasks.withType<Test>().configureEach {
    javaLauncher.set(testVm)
    systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
}
