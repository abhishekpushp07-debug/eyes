plugins {
    id("studio.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    api(project(":kernel"))
    api(project(":script:model"))
    api(libs.immutable)
    api(libs.coroutines.core)
    implementation(libs.serialization.json)
}

tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
}

tasks.withType<Test>().configureEach {
    dependsOn(":script:compiler:engineTraceFixture", ":script:compiler:cartFixture")
    inputs.dir(rootProject.file("script/compiler/build/fixtures/engine-level-zero"))
    inputs.dir(rootProject.file("script/compiler/build/fixtures/cart"))
    inputs.file(rootProject.file("titles/_fixtures/branches.tsv"))
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
    inputs.file(rootProject.file("docs/book1/pacing-tune.md"))
    inputs.files(rootProject.fileTree("titles/_fixtures/golden") { include("**/*-first-right.tsv") })
}

tasks.withType<Test>().configureEach {
    mustRunAfter("apiDump")
    inputs.file(layout.projectDirectory.file("api/engine.api"))
    inputs.file(rootProject.file("docs/engine-api.md"))
    inputs.file(rootProject.file("docs/decisions/ADR-0006-engine-api-v1.md"))
}
