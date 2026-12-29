package studio.buildcheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.zip.Adler32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

private const val REPORT = "studio/engine/query/RouteReport"
private const val CLI = "studio/script/cli/SaveRoute"
private const val NEAR = "studio/engine/query/RouteReportTest"
private const val RENAMED = "a/b"
private const val APP = "studio.app.Sample -> a.b:\n"
private val manifest = "AndroidManifest.xml" to byteArrayOf(1)

// Synthetic class definitions without methods. Other type IDs are deliberately references only.
private fun dex(vararg names: String, references: List<String> = emptyList()): ByteArray {
    val types = (names.toList() + references + "java/lang/Object").distinct().sorted()
    val descriptors = types.map { "L$it;".toByteArray() }
    val strings = 112
    val ids = strings + types.size * 4
    val classes = ids + types.size * 4
    val data = classes + names.size * 32
    val map = (data + descriptors.sumOf { it.size + if (it.size < 128) 2 else 3 } + 3) and -4
    val out = ByteBuffer.allocate(map + 4 + 6 * 12).order(ByteOrder.LITTLE_ENDIAN)
    out.put("dex\n039\u0000".toByteArray())
    out.position(32)
    out.putInt(out.capacity()).putInt(112).putInt(0x12345678)
    out.position(52)
    out.putInt(map).putInt(types.size).putInt(strings).putInt(types.size).putInt(ids)
    out.position(96)
    out.putInt(names.size).putInt(classes).putInt(out.capacity() - data).putInt(data)
    for ((i, name) in names.sorted().withIndex()) {
        out.position(classes + i * 32)
        out.putInt(types.indexOf(name)).putInt(1).putInt(types.indexOf("java/lang/Object")).putInt(0).putInt(-1)
    }
    out.position(data)
    for ((i, name) in descriptors.withIndex()) {
        out.putInt(strings + i * 4, out.position())
        out.putInt(ids + i * 4, i)
        if (name.size >= 128) out.put((name.size or 128).toByte()).put((name.size shr 7).toByte())
        else out.put(name.size.toByte())
        out.put(name).put(0)
    }
    out.position(map)
    out.putInt(6)
    fun item(kind: Int, count: Int, offset: Int) {
        out.putInt(kind).putInt(count).putInt(offset)
    }
    item(0, 1, 0)
    item(1, types.size, strings)
    item(2, types.size, ids)
    item(6, names.size, classes)
    item(0x2002, types.size, data)
    item(0x1000, 1, map)
    val bytes = out.array()
    val signature = MessageDigest.getInstance("SHA-1").digest(bytes.copyOfRange(32, bytes.size))
    signature.copyInto(bytes, 12)
    out.putInt(8, Adler32().apply { update(bytes, 12, bytes.size - 12) }.value.toInt())
    return bytes
}

class RouteClassAuditTest {
    @get:Rule val folder = TemporaryFolder()

    private fun archive(kind: String, vararg entries: Pair<String, ByteArray>): Path {
        val file = Files.createTempFile(folder.root.toPath(), "sample", ".$kind")
        ZipOutputStream(Files.newOutputStream(file)).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return file
    }

    private fun mapping(text: String = APP) = Files.writeString(folder.newFile().toPath(), text)

