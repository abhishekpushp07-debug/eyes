plugins {
    id("studio.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    api(project(":kernel"))
    api(project(":script:model"))
    api(libs.immutable)
    implementation(libs.coroutines.core)
    implementation(libs.serialization.json)
}

tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
}
