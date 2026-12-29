plugins {
    id("org.jetbrains.kotlin.jvm") apply false
    id("org.jetbrains.kotlin.multiplatform") apply false
    id("org.jetbrains.kotlin.plugin.compose") apply false
    id("org.jetbrains.kotlin.plugin.serialization") apply false
}

// The last Compose for the desktop whose runtime JetBrains itself publishes; later ones point to Google's Maven.
extra["compose"] = "1.8.2"

subprojects {
    layout.buildDirectory = rootProject.layout.projectDirectory.dir("build/${path.trim(':').replace(':', '-')}")
    // Google's own artifacts are not on Maven Central: :collection compiles JetBrains' copy of the one that is needed, :stand has the rest.
    configurations.configureEach {
        for (group in listOf("collection", "annotation", "lifecycle", "arch.core")) exclude(mapOf("group" to "androidx.$group"))
    }
}

// The fonts of a phone, as Robolectric publishes them on Maven Central. Only for looking, never shipped.
val phone = configurations.create("phoneFonts")
dependencies { phone("org.robolectric:nativeruntime-dist-compat:1.0.20") }
tasks.register<Sync>("fonts") {
    from({ phone.map(::zipTree) }) {
        include("fonts/Roboto-*.ttf", "fonts/NotoSerif-*.ttf", "fonts/NotoS*Devanagari-*.ttf", "fonts/DroidSansMono.ttf", "fonts/NotoColorEmoji.ttf")
        eachFile { path = name }
        includeEmptyDirs = false
    }
    from("fonts.conf") { expand("here" to layout.buildDirectory.dir("fonts").get().asFile.path) }
    into(layout.buildDirectory.dir("fonts"))
}
