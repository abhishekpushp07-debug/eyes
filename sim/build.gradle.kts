import studio.build.writesSeasonReport

plugins {
    id("studio.kotlin.jvm")
}

dependencies {
    implementation(project(":engine"))
    implementation(project(":panel"))
    implementation(libs.coroutines.core)
    implementation(project(":script:compiler"))
}

// Development IR tests depend on local writer inputs. Only file fingerprints enter the test cache key.
tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles", ":script:compiler:cartFixture")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.dir(rootProject.file("script/compiler/build/fixtures/cart"))
    inputs.dir(layout.projectDirectory.dir("src/test/golden"))
    inputs.file(layout.projectDirectory.file("expected-hash.txt"))
    inputs.file(rootProject.file("titles/_fixtures/mini/COVERAGE.md"))
    inputs.file(rootProject.file("script/model/src/test/fixtures/catalog-ids.txt"))
    inputs
        .files(
            rootProject.fileTree("titles") {
                include(
                    "*/title.toml",
                    "*/cast.toml",
                    "*/rules.toml",
                    "*/seasons/s*/e*.txt",
                    "*/seasons/s*/e*.bind.toml",
                )
                include(
                    "_fixtures/mini/*.toml",
                    "_fixtures/mini/seasons/s*/e*.story",
                    "_fixtures/mini/seasons/s*/e*.bind.toml",
                    "_fixtures/big/*.toml",
                    "_fixtures/big/seasons/s*/e*.story",
                    "_fixtures/big/seasons/s*/e*.bind.toml",
                    "_fixtures/heads/**",
                    "_fixtures/three/*.toml",
                    "_fixtures/three/book/*.toml",
                    "_fixtures/three/seasons/s*/e*",
                    "_fixtures/*/book/_endings.json",
                    "_fixtures/*/book/endings.json",
                    "_fixtures/p68/**/*.toml",
                    "_fixtures/p68/**/*.json",
                    "_fixtures/p*/**",
                )
                include("_fixtures/p62/**", "_fixtures/p70/**", "_fixtures/p72/**", "_fixtures/p75/**")
                exclude("**/builders/**")
            },
        ).withPathSensitivity(PathSensitivity.RELATIVE)
}

val finalCampaignClass = "studio/sim/FinalCampaignTest.class"
val seasonCampaignClass = "studio/sim/SeasonCampaignRun.class"
val robotSeasonClass = "studio/sim/RobotSeasonRun.class"
val playedTitle: String = providers.gradleProperty("studio.title").getOrElse("p75")

// The robot that plays on the phone, compiled here too. It is one file without Android: no second robot could differ.
val phoneRobot =
    objects.sourceDirectorySet("phoneRobot", "The robot of the debug app").apply {
        srcDir(rootProject.file("app/src/debug/kotlin"))
        include("studio/app/debug/WorldProbe.kt")
    }
kotlin.sourceSets.test { kotlin.source(phoneRobot) }

tasks.named<Test>("test") {
    exclude(finalCampaignClass, seasonCampaignClass, robotSeasonClass)
}

/** Plays the title of the command line and writes [report], which names the engine it was made with. */
fun Test.playsSeason(
    played: String,
    report: Provider<RegularFile>,
) {
    group = "verification"
    val tests = sourceSets.test.get()
    testClassesDirs = tests.output.classesDirs
    classpath = tests.runtimeClasspath
    include(played)
    systemProperty("studio.title", playedTitle)
    val engine =
        providers.exec {
            workingDir(rootDir)
            commandLine("python3", "tools/book3/season_reports.py", "--engine")
        }
    systemProperty(
        "studio.engine",
        engine.standardOutput.asText
            .get()
            .trim(),
    )
    outputs.file(report)
    outputs.upToDateWhen { false }
    // A run that dies must not leave the report of an older one behind.
    doFirst { report.get().asFile.delete() }
}

tasks.register<Test>("seasonCampaign") {
    description = "Play whole seasons of one title and write build/reports/season/campaign.json: which ending each came to."
    playsSeason(seasonCampaignClass, rootProject.layout.buildDirectory.file("reports/season/campaign.json"))
    systemProperty("studio.seasons", providers.gradleProperty("studio.seasons").getOrElse("10000"))
    writesSeasonReport()
}

tasks.register<Test>("robotSeason") {
    description = "Play the season of tools/device/season_run.py with the robot of the phone: the worlds it has to reach."
    val lines = rootProject.layout.buildDirectory.file("reports/device/season-$playedTitle-computer.jsonl")
    playsSeason(robotSeasonClass, lines)
}

tasks.register<Test>("finalCampaign") {
    group = "verification"
    description = "Play 24,000 carried seasons from the selected release packs."
    dependsOn(":compileReleaseTitles")
    val tests = sourceSets.test.get()
    testClassesDirs = tests.output.classesDirs
    classpath = tests.runtimeClasspath
    include(finalCampaignClass)
    val head =
        providers.exec {
            workingDir(rootDir)
            commandLine("git", "rev-parse", "--verify", "HEAD")
        }
    val revision =
        head.standardOutput.asText
            .get()
            .trim()
    inputs.property("campaignRevision", revision)
    systemProperty("studio.campaignRevision", revision)
    inputs.dir(rootProject.layout.buildDirectory.dir("releaseTitles"))
    outputs.files(
        rootProject.layout.buildDirectory.file("reports/campaign-final.json"),
        rootProject.layout.buildDirectory.file("reports/campaign-final.md"),
    )
    outputs.upToDateWhen { false }
}
