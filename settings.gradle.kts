pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
    }
}

plugins {
    id("studio.settings")
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "studio"

include(
    ":kernel",
    ":script:model",
    ":script:compiler",
    ":script:cli",
    ":engine",
    ":sim",
    ":testkit",
    ":platform",
    ":media",
    ":render:fx",
    ":render:scene3d",
    ":ui:kit",
    ":ui:testkit",
    ":ui:phone",
    ":ui:hub",
    ":ui:settings",
    ":apps:chat",
    ":apps:evidence",
    ":apps:files",
    ":apps:ledger",
    ":surfaces",
    ":app",
    ":benchmark",
)
