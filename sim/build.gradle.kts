plugins {
    id("studio.kotlin.jvm")
}

dependencies {
    implementation(project(":engine"))
    implementation(libs.coroutines.core)
    implementation(project(":script:compiler"))
}

// Development IR tests depend on local writer inputs. Only file fingerprints enter the test cache key.
tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.dir(layout.projectDirectory.dir("src/test/golden"))
    inputs.file(layout.projectDirectory.file("expected-hash.txt"))
    inputs.file(rootProject.file("titles/_fixtures/mini/COVERAGE.md"))
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
    inputs
        .files(
            rootProject.fileTree("titles") {
                include(
                    "*/title.toml",
                    "*/cast.toml",
                    "*/rules.toml",
                    "*/seasons/s*/e*.txt",
                    "*/seasons/s*/e*.bind.toml",
                )
                include(
                    "_fixtures/mini/*.toml",
                    "_fixtures/mini/seasons/s*/e*.story",
                    "_fixtures/mini/seasons/s*/e*.bind.toml",
                )
                exclude("**/builders/**")
            },
        ).withPathSensitivity(PathSensitivity.RELATIVE)
}
