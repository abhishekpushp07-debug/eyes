plugins {
    id("studio.kotlin.jvm")
}

dependencies {
    api(project(":kernel"))
    api(libs.junit)
    api(libs.kotlin.test)
    api(libs.coroutines.test)
    api(libs.turbine)
    implementation(libs.serialization.json)
}
