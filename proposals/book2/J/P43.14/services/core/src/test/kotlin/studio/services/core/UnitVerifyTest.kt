package studio.services.core

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.platform.packs.*
import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.verifyUnit
import java.io.InputStream
import java.io.RandomAccessFile
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.security.MessageDigest

class UnitVerifyTest {
    @get:Rule val disk = TemporaryFolder()
    private val store get() = disk.root.toPath().resolve("store")
    private val root get() = store.resolve("1")
    private val edition = Edition("a", 1, Origin.Delivered)
    private val files = sortedMapOf<String, FileStamp>()
    private val source get() = DeliveredPacks(store, disk.root.toPath().resolve("kept"), edition, "s1", "u", files)
    private val corrupt = DeliveryFailure.Integrity

    private fun sha() = MessageDigest.getInstance("SHA-256")
    private fun hash(text: String) = sha().digest(text.encodeToByteArray()).toHexString()

    private fun stage(length: Int = 8, api: Int = 3, header: String = hash("data")): String {
        Files.createDirectories(root.resolve("packs"))
        Files.createDirectories(root.resolve("media"))
        val pack = "2|$api|$header|data"
        Files.writeString(root.resolve("packs/e2.pack"), pack)
        files["packs/e2.pack"] = FileStamp(pack.length.toLong(), hash(pack))
        val chunk = ByteArray(8192) { 33 }
        val digest = sha()
        Files.newOutputStream(root.resolve("media/a.ogg")).use { output ->
            for (start in 0 until length step chunk.size) {
                val bytes = minOf(length - start, chunk.size)
                output.write(chunk, 0, bytes)
                digest.update(chunk, 0, bytes)
            }
        }
        files["media/a.ogg"] = FileStamp(length.toLong(), digest.digest().toHexString())
        val manifest = buildString {
            for ((path, stamp) in files) appendLine("$path\t${stamp.bytes}\t${stamp.sha256}")
        }
        Files.writeString(root.resolve("manifest.tsv"), manifest)
        return hash(manifest)
    }

    /** Synthetic envelope checked independently of the file hash. */
    private fun inspect(episode: Int, input: InputStream): Int? {
        val parts = input.readNBytes(256).decodeToString().split('|')
        if (parts.size != 4 || parts[0] != episode.toString() || parts[2] != hash(parts[3])) return null
        return parts[1].toIntOrNull()
    }

    private fun verify(pin: String) = verifyUnit(root, pin, 2..3, ::inspect)

    @Test fun everyPayloadAndTheManifestAreCheckedBeforePublication() {
        for (name in listOf("packs/e2.pack", "media/a.ogg", "manifest.tsv")) {
            val pin = stage()
            RandomAccessFile(root.resolve(name).toFile(), "rw").use { file ->
                val byte = file.read()
                file.seek(0)
                file.write(byte xor 1)
            }
            assertEquals(corrupt, verify(pin))
            assertNull(source.installed(1))
            assertTrue(root.toFile().deleteRecursively())
            assertFalse(Files.exists(root))
        }
    }

    @Test fun interruptedPublicationCanBeVerifiedAgain() {
        stage()
        assertThrows(InterruptedException::class.java) {
            source.install(1) { _, pin ->
                assertNull(verify(pin))
                throw InterruptedException()
            }
        }
        assertNull(source.installed(1))
        assertNull(source.history(2))
        assertTrue(source.install(1) { _, pin -> verify(pin) == null })
        assertEquals(edition, source.installed(1))
    }

    @Test fun genuineManifestDoesNotExcuseBadHeaderOrEngine() {
        assertEquals(corrupt, verify(stage(header = hash("another"))))
        assertEquals(corrupt, verify(stage(api = 4)))
        assertEquals(corrupt, verify(stage(api = 1)))
        assertNull(verify(stage(api = 2)))
    }

    @Test fun missingExtraAndSymlinkedFilesFail() {
        val pin = stage()
        val extra = Files.writeString(root.resolve("extra"), "x")
        assertEquals(corrupt, verify(pin))
        Files.delete(extra)
        val media = root.resolve("media/a.ogg")
        Files.delete(media)
        assertEquals(corrupt, verify(pin))
        val alias = Files.writeString(store.resolve("alias"), "!".repeat(8))
        Files.createSymbolicLink(media, alias)
        assertEquals(corrupt, verify(pin))
    }

    @Test fun aRepinnedMalformedTableCannotBypassCanonicalOrderingAndSizes() {
        val pin = stage()
        val manifest = root.resolve("manifest.tsv")
        val table = Files.readString(manifest)
        val rows = table.lines()
        for (bad in listOf(
            table.dropLast(1), table.replace("\t8\t", "\t08\t"), table.replace("\t8\t", "\t7\t"),
            table.replace("media/", "media/../media/"), "${rows[1]}\n${rows[0]}\n", table + rows[1] + "\n",
            table.replace("media/a.ogg", "media/" + "x".repeat(5000)),
        )) {
            Files.writeString(manifest, bad)
            assertEquals(corrupt, verify(hash(bad)))
        }
        Files.writeString(manifest, table)
        assertEquals(corrupt, verify("f".repeat(64)))
        assertNull(verify(pin))
    }

    @Test fun prematureHeaderSuccessAndIOFailureCannotActivate() {
        val pin = stage()
        assertEquals(corrupt, verifyUnit(root, pin, 2..3) { _, _ -> 2 })
        assertEquals(DeliveryFailure.Store, verifyUnit(root, pin, 2..3) { _, _ -> throw java.io.IOException() })
        assertNull(source.installed(1))
    }

    @Test fun twelveMillionBytesWithBoundedJvmAllocations() {
        val bean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        assertTrue(bean.isThreadAllocatedMemoryEnabled)
        assertNull(verify(stage()))
        val pin = stage(length = 12_000_000)
        val before = bean.currentThreadAllocatedBytes
        val result = verify(pin)
        val bytes = bean.currentThreadAllocatedBytes - before
        println("12,000,000-byte payload, checking thread allocated $bytes bytes")
        assertNull(result)
        assertTrue(bytes in 1 until 2_000_000L)
    }
}
