plugins {
    id("studio.kotlin.jvm")
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":script:model"))
    implementation(libs.tomlj)
    implementation(libs.serialization.json)
}

tasks.withType<Test>().configureEach {
    inputs.files(
        rootProject.fileTree("titles") {
            include("*/seasons/s*/SHA256SUMS", "**/seasons/s*/e*.txt", "**/seasons/s*/e*.story")
            include("**/*.toml", "_fixtures/golden/**/*.json", "_fixtures/golden/**/*.tsv")
            exclude("**/builders/**")
        },
    )
}