    private fun compiled(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/$name.class")).use { it.readBytes() }

    private fun apk(vararg extra: Pair<String, ByteArray>): Path =
        archive("apk", manifest, "classes.dex" to dex(RENAMED), *extra)

    private fun rejects(vararg archives: Path, mapping: Path? = null, owner: String? = null) {
        val error = assertThrows(IllegalArgumentException::class.java) { auditRouteClasses(archives.toList(), mapping) }
        if (owner != null) assertEquals("P35.14 developer class in release: $owner", error.message)
    }

    @Test fun everyDeveloperOutputIsExcludedEvenWhenAloneInALaterJar() {
        val clean = archive("jar", "$NEAR.class" to compiled(NEAR))
        val entryUrl = checkNotNull(javaClass.getResource("/$REPORT.class"))
        val archiveUrl = (entryUrl.openConnection() as java.net.JarURLConnection).jarFileURL
        ZipFile(Path.of(archiveUrl.toURI()).toFile()).use { zip ->
            val outputs = zip.entries().asSequence().filter {
                it.name.endsWith(".class") && it.name != "$NEAR.class" &&
                    (it.name.startsWith("studio/engine/query/") || it.name.startsWith("studio/script/cli/"))
            }.toList()
            assertEquals(19, outputs.size)
            for (entry in outputs) {
                val bad = archive("jar", entry.name to zip.getInputStream(entry).use { it.readBytes() })
                val owner = if (entry.name == "$CLI.class") CLI else REPORT
                rejects(clean, bad, owner = owner)
            }
        }
    }

    @Test fun classIdentityComesFromThisClassIncludingVersionedAndRelabelledEntries() {
        rejects(archive("jar", "other.class" to compiled(REPORT)), owner = REPORT)
        rejects(archive("jar", "META-INF/versions/17/$CLI.class" to compiled(CLI)), owner = CLI)
        rejects(archive("jar", "$REPORT.class" to compiled(NEAR)))
    }

    @Test fun nearNamesAndReferencesAreNotDefinitions() {
        val jar = archive("jar", "$NEAR.class" to compiled(NEAR), "notice" to CLI.toByteArray())
        val dex = dex(NEAR, RENAMED, "elsewhere/SaveRoute", references = listOf(REPORT, CLI))
        val apk = archive("apk", manifest, "classes.dex" to dex)
        assertEquals(4, auditRouteClasses(listOf(jar, apk), mapping()))
    }

    @Test fun oneBadDefinitionInSecondaryDexStopsTheWholeScan() {
        for (owner in listOf(REPORT, CLI)) {
            for (suffix in listOf("", "\$Inner", "Kt", "Kt\$main\$1", "\$" + "x".repeat(150))) {
                val bad = apk("classes2.dex" to dex("other/A", owner + suffix, "other/Z"))
                rejects(bad, mapping = mapping(), owner = owner)
            }
        }
    }

    @Test fun allBundleModulesAreChecked() {
        val primary = "base/dex/classes.dex" to dex(RENAMED)
        val base = "base/manifest/AndroidManifest.xml" to manifest.second
        val bundle = archive("aab", base, primary, "extra/dex/classes.dex" to dex("other/A"))
        assertEquals(3, auditRouteClasses(listOf(apk(), bundle), mapping()))
        val bad = archive("aab", base, primary, "extra/dex/classes3.dex" to dex(CLI))
        rejects(apk(), bad, mapping = mapping(), owner = CLI)
    }

    @Test fun mappingFindsRenamedSurvivorsWithoutAnyCleartextDescriptor() {
        for (owner in listOf(REPORT, CLI)) {
            val original = owner.replace('/', '.')
            val renamed = apk("classes2.dex" to dex("x/y"))
            rejects(renamed, mapping = mapping(APP + "$original\$Inner -> x.y:\n"), owner = owner)
        }
    }

    @Test fun indentedClassAndQualifiedMethodRecordsCannotHideTheDeveloperOwner() {
        val original = REPORT.replace('/', '.')
        rejects(apk(), mapping = mapping(APP + "    $original -> x.y:\n"), owner = REPORT)
        rejects(apk(), mapping = mapping(APP + "    1:1:void $original.render():8:8 -> a\n"), owner = REPORT)
        assertEquals(1, auditRouteClasses(listOf(apk()), mapping(APP + "    void render($original) -> a\n")))
    }

    @Test fun absentMalformedOrUnrelatedMappingCannotClearAnAndroidArtifact() {
        val sample = apk()
        rejects(sample)
        for (text in listOf("", "# only", "other.Name -> a.b:", "studio.App -> z:", APP + "studio.Bad -> :")) {
            rejects(sample, mapping = mapping(text))
        }
    }

    @Test fun missingPrimaryDexOrManifestCannotPassWithOthersPresent() {
        val primary = "classes.dex" to dex(RENAMED)
        rejects(archive("apk", primary), mapping = mapping())
        rejects(archive("apk", manifest, "classes2.dex" to primary.second), mapping = mapping())
        rejects(archive("aab", manifest, primary), mapping = mapping())
        rejects(archive("jar", primary))
    }

    @Test fun badHeadersAndIndicesDoNotCountAsEmptySecondaryDex() {
        val bytes = dex(REPORT)
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        for (offset in listOf(0, 4, 32, 36, 40, 56, 60, 64, 68, 96, 100, 104, 108, data.getInt(100))) {
            val corrupt = bytes.copyOf()
            ByteBuffer.wrap(corrupt).putInt(offset, Int.MAX_VALUE)
            rejects(apk("classes2.dex" to corrupt), mapping = mapping())
        }
        for (size in listOf(0, 7, 111, bytes.size - 1)) {
            rejects(apk("classes2.dex" to bytes.copyOf(size)), mapping = mapping())
        }
    }

    @Test fun missingEmptyOrMalformedInputsNeverProduceSuccess() {
        rejects()
        rejects(folder.root.toPath().resolve("missing.jar"))
        rejects(archive("jar", "notice" to byteArrayOf(1)))
        rejects(archive("zip", "$NEAR.class" to compiled(NEAR)))
        val bytes = compiled(NEAR)
        for (size in listOf(0, 4, 10, 30, 100)) {
            rejects(archive("jar", "$NEAR.class" to bytes.copyOf(size)))
        }
    }
}
