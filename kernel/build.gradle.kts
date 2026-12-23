plugins {
    id("studio.kotlin.jvm")
}

tasks.withType<Test>().configureEach {
    inputs.file(rootProject.file("titles/_fixtures/valid-thread-id"))
    inputs.file(file("src/test/fixtures/display-slugs.tsv"))
    inputs.file(file("src/test/fixtures/fold-name"))
    inputs.file(rootProject.file("titles/_fixtures/exprs.txt"))
    inputs.file(rootProject.file("titles/_fixtures/split-cases.jsonl"))
    inputs.files(rootProject.fileTree("titles") { include("*/seasons/s1/e*.txt") })
}

// These are compile-time annotations only. Keep them available to Kotlin compilation.
configurations.runtimeClasspath {
    exclude(group = "org.jetbrains", module = "annotations")
}

val checkKernelRuntime = tasks.register("checkKernelRuntime") {
    val coordinates =
        configurations.runtimeClasspath.get().incoming.artifacts.resolvedArtifacts.map { artifacts ->
            artifacts.map { artifact ->
                val id = artifact.id.componentIdentifier
                if (id is org.gradle.api.artifacts.component.ModuleComponentIdentifier) {
                    "${id.group}:${id.module}"
                } else {
                    id.displayName
                }
            }.sorted()
        }
    inputs.property("runtimeLibraries", coordinates)
    doLast {
        check(coordinates.get() == listOf("org.jetbrains.kotlin:kotlin-stdlib")) {
            "Kernel runtime must contain only the Kotlin standard library. Found ${coordinates.get()}"
        }
    }
}
rootProject.tasks.named("checkModuleGraph") { dependsOn(checkKernelRuntime) }

tasks.register<JavaExec>("benchmarkFold") {
    group = "verification"
    description = "Measure six full episodes outside coverage instrumentation."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("studio.kernel.FoldBudgetKt")
    providers.gradleProperty("foldSeason").orNull?.let { args(rootProject.file(it).absolutePath) }
}
