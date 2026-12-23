plugins {
    id("studio.kotlin.jvm")
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":script:model"))
}
