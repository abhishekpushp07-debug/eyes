plugins {
    id("studio.kotlin.jvm")
}

dependencies {
    implementation(project(":engine"))
    implementation(project(":script:compiler"))
    implementation(project(":sim"))
}
