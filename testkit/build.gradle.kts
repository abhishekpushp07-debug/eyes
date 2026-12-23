plugins {
    id("studio.kotlin.jvm")
}

dependencies {
    api(libs.junit)
    api(libs.kotlin.test)
    api(libs.coroutines.test)
    api(libs.turbine)
}
