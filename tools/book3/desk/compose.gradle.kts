// One script for every Compose module: its real source folder, compiled against Compose for the desktop.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
}

val desk = rootDir.resolve("tools/book3/desk")
val part = path.trim(':').replace(':', '-')
layout.buildDirectory = rootDir.resolve("build/desk/$part")
apply(from = desk.resolve("compose-deps.gradle.kts"))

/** What stands on Android's own keyboard, shader or window. A twin with the same names in twins/ takes its place where others call it. */
val left = mapOf(
    ":ui:phone" to listOf("**/shell/ImeSupport.kt"),
    ":surfaces" to listOf("**/bench/Silence.kt"),
    ":render:fx" to listOf("**/watch/WindowFrames.kt", "**/rate/**", "**/fault/**", "**/depth/Parallax.kt", "**/relief/Relief.kt", "**/grade/TensionGrade.kt", "**/FxRegistry.kt", "**/FxLocal.kt"),
)

val uses = mapOf(
    ":ui:phone" to listOf(":ui:kit", ":engine"),
    ":surfaces" to listOf(":ui:kit", ":ui:phone", ":engine", ":render:fx"),
    ":render:fx" to listOf(":ui:kit"),
    ":apps:files" to listOf(":ui:kit", ":ui:phone", ":engine", ":render:fx"),
)

dependencies {
    "api"(project(":kernel"))
    "api"(project(":script:model"))
    "implementation"(project(":stub"))
    "implementation"(libs.immutable)
    "implementation"(libs.serialization.json)
    for (name in uses[path] ?: listOf(":ui:kit", ":ui:phone", ":engine").takeIf { path.startsWith(":apps") }.orEmpty()) "implementation"(project(name))
    "testImplementation"(project(":testkit"))
    "testImplementation"(project(":bench"))
    if (path == ":surfaces") for (name in listOf(":apps:files", ":apps:ledger")) "testImplementation"(project(name))
}

kotlin {
    jvmToolchain(17)
    explicitApi()
    compilerOptions {
        // What was experimental in this older Compose is settled in ours.
        optIn.addAll("androidx.compose.foundation.ExperimentalFoundationApi", "androidx.compose.ui.ExperimentalComposeUiApi")
        allWarningsAsErrors = !providers.gradleProperty("loose").isPresent
    }
}
composeCompiler { stabilityConfigurationFiles.add(layout.projectDirectory.file("$rootDir/config/compose_stability.conf")) }

/** Words that a helper on Android's side happens to share with half of the code. */
val namesakes = setOf("label", "ring", "fx")

/** How a file would be named by another one: a type by its name, a function by its call. Values are too often namesakes. */
fun declared(text: String): Set<String> =
    Regex("^(?:(?:internal|public|data|abstract|open|sealed|enum|value|inline|suspend) )*(class|object|interface|fun interface|fun|val)(?: <[^>]+>)? (?:([A-Z][\\w.<>?]*)\\.)?(\\w+)", RegexOption.MULTILINE)
        .findAll(text).map { it.destructured }.map { (kind, on, name) ->
            when {
                name in namesakes || kind == "val" && on.isEmpty() -> null
                kind == "fun" && on.isEmpty() -> "(?<![.\\w])$name(?= ?[({])"
                else -> "\\b$name\\b"
            }
        }.filterNotNull().toSet()

/** Every test but those that need Android's own test machine, and those that lean on such a file or on one that is left out. */
fun pureTests(folder: File, missing: Set<String>, twins: Set<String>): (File) -> Boolean {
    val android = Regex("import (studio\\.apps\\.(chat|evidence)|org\\.robolectric\\.(?!RobolectricTestRunner|annotation)|com\\.github|androidx\\.test|android\\.(view\\.(?!accessibility)|widget|os\\.Bundle|graphics\\.(Rect|Insets)|accessibilityservice)|androidx\\.activity\\.(?!compose\\.BackHandler)|studio\\.ui\\.testkit\\.(?!Shot|captureHardware|matrix|frame))")
    val texts = folder.walk().filter { it.extension == "kt" }.associateWith { it.readText() }
    val gone = texts.filterValues(android::containsMatchIn).keys.toMutableSet()
    do {
        val names = (gone.flatMap { declared(texts.getValue(it)) } + missing - twins).toSet().ifEmpty { return { true } }
        val uses = Regex(names.joinToString("|"))
        val more = texts.filter { (file, text) -> file !in gone && uses.containsMatchIn(text) }.keys
        gone += more
    } while (more.isNotEmpty())
    return { it !in gone }
}

fun twins(of: String): Set<String> = fileTree(desk.resolve("twins/$of")).flatMap { declared(it.readText()) }.toSet()

val twins = twins(part)
val missing = left[path]?.let { names -> fileTree("src/main/kotlin") { include(names) }.flatMap { declared(it.readText()) } }.orEmpty().toSet() - twins

sourceSets {
    main {
        kotlin.exclude(left[path].orEmpty())
        kotlin.srcDir(desk.resolve("twins/$part"))
    }
    test {
        val pure = pureTests(file("src/test/kotlin"), missing, twins("$part-test"))
        val own = projectDir
        kotlin.exclude { !it.isDirectory && it.file.startsWith(own) && !pure(it.file) }
        // A twin of a helper, and play with fingers, which only this bench can do without a phone.
        kotlin.srcDir(desk.resolve("twins/$part-test"))
        kotlin.srcDir(desk.resolve("play/$part"))
    }
}

// Two pixels a dp show hairlines and letters as an eye sees them; -Pdensity=1 gives the size of the goldens.
tasks.test {
    dependsOn(":bench:typefaces", ":compileTitles")
    if (project.path == ":surfaces") dependsOn(":script:compiler:engineTraceFixture")
    classpath = files(rootDir.resolve("build/desk/bench/classes/kotlin/main")) + classpath
    environment("FONTCONFIG_FILE", rootDir.resolve("build/desk/bench/fonts/fonts.conf").path)
    systemProperty("java.awt.headless", true)
    systemProperty("desk.shots", rootDir.resolve("build/desk/shots/$part").path)
    systemProperty("desk.density", providers.gradleProperty("density").getOrElse("2"))
    outputs.dir(rootDir.resolve("build/desk/shots/$part"))
}
