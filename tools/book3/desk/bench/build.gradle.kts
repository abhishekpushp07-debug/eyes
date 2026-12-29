import java.util.zip.ZipFile

// The screenshot rule of :ui:testkit under its own names, drawn by Skia without a window. A shot test runs here as it stands.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
}
layout.buildDirectory = rootDir.resolve("build/desk/bench")
apply(from = "../compose-deps.gradle.kts")
dependencies {
    "implementation"(project(":stub"))
    "implementation"(project(":ui:kit"))
    "api"(libs.junit)
}
kotlin { jvmToolchain(17) }
sourceSets.main {
    kotlin.srcDir("src")
    kotlin.srcDir(rootDir.resolve("ui/testkit/src/main/kotlin"))
    kotlin.exclude { !it.isDirectory && it.file.path.contains("/ui/testkit/") && it.name !in setOf("ShotConfig.kt", "Matrix.kt") }
}

// Android's own letters, so that a line breaks on the desk where it breaks on a phone.
val fonts: Configuration by configurations.creating { isTransitive = false }
dependencies { fonts("org.webjars.bower:roboto-fontface:0.4.3") }

val typefaces = tasks.register<Typefaces>("typefaces") {
    jars.from(fonts)
    into = layout.buildDirectory.dir("fonts")
}

abstract class Typefaces : DefaultTask() {
    @get:InputFiles abstract val jars: ConfigurableFileCollection
    @get:OutputDirectory abstract val into: DirectoryProperty

    @TaskAction
    fun run() {
        val folder = into.get().asFile.apply { deleteRecursively(); mkdirs() }
        for (jar in jars) ZipFile(jar).use { zip ->
            for (entry in zip.entries()) if (entry.name.endsWith(".ttf")) folder.resolve(entry.name.substringAfterLast('/')).writeBytes(zip.getInputStream(entry).readBytes())
        }
        fun same(target: String, asked: String, given: String) =
            """<match target="$target"><test name="family"><string>$asked</string></test><edit name="family" mode="assign" binding="same"><string>$given</string></edit></match>"""
        // Compose asks Linux for these three families when it wants the plain, the serif and the written letters of the system.
        val asked = listOf("Noto Sans" to "Roboto", "Noto Serif" to "Caladea", "Comic Sans MS" to "FreeSerif").map { (a, b) -> same("pattern", a, b) }
        val cut = listOf("Regular", "RegularItalic", "Bold", "BoldItalic").map { same("scan", "Roboto$it", "Roboto") }
        folder.resolve("fonts.conf").writeText(
            """<?xml version="1.0"?><!DOCTYPE fontconfig SYSTEM "fonts.dtd"><fontconfig><dir>/usr/share/fonts</dir><dir>$folder</dir><cachedir>$folder/cache</cachedir>""" +
                (asked + cut).joinToString("") + "</fontconfig>",
        )
    }
}
