import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

internal data class CompiledUnit(val name: String, val base: Boolean, val episodes: List<Int>)
internal data class GeneratedPacks(val baseAssets: Path, val projects: Map<String, Path>, val units: List<CompiledUnit>)

/** Settings phase. Discover projects from parsed declarations, before compile tasks run. */
internal fun prepareDeliveryPacks(
    build: Path,
    occupiedProjects: Set<String>,
    units: List<CompiledUnit>,
    debug: Boolean,
    realDebugPacks: Boolean = false,
): GeneratedPacks {
    require(units.size in 1..100 && units.any { it.base })
    val names = units.map { it.name }.toSet()
    require(names.size == units.size && names.all { it != "base" && it.matches(Regex("[a-z][a-z0-9_]*")) })
    val installedOnly = debug && !realDebugPacks
    val packs = units.filterNot { it.base || installedOnly }
    for (pack in packs) {
        val path = ":${pack.name}"
        require(occupiedProjects.none { it == path || it.startsWith("$path:") }) { "Project exists $path" }
    }
    val root = Files.createTempDirectory(build, "delivery-")
    val base = Files.createDirectories(root.resolve("base/src/main/assets"))
    val projects = sortedMapOf<String, Path>()
    for ((name) in packs) {
        val project = Files.createDirectory(root.resolve(name))
        projects[":$name"] = project
        Files.writeString(project.resolve("build.gradle.kts"), """
            plugins { id("com.android.asset-pack") }
            assetPack {
                packName.set("$name")
                dynamicDelivery { deliveryType.set("on-demand") }
            }
        """.trimIndent() + "\n")
    }
    return GeneratedPacks(base, projects, units.map { it.copy(episodes = it.episodes.toList()) })
}

/** Execution phase. Use one stable compiler tree and only package a successful copy. */
internal fun GeneratedPacks.populate(compiled: Path, actual: List<CompiledUnit>) {
    require(units.sortedBy { it.name } == actual.sortedBy { it.name }) { "Delivery plan changed" }
    require(Files.isDirectory(compiled, NOFOLLOW_LINKS))
    require(!baseAssets.toRealPath().startsWith(compiled.toRealPath()))
    val names = units.map { it.name }.toSet()
    require(Files.list(compiled).use { paths -> paths.map { it.fileName.toString() }.toList().toSet() } == names)
    for ((name) in units) {
        val source = compiled.resolve(name)
        require(Files.isDirectory(source, NOFOLLOW_LINKS))
        require(Files.isRegularFile(source.resolve("manifest.tsv"), NOFOLLOW_LINKS))
        val assets = projects[":$name"]?.resolve("src/main/assets") ?: baseAssets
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
}
