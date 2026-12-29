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

// Packs of every title, where the engine and simulator tests look for them.
tasks.register<JavaExec>("titles") {
    val cli = project(":script:cli")
    dependsOn(cli.tasks.named("classes"))
    workingDir = repo
    classpath = cli.extensions.getByType<SourceSetContainer>()["main"].runtimeClasspath
    mainClass.set("studio.script.cli.MainKt")
    args((findProperty("args") ?: "help").toString().split(' '))
}

// The formatter of the gate, on the sources named by -Pfiles=a,b (all pure sources when absent).
val tool by configurations.creating
dependencies { tool("com.pinterest.ktlint:ktlint-cli:" + cat.findVersion("ktlint").get().requiredVersion + ":all") }
tasks.register<JavaExec>("lint") {
    workingDir = repo
    classpath = tool
    mainClass.set("com.pinterest.ktlint.Main")
    args("--editorconfig=" + repo.resolve(".editorconfig"))
    if (hasProperty("fix")) args("-F")
    args((findProperty("files")?.toString() ?: "kernel/src/**/*.kt,script/**/src/**/*.kt,engine/src/**/*.kt,sim/src/**/*.kt").split(','))
}
