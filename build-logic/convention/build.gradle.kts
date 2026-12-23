plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.serialization.plugin)
}

gradlePlugin {
    plugins {
        register("jvm") {
            id = "studio.kotlin.jvm"
            implementationClass = "StudioKotlinJvmPlugin"
        }
    }
}
