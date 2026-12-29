plugins {
    id("studio.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
    application
}

dependencies {
    implementation(project(":engine"))
    implementation(project(":script:compiler"))
    implementation(project(":sim"))
}

application {
    mainClass.set("studio.desk.MainKt")
    applicationName = "desk"
}

// `./gradlew :desk:run --args="mini 1"` plays what the compiler last wrote, so the titles are compiled first.
tasks.named<JavaExec>("run") {
    dependsOn(":compileTitles")
    workingDir(rootProject.projectDir)
}

tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.files(rootProject.fileTree("titles/_fixtures/mini")).withPathSensitivity(PathSensitivity.RELATIVE)
}
