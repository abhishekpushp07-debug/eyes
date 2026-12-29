plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.render.scene3d"
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
    val fixtures = listOf("mini/assets/models", "p68/assets/place").map { rootProject.file("titles/_fixtures/$it") }
    sourceSets.getByName("androidTest").assets.srcDirs(fixtures)
}

dependencies {
    api(project(":kernel"))
    api(libs.coroutines.core)
    implementation(libs.serialization.json)
    implementation(libs.filament.android)
    implementation(libs.filament.gltfio)
    implementation(libs.filament.utils)
    androidTestImplementation(libs.android.test.runner)
}

tasks.withType<Test>().configureEach {
    inputs.file(rootProject.file("titles/_fixtures/mini/assets/models/box.glb"))
    inputs.files(rootProject.fileTree("titles/_fixtures/p68/assets/place"))
}
