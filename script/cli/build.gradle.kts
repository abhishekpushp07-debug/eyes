import studio.build.writesSeasonReport

plugins {
    id("studio.kotlin.jvm")
    application
}

dependencies {
    implementation(project(":script:compiler"))
    implementation(project(":sim"))
    implementation(project(":engine"))
    implementation(project(":panel"))
    implementation(libs.tomlj)
}

application {
    mainClass.set("studio.script.cli.MainKt")
    applicationName = "studioc"
}

// Loose chapter checks must never take diagnostic text from the caller's working directory.
tasks.processResources {
    from(rootProject.file("docs/dsl-diagnostics.md"))
    from(rootProject.file("docs/questions.md"))
}

tasks.processTestResources {
    from(rootProject.file("script/compiler/src/test/fixtures/loose-example.txt"))
    from(rootProject.file("script/compiler/src/test/fixtures/loose-call.txt"))
}

tasks.register<JavaExec>("seasonReports") {
    group = "verification"
    description = "Write what is missing, what it weighs and whether every ending has a road, for the season's gate (-Pstudio.title=<folder>)."
    workingDir(rootProject.projectDir)
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set(application.mainClass)
    args("season", providers.gradleProperty("studio.title").getOrElse("p75"))
    dependsOn(":compileTitles")
    outputs.upToDateWhen { false }
    writesSeasonReport()
}

tasks.named<JavaExec>("run") {
    workingDir(rootProject.projectDir)
}

val catalogIds = rootProject.layout.projectDirectory.file("script/model/src/test/fixtures/catalog-ids.txt")

tasks.withType<Test>().configureEach {
    dependsOn(":compileTitles")
    inputs.dir(rootProject.layout.buildDirectory.dir("titles"))
    inputs.file(catalogIds)
    inputs.file(rootProject.file("tools/book3/make_chapters.py"))
    inputs.files(listOf("reports", "gate", "limits").map { rootProject.file("tools/book3/season_$it.py") })
    inputs.files(listOf("tools/book3/endings.py", "docs/book3/season.toml", "docs/budgets.md").map(rootProject::file))
    inputs.dir("src/test/golden")
    inputs.files(
        rootProject.fileTree("titles") {
            include("_fixtures/mini/**", "_fixtures/big/**", "_fixtures/p73/**", "_template/**", "*/seasons/*/*.txt")
            exclude("**/builders/**")
        },
    )
}

// Generate real, test-only title directories. No compiler code or book data enters a shipping source set.
val testPackRoot = layout.buildDirectory.dir("generated/testPackAssets/titles")
val fixtureFolders =
    providers
        .fileContents(catalogIds)
        .asText
        .get()
        .lineSequence()
        .filter(String::isNotBlank)
        .associateWith { id -> if (id == "mini") "_fixtures/mini" else id }
val testPackTasks =
    fixtureFolders.map { (id, folder) ->
        tasks.register<JavaExec>("compileTestPack" + id.replaceFirstChar { it.uppercase() }) {
            workingDir(rootProject.projectDir)
            classpath = sourceSets.main.get().runtimeClasspath
            mainClass.set(application.mainClass)
            args("compile", id, "--out", testPackRoot.get().asFile.absolutePath)
            inputs
                .files(rootProject.fileTree("titles/$folder") { exclude("**/builders/**") })
                .withPathSensitivity(PathSensitivity.RELATIVE)
            outputs.dir(testPackRoot.map { it.dir(id) })
        }
    }

tasks.register("preparePackTestAssets") {
    val ids = fixtureFolders.keys.sorted()
    val catalog = testPackRoot.map { it.file("catalog") }
    dependsOn(testPackTasks)
    inputs.property("titleIds", ids)
    outputs.file(catalog)
    doLast {
        catalog.get().asFile.writeText(ids.joinToString("\n", postfix = "\n"))
    }
}
