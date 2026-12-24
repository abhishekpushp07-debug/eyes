plugins {
    id("studio.android.compose")
}

android {
    namespace = "studio.render.scene3d"
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("titles/_fixtures/mini/assets/models"))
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
}
