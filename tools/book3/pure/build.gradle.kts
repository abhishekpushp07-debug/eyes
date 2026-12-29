plugins {
    kotlin("jvm") version libs.versions.kotlin apply false
    kotlin("plugin.serialization") version libs.versions.kotlin apply false
}

// The packs that engine and simulator tests read: one task a title, all of them under "titles".
val repo = rootDir.resolve("../../..").canonicalFile
val compiler by configurations.creating
dependencies { compiler(project(":script:cli")) }
val titles by tasks.registering
val folders = listOf("titles", "titles/_fixtures").flatMap { repo.resolve(it).listFiles().orEmpty().toList() }
folders.filter { it.name != "_template" && it.resolve("title.toml").exists() }.forEach { title ->
    val one = tasks.register<JavaExec>("title-${title.name}") {
        val out = repo.resolve("build/titles/${title.name}")
        inputs.files(fileTree(title) { exclude("**/builders/**") })
        outputs.dir(out)
        classpath = compiler
        workingDir = repo
        mainClass = "studio.script.cli.MainKt"
        args("compile", title.path, "--out", out.path)
    }
    titles { dependsOn(one) }
}
