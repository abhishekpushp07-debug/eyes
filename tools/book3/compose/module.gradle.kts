plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose") apply false
}

val compose: String by rootProject.extra
val ui = path !in listOf(":kernel", ":script:model", ":engine")

kotlin {
    jvmToolchain(libs.versions.jvm.get().toInt())
    explicitApi()
    compilerOptions.progressiveMode = true
}

dependencies {
    if (path != ":kernel") "api"(project(":kernel"))
    when (path) {
        ":script:model" -> "api"(libs.serialization.json)
        ":engine" -> listOf(project(":script:model"), libs.immutable, libs.coroutines.core).forEach { "api"(it) }
        ":ui:kit" -> "api"(project(":script:model"))
        ":ui:phone" -> listOf(project(":ui:kit"), project(":engine")).forEach { "api"(it) }
        ":ui:testkit" -> {
            "api"(project(":ui:kit"))
            "api"(libs.coroutines.test)
            "runtimeOnly"("org.jetbrains.skiko:skiko-awt-runtime-linux-x64:0.9.4.2")
        }
        ":media:video" -> listOf(project(":script:model"), libs.coroutines.core).forEach { "api"(it) }
        ":surfaces" -> listOf(project(":ui:phone"), project(":media:video")).forEach { "api"(it) }
        ":apps:files", ":apps:photos" -> "api"(project(":ui:phone"))
    }
}

if (ui) {
    apply(plugin = "org.jetbrains.kotlin.plugin.compose")
    dependencies {
        "api"(project(":stand"))
        "testImplementation"(libs.kotlin.test)
    }
    // Files that need a phone: a file of the same path in instead/ takes its place, one named in without.txt has none, nor has any in a folder/ named there.
    val instead = rootDir.resolve("instead/" + path.trim(':').replace(':', '/'))
    val names = { name: String -> rootDir.resolve(name).readLines().filter { it.startsWith("$path ") }.map { it.split(' ')[1] } }
    val without = names("without.txt")
    kotlin.sourceSets.main {
        kotlin.srcDir(instead)
        kotlin.exclude { file ->
            !file.file.startsWith(instead) && (without.any { file.path == it || (it.endsWith('/') && file.path.startsWith(it)) } || instead.resolve(file.path).isFile)
        }
    }
    if (path != ":ui:testkit") dependencies { listOf(project(":ui:testkit"), libs.kotlin.test).forEach { "testImplementation"(it) } }
    val tests = names("tests.txt")
    val desk = rootDir.resolve("tests/" + path.trim(':').replace(':', '/'))
    kotlin.sourceSets.test {
        kotlin.srcDir(desk)
        kotlin.srcDir("src/testDebug/kotlin")
        kotlin.include { it.isDirectory || it.file.startsWith(desk) || it.path in tests }
    }
    val fonts = rootProject.tasks.named("fonts")
    tasks.withType<Test>().configureEach {
        dependsOn(fonts)
        useJUnit()
        maxParallelForks = 3  // One class after the other leaves three of four processors idle.
        workingDir = projectDir
        environment("FONTCONFIG_FILE", rootDir.resolve("build/fonts/fonts.conf"))
        systemProperty("java.awt.headless", true)
        systemProperty("studio.look.out", providers.gradleProperty("out").getOrElse(rootDir.resolve("build/pictures").path))
        systemProperty("studio.look.density", providers.gradleProperty("density").getOrElse("2"))
        testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        outputs.upToDateWhen { false }
    }
}
