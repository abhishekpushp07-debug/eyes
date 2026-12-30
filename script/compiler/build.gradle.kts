plugins {
    id("studio.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    implementation(project(":kernel"))
    api(project(":script:model"))
    implementation(libs.tomlj)
    implementation(libs.serialization.json)
}

tasks.withType<Test>().configureEach {
    inputs.file(rootProject.file("docs/dsl-diagnostics.md"))
    inputs.file(rootProject.file("docs/bindings.md"))
    inputs.file(rootProject.file("tools/book3/make_big.py"))
    inputs.file(rootProject.file("tools/book3/make_p58.py"))
    inputs.dir(rootProject.file("docs/bindings"))
    // AbilitiesTest holds the list of what the phone can do against what its wiring makes.
    inputs.files(
        rootProject.fileTree("app/src/main/kotlin/studio/app") { include("PluginWiring.kt", "book3/*Wiring.kt") },
    )
    inputs.dir(layout.projectDirectory.dir("src/test/fixtures"))
    inputs.files(
        rootProject.fileTree("titles") {
            include("*/seasons/s*/SHA256SUMS", "**/seasons/s*/e*.txt", "**/seasons/s*/e*.story")
            include("**/*.toml", "_fixtures/golden/**/*.json", "_fixtures/golden/**/*.tsv")
            // A practice title is read whole: its pictures, clips and places too.
            include(
                "_fixtures/bad/*.story",
                "_fixtures/mini/COVERAGE.md",
                "_fixtures/*/assets/**",
                "_fixtures/*/book/**",
            )
            exclude("**/builders/**")
        },
    )
}

tasks.register<JavaExec>("loadedTitleFixture") {
    val names = rootProject.file("script/model/src/test/fixtures/catalog-ids.txt")
    val title = rootProject.file("titles/${names.readLines().first()}")
    val dest = layout.buildDirectory.file("fixtures/loaded-title.json")
    inputs.file(names)
    inputs.files(fileTree(title) { include("title.toml", "cast.toml", "seasons/*/e*.txt", "seasons/*/e*.bind.toml") })
    outputs.file(dest)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("studio.script.compiler.LoadedTitleFixtureKt")
    args(title.absolutePath, dest.get().asFile.absolutePath)
}

tasks.register<JavaExec>("benchmarkFrontEnd") {
    group = "verification"
    description = "Measure fresh reads, parsing and resolution for the six reference episodes."
    val report = rootProject.layout.buildDirectory.file("reports/front-end.txt")
    inputs.files(
        rootProject.fileTree("titles") {
            include("*/title.toml", "*/cast.toml", "*/rules.toml", "*/seasons/s*/e*.txt", "*/seasons/s*/e*.story")
            exclude("**/builders/**")
        },
    )
    outputs.file(report)
    outputs.upToDateWhen { false }
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("studio.script.compiler.benchmark.FrontEndBenchmarkKt")
    maxHeapSize = "256m"
    args(report.get().asFile.absolutePath)
}

val generatePrivateRules by tasks.registering(Exec::class) {
    val tool = file("src/test/python/private_rules.py")
    val reference = rootProject.file("tools/reference/ref_check.py")
    val destination = layout.buildDirectory.dir("private-rules")
    val python = if (System.getProperty("os.name").startsWith("Windows")) "python" else "python3"
    inputs.files(tool, reference)
    outputs.dir(destination)
    commandLine(python, "-I", tool.absolutePath, reference.absolutePath, destination.get().asFile.absolutePath)
}

tasks.withType<Test>().configureEach {
    inputs.files(generatePrivateRules)
}

tasks.withType<Test>().configureEach {
    inputs.file(layout.projectDirectory.file("src/test/fixtures/lower-first60.tsv"))
    inputs.file(rootProject.file("titles/_fixtures/golden/tareekh/check-output.txt"))
}

tasks.register<JavaExec>("benchmarkChecks") {
    group = "verification"
    description = "Measure fresh reads and checks for the six reference episodes."
    val report = rootProject.layout.buildDirectory.file("reports/checked-season.txt")
    inputs.files(
        rootProject.fileTree("titles") {
            include("*/title.toml", "*/cast.toml", "*/rules.toml", "*/seasons/s*/e*.txt", "*/seasons/s*/e*.story")
            exclude("**/builders/**")
        },
    )
    inputs.files(generatePrivateRules)
    outputs.file(report)
    outputs.upToDateWhen { false }
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("studio.script.compiler.benchmark.CheckedSeasonBenchmarkKt")
    maxHeapSize = "256m"
    args(report.get().asFile.absolutePath)
}

tasks.register<JavaExec>("engineTraceFixture") {
    val names = rootProject.file("script/model/src/test/fixtures/catalog-ids.txt")
    val title = rootProject.file("titles/" + names.readLines().first())
    val dest = layout.buildDirectory.dir("fixtures/engine-level-zero")
    inputs.file(names)
    inputs.files(
        fileTree(title) {
            include("*.toml", "seasons/*/*.txt", "seasons/*/*.story", "seasons/*/*.bind.toml")
            exclude("**/builders/**")
        },
    )
    outputs.dir(dest)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("studio.script.compiler.EngineSourceMapKt")
    args(title.absolutePath, dest.get().asFile.absolutePath)
}

tasks.register<JavaExec>("cartFixture") {
    description = "Write the fixture of Phase 69 as two compiled titles, before and after its second look."
    val dest = layout.buildDirectory.dir("fixtures/cart")
    inputs.files(rootProject.fileTree("titles/_fixtures/p69"))
    outputs.dir(dest)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("studio.script.compiler.CartTitleKt")
    args(dest.get().asFile.absolutePath)
}

tasks.register<JavaExec>("inspectGlb") {
    description = "Report binary glTF mesh, surface, node and extension metadata."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("studio.script.compiler.assets.GlbInspectorKt")
    args(providers.gradleProperty("modelFile").orElse("").get())
}

tasks.withType<Test>().configureEach {
    inputs.files(rootProject.fileTree("titles/_fixtures/box") { include("*.glb", "*.webp") })
    inputs.files(rootProject.fileTree("titles/_fixtures/p68"), rootProject.file("tools/place/budget.json"))
    inputs.files(rootProject.fileTree("titles/_fixtures/p69"))
}

tasks.register<JavaExec>("sliceFacts") {
    description = "Measure binding coverage and the compiled episode inventory for sliceCheck."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("studio.script.compiler.SliceFacts")
    val report = rootProject.layout.buildDirectory.file("reports/slice/episodes.json")
    args(report.get().asFile.absolutePath)
    outputs.file(report)
    // Include changes to optional title files without treating unrelated generated reports as inputs.
    inputs.files(
        rootProject.fileTree("titles/tareekh") {
            exclude("builders/**")
        },
    )
}
