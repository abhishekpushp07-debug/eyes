plugins {
    id("studio.kotlin.jvm")
    application
}

dependencies {
    implementation(project(":script:compiler"))
}

application {
    mainClass.set("studio.script.cli.MainKt")
    applicationName = "studioc"
}

tasks.named<JavaExec>("run") {
    workingDir(rootProject.projectDir)
}

tasks.withType<Test>().configureEach {
    inputs.files(
        rootProject.fileTree("titles") {
            include("_fixtures/mini/**", "_template/**")
            exclude("**/builders/**")
        },
    )
}
