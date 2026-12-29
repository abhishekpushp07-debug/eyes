import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

internal data class CompiledUnit(val name: String, val base: Boolean)
internal data class GeneratedPacks(val baseAssets: Path, val projects: Map<String, Path>)

/** Input is a complete stable compiler tree. Only publish paths returned from a successful run. */
internal fun generateDeliveryPacks(
    build: Path,
    compiled: Path,
    units: List<CompiledUnit>,
    debug: Boolean,
    realDebugPacks: Boolean = false,
): GeneratedPacks {
    require(units.size in 1..100 && units.any { it.base })
    val names = units.map { it.name }.toSet()
    require(names.size == units.size && names.all { it != "base" && it.matches(Regex("[a-z][a-z0-9_]*")) })
    require(Files.isDirectory(compiled, NOFOLLOW_LINKS))
    require(!build.toRealPath().startsWith(compiled.toRealPath()))
    require(Files.list(compiled).use { paths -> paths.map { it.fileName.toString() }.toList().toSet() } == names)

    val root = Files.createTempDirectory(build, "delivery-")
    val base = Files.createDirectories(root.resolve("base/src/main/assets"))
    val projects = sortedMapOf<String, Path>()
    for ((name, installed) in units) {
        val source = compiled.resolve(name)
        require(Files.isDirectory(source, NOFOLLOW_LINKS))
        require(Files.isRegularFile(source.resolve("manifest.tsv"), NOFOLLOW_LINKS))
        val assets = if (installed || (debug && !realDebugPacks)) base else {
            val project = Files.createDirectory(root.resolve(name))
            projects[":$name"] = project
            Files.writeString(project.resolve("build.gradle.kts"), """
                plugins { id("com.android.asset-pack") }
                assetPack {
                    packName.set("$name")
                    dynamicDelivery { deliveryType.set("on-demand") }
                }
            """.trimIndent() + "\n")
            project.resolve("src/main/assets")
        }
        val target = assets.resolve(name)
        Files.walk(source).use { paths ->
            for (path in paths.iterator()) {
                val output = target.resolve(source.relativize(path))
                if (Files.isDirectory(path, NOFOLLOW_LINKS)) Files.createDirectories(output)
                else {
                    require(Files.isRegularFile(path, NOFOLLOW_LINKS)) { path.toString() }
                    Files.copy(path, output)
                }
            }
        }
    }
    return GeneratedPacks(base, projects)
}
