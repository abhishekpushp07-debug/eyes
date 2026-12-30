import studio.build.installSeamCheck
import studio.build.installSeasonGate
import studio.build.installSliceCheck

plugins {
    id("studio.titlepack")
    id("studio.sim")
}

installSliceCheck()
installSeamCheck()
installSeasonGate(":script:cli:seasonReports", ":sim:seasonCampaign")

// Review media may add missing files, never replace tracked sources or turn off release checks.
providers.gradleProperty("studio.internalReviewMedia").orNull?.let { location ->
    val compile = tasks.named<CompileTitles>("compileReleaseTitles").get()
    val source = compile.inputsForTitle.from.toList()
    val titles = compile.paths.get()
    require(titles.isNotEmpty())
    val review = file(location)
    require(review.isDirectory && !review.canonicalFile.startsWith(rootDir.canonicalFile))
    val output = layout.buildDirectory.dir("internal-review/titles")
    val mediaPath = Regex("""assets/(img|audio/voice)/e[0-9]+/[a-zA-Z0-9][a-zA-Z0-9_.-]*""")
    val stage =
        tasks.register<Sync>("stageReviewSources") {
            duplicatesStrategy = DuplicatesStrategy.FAIL
            includeEmptyDirs = false
            into(output)
            // These are the same allow-listed file trees as compileReleaseTitles.
            from(source)
            for ((folder, id) in titles) {
                from(review.resolve(id)) {
                    include("assets/img/e*/*.webp", "assets/audio/voice/e*/*.ogg", "assets/audio/voice/e*/*.peaks.json")
                    into(folder.removePrefix("titles/"))
                    eachFile {
                        require(file.canonicalFile == file.absoluteFile)
                        require(sourcePath.matches(mediaPath))
                    }
                }
            }
        }
    val prefix =
        output
            .get()
            .asFile
            .relativeTo(rootDir)
            .invariantSeparatorsPath
    compile.paths.set(titles.mapKeys { (folder, _) -> "$prefix/${folder.removePrefix("titles/")}" })
    compile.inputsForTitle.setFrom(stage)
}
