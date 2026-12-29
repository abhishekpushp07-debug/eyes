import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("plugin.serialization") version "2.5.0" apply false
}

val repo = rootDir.resolve("../../..").canonicalFile
val out = repo.resolve("build/lane")
layout.buildDirectory.set(out.resolve("root"))

val edges =
    mapOf(
        ":script:model" to listOf("api :kernel"),
        ":script:compiler" to listOf("api :kernel", "api :script:model"),
        ":engine" to listOf("api :kernel", "api :script:model"),
        ":sim" to listOf("implementation :engine", "implementation :script:compiler"),
        ":script:cli" to listOf("implementation :script:compiler", "implementation :sim", "implementation :engine", "implementation :panel"),
        ":testkit" to listOf("api :kernel"),
        ":panel" to listOf("api :kernel", "api :script:model", "api :engine"),
    )
val libraries =
    mapOf(
        ":script:model" to listOf("api serialization-json"),
        ":script:compiler" to listOf("implementation tomlj", "implementation serialization-json"),
        ":engine" to listOf("api immutable", "api coroutines-core", "implementation serialization-json"),
        ":sim" to listOf("implementation coroutines-core"),
        ":script:cli" to listOf("implementation tomlj"),
        ":testkit" to
            listOf("api junit", "api kotlin-test", "api coroutines-test", "api turbine", "implementation serialization-json"),
        ":panel" to listOf("implementation serialization-json"),
    )
val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")

fun Project.kotlinModule() {
    pluginManager.apply("java-library")
    pluginManager.apply("org.jetbrains.kotlin.jvm")
    pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
    layout.buildDirectory.set(out.resolve(path.trim(':').replace(':', '-')))
    extensions.configure<KotlinJvmProjectExtension> {
        if (path != ":rules") explicitApi()
        compilerOptions {
            allWarningsAsErrors.set(path != ":rules")
            progressiveMode.set(true)
            jvmTarget.set(JvmTarget.JVM_17)
            freeCompilerArgs.addAll("-Xjsr305=strict", "-Xjdk-release=17")
        }
    }
    extensions.configure<JavaPluginExtension> { targetCompatibility = JavaVersion.VERSION_17 }
    edges[path].orEmpty().map { it.split(' ') }.forEach { (kind, other) -> dependencies.add(kind, project(other)) }
    libraries[path].orEmpty().map { it.split(' ') }.forEach { (kind, name) ->
        dependencies.add(kind, catalog.findLibrary(name).get())
    }
    if (path != ":testkit" && path != ":rules") dependencies.add("testImplementation", project(":testkit"))
    tasks.withType<Test>().configureEach {
        useJUnit()
        workingDir = projectDir
        testLogging {
            events("passed", "failed", "skipped")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}

subprojects { if (path != ":script") kotlinModule() }

project(":rules") {
    dependencies.add("compileOnly", "io.gitlab.arturbosch.detekt:detekt-api:1.23.8")
    extensions.configure<KotlinJvmProjectExtension> {
        sourceSets.getByName("main") {
            kotlin.srcDir(repo.resolve("build-logic/convention/src/main/kotlin"))
            kotlin.include("StudioRules.kt", "ComposableString.kt")
        }
    }
    extensions.configure<SourceSetContainer> {
        getByName("main").resources.srcDir(repo.resolve("build-logic/convention/src/main/resources"))
    }
}

project(":script:cli") {
    tasks.named<ProcessResources>("processResources") { from(repo.resolve("docs/dsl-diagnostics.md")) }
    tasks.named<ProcessResources>("processTestResources") {
        from(repo.resolve("script/compiler/src/test/fixtures/loose-example.txt"))
        from(repo.resolve("script/compiler/src/test/fixtures/loose-call.txt"))
    }
    val main = extensions.getByType<SourceSetContainer>().getByName("main").runtimeClasspath
    // -Pargs="seal mini --out ..." : the same command line the app's build uses.
    tasks.register<JavaExec>("studioc") {
        workingDir(repo)
        classpath = main
        mainClass.set("studio.script.cli.MainKt")
        args(providers.gradleProperty("args").orElse("").get().split(' ').filter(String::isNotBlank))
    }
    val titles = (providers.gradleProperty("titles").orNull ?: "mini").split(',')
    for ((mode, name) in listOf("titles" to "compileTitles", "releaseTitles" to "compileReleaseTitles")) {
        val runs =
            titles.map { id ->
                tasks.register<JavaExec>("${name}_$id") {
                    workingDir(repo)
                    classpath = main
                    mainClass.set("studio.script.cli.MainKt")
                    args("compile", id, "--out", repo.resolve("build/$mode").absolutePath)
                    if (mode != "titles") args("--release", "--strict")
                }
            }
        tasks.register(name) { dependsOn(runs) }
    }
}

val changed = providers.gradleProperty("lint").orElse("")
fun lint(name: String, tool: String, main: String, build: JavaExec.(List<String>) -> Unit) =
    tasks.register<JavaExec>(name) {
        classpath = configurations.detachedConfiguration(dependencies.create(tool))
        mainClass.set(main)
        workingDir(repo)
        build(changed.get().split(',').filter(String::isNotBlank))
        jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
    }

lint("ktlint", "com.pinterest.ktlint:ktlint-cli:1.8.0:all@jar", "com.pinterest.ktlint.Main") {
    if (providers.gradleProperty("format").isPresent) args("--format")
    args(it)
}
lint("detekt", "io.gitlab.arturbosch.detekt:detekt-cli:1.23.8:all@jar", "io.gitlab.arturbosch.detekt.cli.Main") { files ->
    val rules = project(":rules").tasks.named<Jar>("jar")
    dependsOn(rules)
    args("--config", "config/detekt/detekt.yml", "--jvm-target", "17", "--plugins", rules.get().archiveFile.get().asFile.path)
    args("--input", files.joinToString(","))
}
