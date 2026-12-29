plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
}

val compose: String by rootProject.extra

kotlin.jvmToolchain(libs.versions.jvm.get().toInt())

dependencies {
    api(project(":collection"))
    api(libs.coroutines.core)
    api(libs.junit)
    api(libs.kotlin.test)
    for (part in listOf("runtime:runtime", "ui:ui", "foundation:foundation", "animation:animation")) {
        api("org.jetbrains.compose.$part-desktop:$compose")
    }
    api("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose-desktop:2.8.4")
}
