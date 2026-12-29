import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DeliveryPacksPluginTest {
    @get:Rule val temp = TemporaryFolder()
    private val pair = listOf(CompiledUnit("x_e1", true), CompiledUnit("x_e2", false))

    private fun compile(units: List<CompiledUnit>) = temp.newFolder().toPath().also { root ->
        for ((id) in units) {
            val dir = Files.createDirectory(root.resolve(id))
            Files.writeString(Files.createDirectory(dir.resolve("packs")).resolve("a.pack"), id)
            Files.writeString(dir.resolve("manifest.tsv"), "packs/a.pack\t4\t${hash(id)}\n")
        }
    }

    private fun hash(data: String) = MessageDigest.getInstance("SHA-256").digest(data.encodeToByteArray()).toHexString()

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
        val three = pair + CompiledUnit("x_e3", false)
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
        for (id in listOf("base", "../x", "x\"")) reject(pair + CompiledUnit(id, false))
        Files.createSymbolicLink(source.resolve("x_e2/link"), source.resolve("x_e1"))
        reject(pair)
        Files.delete(source.resolve("x_e2/link"))
        Files.delete(source.resolve("x_e2/manifest.tsv"))
        reject(pair)
        val previous = earlier.projects.getValue(":x_e2").resolve("src/main/assets/x_e2/manifest.tsv")
        check(Files.readString(previous) == "packs/a.pack\t4\t${hash("x_e2")}\n")
    }
}
