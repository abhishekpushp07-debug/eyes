import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

buildscript {
    repositories { mavenCentral() }
    dependencies {
        val v = Regex("(?m)^kotlin = \"(.+)\"").find(file("../../gradle/libs.versions.toml").readText())!!.groupValues[1]
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:$v")
        classpath("org.jetbrains.kotlin:kotlin-serialization:$v")
    }
}

val repo = projectDir.resolve("../..").canonicalFile
val cat = extensions.getByType<VersionCatalogsExtension>().named("libs")
fun lib(name: String) = cat.findLibrary(name).get()
val serial = setOf(":script:model", ":engine")
val needs = mapOf(
    ":kernel" to emptyList<Any>(),
    ":testkit" to listOf(":kernel", "junit", "kotlin-test", "coroutines-test", "turbine", "serialization-json"),
    ":script:model" to listOf(":kernel", "serialization-json"),
    ":script:compiler" to listOf(":kernel", ":script:model", "tomlj", "serialization-json"),
    ":engine" to listOf(":kernel", ":script:model", "immutable", "coroutines-core", "serialization-json"),
    ":sim" to listOf(":engine", ":script:compiler", "coroutines-core"),
    ":script:cli" to listOf(":script:compiler", ":sim", ":engine", "tomlj"),
)

for ((path, wants) in needs) project(path) {
    apply(plugin = "java-library")
    apply(plugin = "org.jetbrains.kotlin.jvm")
    if (path in serial) apply(plugin = "org.jetbrains.kotlin.plugin.serialization")
    layout.buildDirectory.set(repo.resolve("build/pure/out/" + path.drop(1).replace(':', '-')))
    dependencies {
        for (want in wants) add("api", if (want.toString().startsWith(":")) project(want.toString()) else lib(want.toString()))
        if (path != ":testkit") add("testImplementation", project(":testkit"))
    }
    extensions.configure<JavaPluginExtension> { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    extensions.configure<KotlinJvmProjectExtension> {
        explicitApi()
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            allWarningsAsErrors.set(true)
            progressiveMode.set(true)
            freeCompilerArgs.add("-Xjsr305=strict")
        }
    }
    tasks.withType<Test>().configureEach {
        useJUnit()
        workingDir = projectDir
        maxHeapSize = "2g"
        inputs.files(repo.resolve("titles"))
        testLogging { events("failed"); exceptionFormat = TestExceptionFormat.FULL }
        val name = path
        addTestListener(object : TestListener {
            override fun beforeSuite(s: TestDescriptor) = Unit
            override fun beforeTest(t: TestDescriptor) = Unit
            override fun afterTest(t: TestDescriptor, r: TestResult) = Unit
            override fun afterSuite(s: TestDescriptor, r: TestResult) {
                if (s.parent == null) logger.lifecycle("PURE ${r.testCount} tests $name ${r.failedTestCount} failed ${r.skippedTestCount} skipped")
            }
        })
    }
}

// Packs of every title and the two compiler fixtures, exactly where the tests of the real build look for them.
val shown = Regex("""(?m)^id\s*=\s*"([^"]+)"""")
val folders = (repo.resolve("titles").listFiles()!! + repo.resolve("titles/_fixtures").listFiles()!!)
    .filter { it.resolve("title.toml").isFile && it.name != "_template" }.sortedBy { it.name }
fun runs(name: String, module: String, tests: Boolean, main: String, out: Any, vararg words: String, more: JavaExec.() -> Unit = {}) =
    tasks.register<JavaExec>(name) {
        val owner = project(module)
        val set = if (tests) "test" else "main"
        dependsOn(owner.tasks.named(if (tests) "testClasses" else "classes"))
        workingDir = repo
        maxHeapSize = "512m"
        classpath = owner.extensions.getByType<SourceSetContainer>()[set].runtimeClasspath
        mainClass.set(main)
        args(*words)
        inputs.files(fileTree(repo.resolve("titles")) { exclude("**/builders/**") })
        outputs.dir(out)
        more()
    }
val packs = folders.map { folder ->
    val id = shown.find(folder.resolve("title.toml").readText())!!.groupValues[1]
    val out = repo.resolve("build/titles/$id")
    runs("compile-$id", ":script:cli", false, "studio.script.cli.MainKt", out, "compile", folder.relativeTo(repo).path, "--out", out.parent)
}
val titles = tasks.register("titles") { dependsOn(packs) }
val first = repo.resolve("script/model/src/test/fixtures/catalog-ids.txt").readLines().first()
val loaded = repo.resolve("script/compiler/build/fixtures")
val loadedTitle = runs("loadedTitle", ":script:compiler", true, "studio.script.compiler.LoadedTitleFixtureKt", loaded.resolve("loaded"),
    repo.resolve("titles/$first").path, loaded.resolve("loaded-title.json").path) { doFirst { loaded.mkdirs() } }
val traces = runs("traces", ":script:compiler", true, "studio.script.compiler.EngineSourceMapKt", loaded.resolve("engine-level-zero"),
    repo.resolve("titles/$first").path, loaded.resolve("engine-level-zero").path)
val rules = tasks.register<Exec>("rules") {
    val out = repo.resolve("script/compiler/build/private-rules")
    val tool = repo.resolve("script/compiler/src/test/python/private_rules.py")
    val reference = repo.resolve("tools/reference/ref_check.py")
    inputs.files(tool, reference)
    outputs.dir(out)
    commandLine("python3", "-I", tool.path, reference.path, out.path)
}
project(":script:compiler").tasks.withType<Test>().configureEach { dependsOn(rules) }
for (path in listOf(":engine", ":sim", ":script:cli")) project(path).tasks.withType<Test>().configureEach { dependsOn(titles, traces) }
project(":script:model").tasks.withType<Test>().configureEach {
    dependsOn(loadedTitle)
    systemProperty("studio.loadedTitle", loaded.resolve("loaded-title.json").path)
    systemProperty("studio.titleGolden", "$first.title.json")
}

// The formatter of the gate, on the sources named by -Pfiles=a,b (all pure sources when absent).
val tool = configurations.create("tool")
dependencies { tool("com.pinterest.ktlint:ktlint-cli:" + cat.findVersion("ktlint").get().requiredVersion + ":all") }
tasks.register<JavaExec>("lint") {
    workingDir = repo
    classpath = tool
    mainClass.set("com.pinterest.ktlint.Main")
    args("--editorconfig=" + repo.resolve(".editorconfig"))
    if (hasProperty("fix")) args("-F")
    args((findProperty("files")?.toString() ?: "kernel/src/**/*.kt,script/**/src/**/*.kt,engine/src/**/*.kt,sim/src/**/*.kt").split(','))
}
