plugins {
    id("studio.android.library")
}

val testPackAssets = rootProject.layout.projectDirectory.dir("script/cli/build/generated/testPackAssets")

// Both unit-test asset merging and lint read the generated title directory.
tasks
    .matching {
        (it.name.startsWith("merge") && it.name.endsWith("UnitTestAssets")) ||
            it.name.endsWith("UnitTestLintModel") ||
            (it.name.startsWith("lintAnalyze") && it.name.endsWith("UnitTest"))
    }.configureEach {
        dependsOn(":script:cli:preparePackTestAssets")
    }

android {
    namespace = "studio.platform"
    defaultConfig.testInstrumentationRunner = "android.test.InstrumentationTestRunner"
    sourceSets["test"].kotlin.directories.add("src/sharedTest/kotlin")
    sourceSets["androidTest"].kotlin.directories.add("src/sharedTest/kotlin")
    useLibrary("android.test.base", false)
    useLibrary("android.test.runner", false)
    sourceSets
        .getByName("test")
        .assets.directories
        .add(testPackAssets.asFile.absolutePath)
}

val roboJvm =
    libs.versions.robolectricJvm
        .get()
        .toInt()
val roboLauncher = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(roboJvm)) }
tasks.withType<Test>().configureEach {
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
    inputs.dir("src/test/fixtures")
    javaLauncher.set(roboLauncher)
    systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":engine"))
    implementation(libs.coroutines.core)
    testImplementation(libs.robolectric)
}
