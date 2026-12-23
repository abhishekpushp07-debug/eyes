plugins {
    id("studio.android.app")
}

android {
    namespace = "studio.app"
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":script:model"))
    implementation(project(":platform"))
    implementation(project(":ui:hub"))
    implementation(project(":ui:kit"))
    implementation(project(":ui:phone"))
    implementation(project(":engine"))
    implementation(project(":media"))
    implementation(project(":render:fx"))
    implementation(project(":render:scene3d"))
    implementation(project(":apps:chat"))
    implementation(project(":apps:evidence"))
    implementation(project(":apps:files"))
    implementation(project(":apps:ledger"))
    implementation(project(":surfaces"))
}
