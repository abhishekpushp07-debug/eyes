// Compose for the desktop, with Google's coordinates led to the module that holds the same classes.
val compose = rootProject.extra["composeDesk"] as String
val own = Regex("androidx\\.(collection|annotation|lifecycle|savedstate|arch\\.core)|androidx\\.compose\\.runtime|org\\.jetbrains\\.compose\\.(collection|annotation)-internal")
val wrapped = Regex("(lifecycle-(common|runtime|viewmodel|viewmodel-savedstate)|savedstate)(-(jvm|desktop))?")

configurations.configureEach {
    resolutionStrategy.dependencySubstitution.all {
        val asked = requested as? ModuleComponentSelector ?: return@all
        val same = own.matches(asked.group) || asked.group.startsWith("org.jetbrains.androidx.") && wrapped.matches(asked.module)
        if (same) useTarget(project(":androidx"), "only on Google's Maven")
    }
}

dependencies {
    "implementation"(project(":androidx"))
    for (name in listOf("runtime:runtime", "ui:ui", "foundation:foundation", "animation:animation")) "implementation"("org.jetbrains.compose.$name-desktop:$compose")
    "implementation"("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose-desktop:2.9.0")
    "testImplementation"("org.jetbrains.compose.ui:ui-test-junit4-desktop:$compose")
    "testRuntimeOnly"("org.jetbrains.skiko:skiko-awt-runtime-linux-x64:0.9.18")
}
