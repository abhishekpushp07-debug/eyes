plugins {
    id("studio.android.app")
}

val solo = providers.gradleProperty("studio.solo").orNull
val library = if (solo == null) "main/hub" else "solo"
val reviewMedia = providers.gradleProperty("studio.internalReviewMedia").isPresent
val publicId = providers.gradleProperty("studio.applicationId")
val identityRoot = if (reviewMedia) "src/internalReview/res" else "src/main/res"

// Audition builds are private measuring tools. The ordinary debug hub requests no permissions.
val hapticAudition = providers.gradleProperty("studio.hapticAudition").orNull == "true"

android {
    namespace = "studio.app"
    if (reviewMedia) {
        require(publicId.get().endsWith(".review")) { "Internal review media requires a separate .review identity" }
        sourceSets
            .getByName("release")
            .res.directories
            .add(identityRoot)
        buildTypes.getByName("release").manifestPlaceholders["studioAppName"] = "Studio Review"
    }
    buildFeatures.buildConfig = true
    if (hapticAudition) {
        sourceSets.getByName("debug").manifest.srcFile("src/audition/AndroidManifest.xml")
        buildTypes.getByName("debug").applicationIdSuffix = ".audition"
    }
    buildTypes.forEach { variant ->
        val audition = variant.name == "debug" && hapticAudition
        variant.buildConfigField("boolean", "HAPTIC_AUDITION", audition.toString())
    }
    // This synthetic screen and the mini fixture are absent from both customer variants.
    sourceSets.getByName("benchmark") {
        val fixture = rootProject.file("render/scene3d/src/benchmark")
        kotlin.directories.add(fixture.resolve("kotlin").path)
        assets.directories.add(rootProject.file("titles/_fixtures/mini/assets/models").path)
    }
    if (solo == null) {
        sourceSets
            .getByName("test")
            .kotlin.directories
            .add("src/hubTest/kotlin")
    } else {
        // AGP applies these options after assigning the default JUnit directory shared with the hub.
        val soloReports = layout.buildDirectory.dir("reports/slice/soloDebugUnitTest")
        testOptions.unitTests.all { task ->
            if (task.name == "testDebugUnitTest") {
                val xml = task.reports.junitXml
                xml.outputLocation.set(soloReports)
            }
        }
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
        identityStrings.set(layout.projectDirectory.file("$identityRoot/values/strings.xml"))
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
    implementation(project(":media:video"))
    implementation(project(":panel"))
    implementation(project(":render:fx"))
    implementation(project(":render:scene3d"))
    implementation(project(":apps:chat"))
    implementation(project(":apps:evidence"))
    implementation(project(":apps:files"))
    implementation(project(":apps:ledger"))
    implementation(project(":apps:calls"))
    implementation(project(":apps:photos"))
    implementation(project(":apps:social"))
    implementation(project(":apps:casefile"))
    implementation(project(":surfaces"))
    // A robot that knows the way walks through the real screens. It never enters the app.
    testImplementation(project(":sim"))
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
    inputs.file(layout.projectDirectory.file("src/test/fixtures/second-title.id"))
    inputs.file(rootProject.file("titles/_template/title.toml"))
    inputs.file(rootProject.file("tools/device/season_run.py"))
    if (name == "testDebugUnitTest") {
        val head =
            providers.exec {
                workingDir(rootDir)
                commandLine("git", "rev-parse", "--verify", "HEAD")
            }
        val revision =
            head.standardOutput.asText
                .get()
                .trim()
        inputs.property("secondTitleRevision", revision)
        systemProperty("studio.secondTitleRevision", revision)
        systemProperty("studio.captureRevision", revision)
    }
}

androidComponents {
    val executable = sdkComponents.aapt2.flatMap { it.executable }
    val destination = rootProject.layout.buildDirectory.file("reports/size.md")
    onVariants(selector().withBuildType("release")) { variant ->
        val releaseBundle = variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.BUNDLE)
        // The merge runs before ABI filtering. Only remove emulator variants of the three reviewed libraries.
        for (arch in listOf("x86", "x86_64")) {
            for (lib in listOf("libfilament-jni.so", "libfilament-utils-jni.so", "libgltfio-jni.so")) {
                variant.packaging.jniLibs.excludes
                    .add("**/$arch/$lib")
            }
        }
        val supplied = providers.gradleProperty("studio.nativeBundle").orNull?.let(rootProject::file)
        val baseline = providers.gradleProperty("studio.baselineBundle").orNull?.let(rootProject::file)
        val nativeOutput = rootProject.layout.buildDirectory.file("reports/native.txt")
        val native =
            tasks.register<studio.build.NativeReportTask>("nativeReport") {
                group = "reporting"
                description = "Check the signed ARM bundle and measure download growth against the pre-3D release."
                if (supplied != null) {
                    bundle.set(supplied)
                } else {
                    dependsOn("bundleRelease")
                    bundle.set(releaseBundle)
                }
                if (baseline != null) previous.set(baseline)
                aapt2.set(executable)
                report.set(nativeOutput)
            }
        val releaseTitles = rootProject.tasks.named<StudioTitleAssets>("stageReleaseTitleAssets")
        val budgetOutput = rootProject.layout.buildDirectory.file("reports/size-budget.json")
        tasks.register<studio.build.SizeBudgetTask>("sizeBudget") {
            group = "verification"
            description = "Verify the arm64 base, 3D, episode and baseline profile budgets."
            bundle.set(native.flatMap { it.bundle })
            nativeReport.set(native.flatMap { it.report })
            if (baseline != null) previous.set(baseline)
            profile.set(layout.projectDirectory.file("src/main/baseline-prof.txt"))
            staged.set(releaseTitles.flatMap { it.assets })
            report.set(budgetOutput)
            outputs.upToDateWhen { false }
        }
        tasks.register<SizeReportTask>("sizeReport") {
            group = "reporting"
            description = "Measure the release bundle on both ARM devices."
            if (supplied != null) {
                bundle.set(supplied)
            } else {
                dependsOn("bundleRelease")
                bundle.set(releaseBundle)
            }
            aapt2.set(executable)
            report.set(destination)
        }
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val manifest = variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.MERGED_MANIFEST)
        val mapping = variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.OBFUSCATION_MAPPING_FILE)
        val packages = variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.APK)
        val bundle = variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.BUNDLE)
        val measured = tasks.named<studio.build.NativeReportTask>("nativeReport").flatMap { it.report }
        val budget = tasks.named<studio.build.SizeBudgetTask>("sizeBudget").flatMap { it.report }
        val destination = rootProject.layout.buildDirectory.file("reports/release-audit.json")
        val sources = rootProject.layout.projectDirectory
        val logs =
            rootProject.fileTree(sources) {
                include("**/src/main/kotlin/**/*.kt", "**/src/release/kotlin/**/*.kt")
                include("app/src/main/hub/kotlin/**/*.kt", "app/src/solo/kotlin/**/*.kt")
                exclude("**/build/**", "titles/**", "docs/**", "tools/**", "build-logic/**")
            }
        tasks.register<Test>("releaseAudit") {
            group = "verification"
            description = "Inspect the packaged release, merged manifest and shrinker reports."
            dependsOn("assembleRelease")
            val debug = tasks.named<Test>("testDebugUnitTest").get()
            testClassesDirs = debug.testClassesDirs
            classpath = debug.classpath
            include("studio/app/ReleaseAuditTest.class")
            val usage = mapping.get().asFile.resolveSibling("usage.txt")
            inputs.files(manifest, mapping, usage, packages, logs, bundle, measured, budget)
            outputs.file(destination)
            outputs.upToDateWhen { false }
            systemProperty("audit.manifest", manifest.get().asFile.absolutePath)
            systemProperty("audit.mapping", mapping.get().asFile.absolutePath)
            systemProperty("audit.packages", packages.get().asFile.absolutePath)
            systemProperty("audit.bundle", bundle.get().asFile.absolutePath)
            systemProperty("audit.native", measured.get().asFile.absolutePath)
            systemProperty("audit.size", budget.get().asFile.absolutePath)
            systemProperty("audit.output", destination.get().asFile.absolutePath)
            systemProperty("audit.sources", sources.asFile.absolutePath)
        }
    }
}
