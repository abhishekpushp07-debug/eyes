plugins {
    id("studio.kotlin.jvm")
}

tasks.withType<Test>().configureEach {
    inputs.file(rootProject.file("titles/_fixtures/valid-thread-id"))
    inputs.file(rootProject.file("titles/_fixtures/exprs.txt"))
    inputs.file(rootProject.file("titles/_fixtures/split-cases.jsonl"))
    inputs.files(rootProject.fileTree("titles") { include("*/seasons/s1/e*.txt") })
}
