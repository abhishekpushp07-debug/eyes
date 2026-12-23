plugins {
    id("studio.android.library")
}

android {
    namespace = "studio.benchmark"
    defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
}

dependencies {
    androidTestImplementation(libs.macrobenchmark)
    androidTestImplementation(libs.uiautomator)
    androidTestImplementation(libs.android.test.runner)
}
