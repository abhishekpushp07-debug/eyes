plugins {
    kotlin("multiplatform") version libs.versions.kotlin
    kotlin("plugin.serialization") version libs.versions.kotlin
}

val root = rootDir.resolve("../../..").canonicalFile

kotlin {
    js { nodejs() }
    compilerOptions {
        // The stand-in declares the few names the JVM gives for free, in the packages the sources expect them in.
        freeCompilerArgs.addAll("-Xallow-kotlin-package", "-Xexpect-actual-classes")
    }
    sourceSets.commonMain {
        kotlin.srcDir("standin")
        for (module in listOf("kernel", "script/model", "engine")) kotlin.srcDir(root.resolve("$module/src/main/kotlin"))
        dependencies {
            implementation(libs.coroutines.core)
            implementation(libs.serialization.json)
            implementation(libs.immutable)
        }
    }
}
