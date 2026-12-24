plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.render.fx"
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":ui:kit"))
    implementation(libs.metrics.performance)
    testImplementation(libs.activity.compose)
}

// Keep the shaders beside their Kotlin uniforms. Only the three small sources enter assets.
abstract class ShaderAssets : Sync() {
    @get:OutputDirectory
    abstract val assets: DirectoryProperty

    init {
        into(assets)
    }
}

androidComponents {
    onVariants { variant ->
        val shaders = tasks.register<ShaderAssets>("packageFxShaders${variant.name.replaceFirstChar(Char::uppercase)}") {
            includeEmptyDirs = false
            from("src/main/kotlin/studio/render/fx") { include("**/*.agsl") }
        }
        variant.sources.assets?.addGeneratedSourceDirectory(shaders, ShaderAssets::assets)
    }
}
