
dependencies {
    testImplementation(libs.robolectric)
    testImplementation(project(":testkit"))
}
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
