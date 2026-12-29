import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("plugin.serialization") version "2.5.0" apply false
    kotlin("plugin.compose") version "2.5.0" apply false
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
        ":script:cli" to
            listOf("implementation :script:compiler", "implementation :sim", "implementation :engine", "implementation :panel"),
        ":testkit" to listOf("api :kernel"),
        ":panel" to listOf("api :kernel", "api :script:model", "api :engine"),
        ":platform" to listOf("api :kernel", "api :engine"),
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
        ":platform" to listOf("implementation coroutines-core", "testImplementation robolectric"),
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

subprojects { if (path !in setOf(":script", ":stage", ":screens")) kotlinModule() }

// Android's own classes, from Maven Central. Compiled against them, tested with Robolectric. Not the Android build.
val android = "org.robolectric:android-all:17-robolectric-16653203"
project(":stage") {
    pluginManager.apply("java-library")
    layout.buildDirectory.set(out.resolve("stage"))
    tasks.withType<JavaCompile>().configureEach { options.release = 17 }
    dependencies.add("compileOnly", android)
}

/** `<manifest package="..."><application/></manifest>` in the binary form that Android's package reader wants. */
fun compiledManifest(name: String): ByteArray {
    fun chunk(size: Int, fill: java.nio.ByteBuffer.() -> Unit) =
        java.nio.ByteBuffer.allocate(size).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply(fill).array()
    val words = listOf("manifest", "package", name, "application")
    val text = words.map { word -> chunk(word.length * 2 + 4) { putShort(word.length.toShort()); word.forEach(::putChar); putShort(0) } }
    val textSize = (text.sumOf { it.size } + 3) / 4 * 4
    val start = 28 + words.size * 4
    val pool =
        chunk(start + textSize) {
            putInt(0x001C0001).putInt(start + textSize).putInt(words.size).putInt(0).putInt(0).putInt(start).putInt(0)
            text.runningFold(0) { at, word -> at + word.size }.dropLast(1).forEach(::putInt)
            text.forEach(::put)
        }
    fun open(word: Int, vararg attribute: Int) =
        chunk(36 + attribute.size * 4) {
            putInt(0x00100102).putInt(36 + attribute.size * 4).putInt(1).putInt(-1).putInt(-1).putInt(word)
            putInt(0x00140014).putShort((attribute.size / 5).toShort()).putShort(0).putInt(0)
            attribute.forEach(::putInt)
        }
    fun close(word: Int) = chunk(24) { putInt(0x00100103).putInt(24).putInt(1).putInt(-1).putInt(-1).putInt(word) }
    val body = pool + open(0, -1, 1, 2, 0x03000008, 2) + open(3) + close(3) + close(0)
    return chunk(8) { putInt(0x00080003).putInt(8 + body.size) } + body
}

project(":platform") {
    dependencies.add("compileOnly", android)
    dependencies.add("testImplementation", android)
    dependencies.add("testRuntimeOnly", project(":stage"))
    // What Android's plugin tells Robolectric: where the assets lie. `g.sh :script:cli:preparePackTestAssets` fills the folder.
    val apk =
        tasks.register<Zip>("stageApk") {
            from(repo.resolve("script/cli/build/generated/testPackAssets")) { into("assets") }
            val manifest = out.resolve("stage-manifest/AndroidManifest.xml")
            from(manifest)
            doFirst { manifest.apply { parentFile.mkdirs() }.writeBytes(compiledManifest("studio.platform.test")) }
            destinationDirectory.set(out.resolve("stage-apk"))
            archiveFileName.set("stage.apk")
        }
    val stage =
        tasks.register("stageConfig") {
            val folder = out.resolve("stage-config")
            dependsOn(apk)
            outputs.dir(folder)
            val packed = out.resolve("stage-apk/stage.apk").absolutePath
            doLast {
                val manifest = folder.resolve("AndroidManifest.xml").apply { writeText("<manifest package=\"studio.platform.test\"/>") }
                folder.resolve("com/android/tools").apply { mkdirs() }.resolve("test_config.properties").writeText(
                    "android_merged_manifest=${manifest.absolutePath}\nandroid_resource_apk=$packed\nandroid_custom_package=studio.platform.test\n",
                )
            }
        }
    dependencies.add("testRuntimeOnly", files(stage))
    configurations.all { exclude(group = "androidx.test"); exclude(group = "androidx.test.espresso") }
    extensions.configure<KotlinJvmProjectExtension> {
        explicitApi = org.jetbrains.kotlin.gradle.dsl.ExplicitApiMode.Strict
        sourceSets.getByName("test").kotlin.srcDir(projectDir.resolve("src/sharedTest/kotlin"))
    }
    tasks.withType<Test>().configureEach {
        systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
        inputs.files(apk)
        jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED", "--add-opens=java.base/java.util=ALL-UNNAMED")
    }
}

