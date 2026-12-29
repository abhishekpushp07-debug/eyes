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
    ":desk",
    ":panel",
)

// STUDIO_PURE builds only the modules without Android, for a computer that cannot reach Google's repository.
if (!providers.environmentVariable("STUDIO_PURE").isPresent) {
    include(
        ":platform",
        ":media",
        ":media:video",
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
        ":apps:calls",
        ":apps:photos",
        ":apps:social",
        ":apps:casefile",
        ":surfaces",
        ":app",
        ":benchmark",
    )
}
