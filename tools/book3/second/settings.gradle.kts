// The second compile: the three modules that would travel to another system, built for Kotlin/JS. Sources only, nothing runs.
pluginManagement { repositories { mavenCentral(); gradlePluginPortal() } }

dependencyResolutionManagement {
    repositories { mavenCentral() }
    versionCatalogs { create("libs") { from(files("../../../gradle/libs.versions.toml")) } }
}

rootProject.name = "studio-second"