// The practice title that the tests play, compiled first.
project(":panel") { tasks.withType<Test>().configureEach { dependsOn(":script:cli:compileTitles") } }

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

// The panel's screens against Compose for desktop, to check their types and to look at them. See screens/README.md.
project(":screens") {
    pluginManager.apply("org.jetbrains.kotlin.jvm")
    pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
    layout.buildDirectory.set(out.resolve("screens"))
    extensions.configure<KotlinJvmProjectExtension> {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            freeCompilerArgs.addAll("-Xjdk-release=17")
        }
        sourceSets.getByName("main").kotlin.apply {
            srcDir(repo.resolve("ui/kit/src/main/kotlin"))
            srcDir(repo.resolve("ui/settings/src/main/kotlin"))
            include("stand/**", "studio/ui/kit/StudioTheme.kt", "studio/ui/kit/tokens/**", "studio/ui/kit/icons/**")
            for (part in listOf("Basics", "Buttons", "Pressable", "Overlay")) include("studio/ui/kit/components/$part.kt")
            include("studio/ui/settings/panel/**")
        }
        sourceSets.getByName("test").kotlin.apply {
            srcDir(repo.resolve("ui/settings/src/test/kotlin"))
            include("look/**", "studio/ui/settings/panel/**")
            exclude("**/*ShotsTest.kt", "**/PanelView.kt")
        }
    }
    extensions.configure<JavaPluginExtension> { targetCompatibility = JavaVersion.VERSION_17 }
    configurations.configureEach {
        exclude(group = "androidx.annotation")
        exclude(group = "androidx.lifecycle")
        exclude(group = "org.jetbrains.androidx.lifecycle")
        // The newest Compose that lies whole on Maven Central, and the collection library JetBrains built for it.
        resolutionStrategy.dependencySubstitution {
            substitute(module("androidx.collection:collection-jvm"))
                .using(module("org.jetbrains.compose.collection-internal:collection-desktop:1.6.0-beta02"))
            substitute(module("androidx.collection:collection"))
                .using(module("org.jetbrains.compose.collection-internal:collection-desktop:1.6.0-beta02"))
        }
    }
    val compose = "1.7.3"
    for (part in listOf("runtime:runtime", "ui:ui", "foundation:foundation", "animation:animation")) {
        dependencies.add("api", "org.jetbrains.compose.$part-desktop:$compose")
    }
    dependencies.add("api", project(":panel"))
    dependencies.add("testImplementation", project(":testkit"))
    dependencies.add("testImplementation", "org.jetbrains.compose.ui:ui-test-junit4-desktop:$compose")
    dependencies.add("testRuntimeOnly", "org.jetbrains.skiko:skiko-awt-runtime-linux-x64:0.8.18")
    tasks.withType<Test>().configureEach {
        useJUnit()
        workingDir = projectDir
        systemProperty("look.out", out.resolve("look").absolutePath)
        testLogging { events("passed", "failed", "skipped") }
    }
}
