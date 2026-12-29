import java.nio.file.Files
import java.nio.file.Path
import studio.script.compiler.delivery.*
import studio.script.compiler.report.MediaBudget
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DeliveryPacksPluginTest {
    @get:Rule val temp = TemporaryFolder()
    private val pair = listOf(CompiledUnit("x_e1", true, listOf(1)), CompiledUnit("x_e2", false, listOf(2)))

    private fun generateDeliveryPacks(
        build: Path, compiled: Path, units: List<CompiledUnit>, debug: Boolean, realDebugPacks: Boolean = false
    ) = prepareDeliveryPacks(build, emptySet(), units, debug, realDebugPacks).also { it.populate(compiled, units) }

    private fun compile(units: List<CompiledUnit>) = temp.newFolder().toPath().also { root ->
        for ((id) in units) {
            val dir = Files.createDirectory(root.resolve(id))
            Files.writeString(Files.createDirectory(dir.resolve("packs")).resolve("a.pack"), id)
            Files.writeString(dir.resolve("manifest.tsv"), "packs/a.pack\t4\t${hash(id)}\n")
        }
    }

    private fun hash(data: String) = MessageDigest.getInstance("SHA-256").digest(data.encodeToByteArray()).toHexString()

    @Test fun settingsPrecedeCompilerAndConsumeItsActualFolders() {
        val root = temp.root.toPath()
        fun Cut.unit() = CompiledUnit(id, base, episodes)
        val planned = deliveryPlan(listOf(Declaration("demo", 3))).flatten().map { it.unit() }
        val settings = prepareDeliveryPacks(root, setOf(":app"), planned, false)
        check(settings.projects.keys == setOf(":demo_e2", ":demo_e3"))
        val packs = (1..3).associateWith { byteArrayOf(it.toByte()) }
        val budget = MediaBudget(packs.keys.associateWith { emptyList() })
        val (tree, cuts) = writeDeliveryUnits(listOf(Season("demo", packs, budget, emptyMap())), root)
        val actual = cuts.map { it.unit() }
        fun reject(changed: List<CompiledUnit>) {
            org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { settings.populate(tree, changed) }
        }
        reject(actual.dropLast(1))
        reject(actual.take(2) + actual.last().copy(base = true))
        reject(actual.take(2) + actual.last().copy(episodes = listOf(2)))
        settings.populate(tree, actual.reversed())
        for ((name, base, episodes) in actual) {
            val assets = if (base) settings.baseAssets
            else settings.projects.getValue(":$name").resolve("src/main/assets")
            val unit = assets.resolve(name)
            check(Files.mismatch(unit.resolve("manifest.tsv"), tree.resolve("$name/manifest.tsv")) == -1L)
            val n = episodes.single()
            check(Files.readAllBytes(unit.resolve("packs/e$n.pack")).contentEquals(packs.getValue(n)))
        }
    }

    @Test fun occupiedProjectsAndTheirParentsCannotBeReplaced() {
        val root = temp.root.toPath()
        for (occupied in listOf(":x_e2", ":x_e2:child")) {
            org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
                prepareDeliveryPacks(root, setOf(occupied), pair, false)
            }
        }
        check(Files.list(root).use { it.count() } == 0L)
        check(prepareDeliveryPacks(root, setOf(":x_e2"), pair, true).projects.isEmpty())
    }

    @Test fun releaseProjectsMatchBundleProjection() {
        val generated = generateDeliveryPacks(temp.root.toPath(), compile(pair), pair, false)
        val project = generated.projects.getValue(":x_e2")
        check(generated.projects.size == 1)
        val script = Files.readString(project.resolve("build.gradle.kts"))
        check("com.android.asset-pack" in script && "packName.set(\"x_e2\")" in script && "on-demand" in script)
        val zip = temp.newFile()
        ZipOutputStream(zip.outputStream()).use { out ->
            for ((module, assets) in mapOf("base" to generated.baseAssets, "x_e2" to project.resolve("src/main/assets"))) {
                out.putNextEntry(ZipEntry("$module/manifest/AndroidManifest.xml"))
                out.write(module.encodeToByteArray())
                out.closeEntry()
                Files.walk(assets).use { paths ->
                    for (path in paths.filter { Files.isRegularFile(it) }.iterator()) {
                        out.putNextEntry(ZipEntry("$module/assets/${assets.relativize(path)}"))
                        Files.copy(path, out)
                        out.closeEntry()
                    }
                }
            }
        }
        val cuts = pair.map { (id, installed) ->
            DeliveryCut(id, installed, mapOf("packs/a.pack" to hash(id),
                "manifest.tsv" to hash("packs/a.pack\t4\t${hash(id)}\n")))
        }
        bundleCheck(zip, cuts, zip.length(), { it.decodeToString() == "x_e2" }, { false })
    }

    @Test fun debugDefaultsToBaseAndExplicitSwitchRestoresRealLayout() {
        val root = temp.root.toPath()
        val input = compile(pair)
        val debug = generateDeliveryPacks(root, input, pair, true)
        check(debug.projects.isEmpty())
        for ((name) in pair) check(Files.readString(debug.baseAssets.resolve("$name/packs/a.pack")) == name)
        val switched = generateDeliveryPacks(root, input, pair, true, realDebugPacks = true)
        check(switched.projects.keys == setOf(":x_e2"))
        check(!Files.exists(switched.baseAssets.resolve("x_e2")))
    }

    @Test fun changingCutAddsThenDropsProjectWithoutStaleContent() {
        val three = pair + CompiledUnit("x_e3", false, listOf(3))
        val root = temp.root.toPath()
        val first = generateDeliveryPacks(root, compile(three), three.reversed(), false)
        val second = generateDeliveryPacks(root, compile(pair), pair, false)
        check(first.projects.keys.toList() == listOf(":x_e2", ":x_e3"))
        check(second.projects.keys == setOf(":x_e2"))
        check(!Files.exists(second.projects.getValue(":x_e2").resolveSibling("x_e3")))
    }

    @Test fun invalidInputsCannotReplaceEarlierBuild() {
        val source = compile(pair)
        val earlier = generateDeliveryPacks(temp.root.toPath(), source, pair, false)
        fun reject(units: List<CompiledUnit>) {
            try {
                generateDeliveryPacks(temp.root.toPath(), source, units, false)
                error("accepted $units")
            } catch (_: IllegalArgumentException) { }
        }
        reject(pair.take(1))
        reject(pair + pair.first())
        for (id in listOf("base", "../x", "x\"")) reject(pair + CompiledUnit(id, false, listOf(3)))
        Files.createSymbolicLink(source.resolve("x_e2/link"), source.resolve("x_e1"))
        reject(pair)
        Files.delete(source.resolve("x_e2/link"))
        Files.delete(source.resolve("x_e2/manifest.tsv"))
        reject(pair)
        val previous = earlier.projects.getValue(":x_e2").resolve("src/main/assets/x_e2/manifest.tsv")
        check(Files.readString(previous) == "packs/a.pack\t4\t${hash("x_e2")}\n")
    }
}
