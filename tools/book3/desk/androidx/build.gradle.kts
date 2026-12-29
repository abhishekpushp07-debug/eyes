import java.util.zip.ZipFile

// androidx.collection, annotation, lifecycle and savedstate for the JVM live only on Google's Maven. JetBrains publishes the
// same sources for its other targets on Maven Central: this module compiles those. Nothing of them is kept in the repository.
plugins { id("org.jetbrains.kotlin.multiplatform") }

val sources: Configuration by configurations.creating { isTransitive = false }
dependencies {
    for (name in listOf(
        "org.jetbrains.compose.annotation-internal:annotation:1.7.3",
        "org.jetbrains.compose.collection-internal:collection:1.8.0-alpha03",
        "org.jetbrains.androidx.lifecycle:lifecycle-common:2.9.0",
        "org.jetbrains.androidx.lifecycle:lifecycle-runtime:2.9.0",
        "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel:2.9.0",
        "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-savedstate:2.9.0",
        "org.jetbrains.androidx.savedstate:savedstate:1.3.0",
    )) sources("$name:sources@jar")
}

abstract class Unpack : DefaultTask() {
    @get:InputFiles abstract val jars: ConfigurableFileCollection
    @get:Input abstract val folders: SetProperty<String>
    @get:OutputDirectory abstract val into: DirectoryProperty

    /** Where a JVM file and a "not JVM" file say the same thing twice, one stays. */
    private val twice = Regex(".*/(ViewModel|WeakReference|DefaultViewModelProviderFactory).nonJvm.kt|.*/LifecycleRegistry.jvm.kt")

    /** An expected property has no field of its own any more: Kotlin 2.5 refuses the mark there. */
    private val mark = Regex(" +@Jvm(Field|Synthetic).*")

    @TaskAction
    fun run() {
        into.get().asFile.deleteRecursively()
        for (jar in jars) ZipFile(jar).use { zip ->
            for (entry in zip.entries()) {
                val folder = entry.name.substringBefore('/')
                if (folder !in folders.get() || !entry.name.endsWith(".kt") || twice.matches(entry.name)) continue
                var text = zip.getInputStream(entry).reader().readText()
                    .replace("internal expect fun isMainThread(): Boolean", "internal fun isMainThread(): Boolean = true")
                if (folder == "commonMain" && "SparseArray" in entry.name) text = text.lines().filterNot(mark::matches).joinToString("\n")
                into.file(entry.name.substringAfter('/')).get().asFile.apply { parentFile.mkdirs() }.writeText(text)
            }
        }
    }
}

fun unpacked(set: String, vararg from: String) = tasks.register<Unpack>("unpack$set") {
    jars.from(sources)
    folders.set(from.toSet())
    into.set(layout.buildDirectory.dir("sources/$set"))
}

kotlin {
    jvmToolchain(17)
    jvm()
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
        optIn.addAll("kotlin.contracts.ExperimentalContracts", "kotlin.ExperimentalMultiplatform", "kotlinx.serialization.ExperimentalSerializationApi")
        suppressWarnings = true
    }
    sourceSets {
        commonMain {
            kotlin.srcDir(unpacked("Common", "commonMain"))
            dependencies {
                api(libs.coroutines.core)
                api("org.jetbrains.kotlinx:kotlinx-serialization-core:1.9.0")
                implementation("org.jetbrains.kotlinx:atomicfu:0.28.0")
            }
        }
        jvmMain {
            kotlin.srcDir(unpacked("Jvm", "jbMain", "nonJvmMain", "nonAndroidMain", "jvmMain"))
            kotlin.srcDir("src")
        }
    }
}
