plugins {
    id("studio.android.app")
}

val solo = providers.gradleProperty("studio.solo").orNull
val library = if (solo == null) "main/hub" else "solo"
val publicId = providers.gradleProperty("studio.applicationId")

// Audition builds are private measuring tools. The ordinary debug hub requests no permissions.
val hapticAudition = providers.gradleProperty("studio.hapticAudition").orNull == "true"

android {
    namespace = "studio.app"
    buildFeatures.buildConfig = true
    if (hapticAudition) {
        sourceSets.getByName("debug").manifest.srcFile("src/audition/AndroidManifest.xml")
        buildTypes.getByName("debug").applicationIdSuffix = ".audition"
    }
    buildTypes.forEach { variant ->
        val audition = variant.name == "debug" && hapticAudition
        variant.buildConfigField("boolean", "HAPTIC_AUDITION", audition.toString())
    }
    if (solo == null) {
        sourceSets
            .getByName("test")
            .kotlin.directories
            .add("src/hubTest/kotlin")
    }
    sourceSets
        .getByName("main")
        .kotlin.directories
        .add("src/$library/kotlin")
    defaultConfig {
        buildConfigField("String", "SOLO_TITLE", "\"" + solo.orEmpty() + "\"")
        applicationId = publicId.get()
        versionCode = providers.gradleProperty("studio.versionCode").get().toInt()
        versionName = providers.gradleProperty("studio.versionName").get()
        manifestPlaceholders["studioAppName"] = providers.gradleProperty("studio.appName").get()
    }
}

val checkIdentity =
    tasks.register<CheckIdentityTask>("checkIdentity") {
        identityStrings.set(layout.projectDirectory.file("src/main/res/values/strings.xml"))
        applicationId.set(publicId)
    }

tasks.named("checkReleaseSigning") {
    dependsOn(checkIdentity)
}

dependencies {
    implementation(project(":kernel"))
    implementation(project(":script:model"))
    implementation(project(":platform"))
    if (solo == null) implementation(project(":ui:hub"))
    implementation(project(":ui:kit"))
    implementation(project(":ui:settings"))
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

androidComponents {
    onVariants(selector().all()) { variant ->
        val mode = if (variant.buildType == "release") "Release" else ""
        val assetsTask = rootProject.tasks.named<StudioTitleAssets>("stage${mode}TitleAssets")
        variant.sources.assets?.addGeneratedSourceDirectory(assetsTask, StudioTitleAssets::assets)
    }
}

// Plugin coverage reads compiled title metadata and the unbuilt starter manifest.
tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
    inputs.file(rootProject.file("titles/_template/title.toml"))
}

androidComponents {
    val executable = sdkComponents.aapt2.flatMap { it.executable }
    val destination = rootProject.layout.buildDirectory.file("reports/size.md")
    onVariants(selector().withBuildType("release")) { variant ->
        val releaseBundle = variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.BUNDLE)
        tasks.register<SizeReportTask>("sizeReport") {
            group = "reporting"
            description = "Measure the release bundle on both ARM devices."
            dependsOn("bundleRelease")
            bundle.set(releaseBundle)
            aapt2.set(executable)
            report.set(destination)
        }
    }
}
