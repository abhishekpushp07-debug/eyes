// The few Android shapes that the Compose modules name. They do nothing; nothing here is ever shipped.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
}
apply(from = "../compose-deps.gradle.kts")
kotlin {
    jvmToolchain(17)
    compilerOptions.suppressWarnings = true
}
sourceSets.main { kotlin.srcDir("src") }
