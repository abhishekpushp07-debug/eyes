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

// `./gradlew :desk:run --args="mini 1"` compiles the title from its folder itself.
tasks.named<JavaExec>("run") {
    workingDir(rootProject.projectDir)
}

tasks.withType<Test>().configureEach {
    inputs.files(rootProject.fileTree("titles/_fixtures/mini")).withPathSensitivity(PathSensitivity.RELATIVE)
}
