plugins {
    id("studio.kotlin.jvm")
    application
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":script:model"))
    implementation(project(":script:compiler"))
}

application {
    mainClass.set("studio.script.cli.MainKt")
    applicationName = "studioc"
}

tasks.named<JavaExec>("run") {
    workingDir(rootProject.projectDir)
}
