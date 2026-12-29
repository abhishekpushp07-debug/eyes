plugins {
    id("studio.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    api(project(":kernel"))
    api(project(":script:model"))
    api(project(":engine"))
    implementation(libs.serialization.json)
}

// The practice title that the tests play, compiled first.
tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
}
