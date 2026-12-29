import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `java-library`
    kotlin("jvm")
    kotlin("plugin.serialization")
}

val repo = rootDir.resolve("../../..").canonicalFile
layout.buildDirectory = repo.resolve("build/pure/" + path.trim(':').replace(':', '-'))

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
fun lib(name: String) = catalog.findLibrary(name).get()

dependencies {
    // The same edges as the real build files. A new edge there needs a line here.
    val edges = mapOf(
        ":script:model" to listOf(":kernel"),
        ":script:compiler" to listOf(":kernel", ":script:model"),
        ":engine" to listOf(":kernel", ":script:model"),
        ":testkit" to listOf(":kernel"),
        ":sim" to listOf(":engine", ":script:compiler"),
        ":script:cli" to listOf(":script:compiler", ":sim", ":engine"),
    )
    edges[path].orEmpty().forEach { "api"(project(it)) }
    if (path != ":kernel") "api"(lib("serialization.json"))
    if (path in setOf(":script:compiler", ":script:cli")) "api"(lib("tomlj"))
    if (path in setOf(":engine", ":sim")) { "api"(lib("immutable")); "api"(lib("coroutines.core")) }
    if (path == ":testkit") listOf("junit", "kotlin.test", "coroutines.test", "turbine").forEach { "api"(lib(it)) }
    if (path != ":testkit") "testImplementation"(project(":testkit"))
}

java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
kotlin {
    explicitApi()
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        allWarningsAsErrors = true
        progressiveMode = true
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xjdk-release=17")
    }
}
tasks.withType<Test>().configureEach {
    useJUnit()
    workingDir = projectDir
    testLogging { events("failed", "passed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}

// What the real build files prepare for their tests.
if (path == ":script:cli") {
    tasks.processResources { from(repo.resolve("docs/dsl-diagnostics.md")) }
    tasks.processTestResources { from(repo.resolve("script/compiler/src/test/fixtures")) { include("loose-*.txt") } }
}
if (path == ":script:compiler") {
    val title = repo.resolve("titles/" + repo.resolve("script/model/src/test/fixtures/catalog-ids.txt").readLines().first())
    fun fixture(name: String, main: String, dest: String) = tasks.register<JavaExec>(name) {
        val out = repo.resolve("script/compiler/build/fixtures/$dest")
        inputs.files(fileTree(title) { include("*.toml", "seasons/*/e*") })
        outputs.file(out)
        classpath = sourceSets["test"].runtimeClasspath
        workingDir = projectDir
        mainClass = "studio.script.compiler.$main"
        args(title.absolutePath, out.absolutePath)
    }
    fixture("loadedTitleFixture", "LoadedTitleFixtureKt", "loaded-title.json")
    tasks.register<Exec>("generatePrivateRules") {
        val tool = file("src/test/python/private_rules.py")
        commandLine("python3", "-I", tool.path, repo.resolve("tools/reference/ref_check.py").path, file("build/private-rules").path)
        inputs.file(tool)
        outputs.dir(file("build/private-rules"))
    }
    tasks.withType<Test>().configureEach { dependsOn("generatePrivateRules") }
    tasks.register<JavaExec>("engineTraceFixture") {
        val out = repo.resolve("script/compiler/build/fixtures/engine-level-zero")
        inputs.files(fileTree(title) { include("*.toml", "seasons/*/e*") })
        outputs.dir(out)
        classpath = sourceSets["test"].runtimeClasspath
        workingDir = projectDir
        mainClass = "studio.script.compiler.EngineSourceMapKt"
        args(title.absolutePath, out.absolutePath)
    }
}
if (path == ":script:model") {
    tasks.withType<Test>().configureEach {
        dependsOn(":script:compiler:loadedTitleFixture")
        val names = file("src/test/fixtures/catalog-ids.txt")
        systemProperty("studio.loadedTitle", repo.resolve("script/compiler/build/fixtures/loaded-title.json").path)
        systemProperty("studio.titleGolden", names.readLines().first() + ".title.json")
    }
}
if (path in setOf(":engine", ":sim")) {
    tasks.withType<Test>().configureEach {
        dependsOn(":titles", ":script:compiler:engineTraceFixture")
        inputs.dir(repo.resolve("build/titles"))
    }
}
if (path == ":sim") tasks.withType<Test>().configureEach { exclude("studio/sim/FinalCampaignTest.class") }
