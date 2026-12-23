plugins {
    id("studio.kotlin.jvm")
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":script:model"))
}

tasks.withType<Test>().configureEach {
    inputs.files(
        rootProject.fileTree("titles") {
            include("*/seasons/s*/SHA256SUMS", "*/seasons/s*/e*.txt")
        },
    )
}
