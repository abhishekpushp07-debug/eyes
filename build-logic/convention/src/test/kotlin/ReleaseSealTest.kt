import ReleaseArchiveFixture.DAYS
import ReleaseArchiveFixture.EPISODE
import ReleaseArchiveFixture.ROOT_PACK
import ReleaseArchiveFixture.archive
import ReleaseArchiveFixture.assetPath
import ReleaseArchiveFixture.payloads
import ReleaseArchiveFixture.sha256
import ReleaseArchiveFixture.writeArchive
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

private const val ID = "harbour"
private const val PANEL = "panel.json"
private const val STATEMENT = "seal.json"
private const val SIGNATURE = "seal.sig"
private const val FILES = "seal.files"
private const val INDEX = "index.json"
private const val KEYS = "assets/seal/keys.txt"

/** Of AES-256-GCM. What lies between them is noise to whoever has no key, and to this check too. */
private const val NONCE = 12
private const val TAG = 16
private const val VERSION: Byte = 2
private const val FIRST = 1
private const val KEY_NAME = 16

class ReleaseSealTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val signer = keys()
    private val plain = payloads(ID) + (PANEL to "[]".encodeToByteArray())
    private val folder = sealed()
    private val trusted = line(signer) + "\n"
    private val task by lazy {
        val project = ProjectBuilder.builder().withProjectDir(temp.root).build()
        project.tasks.register("inspect", CheckReleaseContentsTask::class.java).get().apply {
            mapping.set(temp.root.resolve("mapping").apply { writeText("") })
            seed.set(temp.root.resolve("seed").apply { writeText(ID) })
            requestedTitles.set(setOf(ID))
        }
    }

    @Test
    fun aWholeSealedTitlePassesInAnyOrder() {
        inspect(folder)
        inspect(folder.toList().asReversed().toMap())
        inspect(folder, "# the next one waits\n${line(keys())}\n$trusted")
        inspect(sealed(plain - PANEL))
        val shared = plain.keys.single { it.startsWith("assets/") }
        inspect(sealed(slots = mapOf(shared to "title")))
    }

    @Test
    fun aMissingPartOfTheSealIsRefused() {
        assertEquals("a sealed title without keys.txt", refusal(folder, null))
        assertEquals("a sealed title without seal.sig", refusal(folder - SIGNATURE))
        assertEquals("a sealed title without seal.files", refusal(folder - FILES))
        // Without the statement it is an ordinary title, and its packs are no packs.
        assertEquals("invalid pack envelope", refusal(folder - STATEMENT))
        assertEquals("missing title metadata", refusal(folder - INDEX))
    }

    @Test
    fun onlyAKeyOfTheListVouchesAndOnlyForWhatItSigned() {
        val unsigned = "a seal that no listed key has signed"
        val changed = plainStatement(folder).replace("\"version\":1", "\"version\":2")
        assertNotEquals(plainStatement(folder), changed)
        assertEquals(unsigned, refusal(folder, line(keys())))
        assertEquals(unsigned, refusal(folder + (STATEMENT to changed.encodeToByteArray())))
        assertEquals(unsigned, refusal(folder + (SIGNATURE to "no signature".encodeToByteArray())))
        val strange = sign(folder.getValue(STATEMENT), keys()).decodeToString().substringAfter(' ')
        val name = folder.getValue(SIGNATURE).decodeToString().substringBefore(' ')
        assertEquals(unsigned, refusal(folder + (SIGNATURE to "$name $strange".encodeToByteArray())))
        val other = line(keys("secp384r1"))
        for (list in listOf("no key", "$trusted\nno key", trusted.drop(FIRST), trusted + other)) {
            assertEquals("a list of keys the app cannot read", refusal(folder, list))
        }
        assertEquals("an empty list of keys", refusal(folder, "# later\n"))
    }

    @Test
    fun theStatementIsAboutThisTitleTheseFilesAndTheseEpisodes() {
        val other = sealed(plain + (DAYS to ReleaseArchiveFixture.days(ReleaseArchiveFixture.EPOCH_DAY.inc())))
        assertEquals("a seal for another list of files", refusal(folder + (FILES to other.getValue(FILES))))
        assertEquals("a seal for another index", refusal(sealed(index = sha256(plain.getValue(DAYS)))))
        assertEquals("a seal for another title", refusal(sealed(title = "island")))
        assertEquals("a seal for other episodes", refusal(sealed(episodes = listOf("s1/e01", "s1/e02"))))
        assertEquals("a signed title that is not sealed", refusal(sealed(doors = "")))
    }

    @Test
    fun everySignedFileIsThereSealedAndNoOther() {
        val others = "other sealed files than were signed"
        val asset = plain.keys.single { it.startsWith("assets/") }
        for (path in plain.keys + INDEX) {
            val missing = if (path in setOf(ROOT_PACK, DAYS, INDEX)) "missing title metadata" else others
            assertEquals(path, missing, refusal(folder - path))
            val bytes = plain[path] ?: ReleaseArchiveFixture.index(ID, ReleaseArchiveFixture.inventory(plain))
            assertEquals(path, "a file of a sealed title that is not sealed", refusal(folder + (path to bytes)))
            val changed = folder.getValue(path).let { it.dropLast(FIRST).toByteArray() + it.last().inc() }
            assertEquals(path, others, refusal(folder + (path to changed)))
        }
        assertEquals(others, refusal(folder + ("assets/stray" to folder.getValue(asset))))
        val signed = sealed(plain + ("notes.txt" to plain.getValue(PANEL)))
        assertEquals("an unexpected file in a sealed title", refusal(signed))
    }

    @Test
    fun eachFileIsSealedWithTheKeyOfItsOwnSlot() {
        val wrong = "a file sealed with the key of another"
        for (path in listOf(
            ROOT_PACK,
            DAYS,
            PANEL,
            INDEX,
        )) {
            assertEquals(wrong, refusal(sealed(slots = mapOf(path to "s1/e01"))))
        }
        assertEquals(wrong, refusal(sealed(slots = mapOf(EPISODE to "title"))))
        assertEquals(wrong, refusal(sealed(slots = mapOf(plain.keys.single { it.startsWith("assets/") } to "s1/e02"))))
        assertEquals("a file sealed for no known slot", refusal(sealed(slots = mapOf(DAYS to "../title"))))
    }

    @Test
    fun noPlainPackLiesAnywhereBesideASealedTitle() {
        task.requestedTitles.set(setOf(ID, "island"))
        val both = archive(mapOf(ID to plain, "island" to payloads("island")))
        val mixed = both.filterKeys { !it.startsWith("$ID/") } + folder.mapKeys { "$ID/${it.key}" }
        val apk = mixed.mapKeys { "assets/titles/${it.key}" } + (KEYS to trusted.encodeToByteArray())
        assertEquals("a plain pack beside a sealed title", refusal { inspectApk(apk) })
        task.sealedBuild.set(true)
        assertEquals("an open title in a sealed build", refusal { inspectApk(apk) })
        task.sealedBuild.set(false)
        task.requestedTitles.set(setOf(ID))
        val pack = mapOf("assets/spare/e01.pack" to plain.getValue(EPISODE))
        assertEquals("a plain pack beside a sealed title", refusal { inspectApk(apk(folder) + pack) })
    }

    @Test
    fun aSealedTitleGoesIntoABundleOnlyWhenTheBuildWasGivenOne() {
        assertEquals("a sealed title in a public bundle", refusal { inspectBundle(apk(folder)) })
        task.sealedBuild.set(true)
        inspectBundle(apk(folder))
        // Every rule of the APK holds here too.
        val pack = plain.getValue(EPISODE)
        val spare = mapOf("assets/spare/e01.pack" to pack)
        assertEquals("a plain pack beside a sealed title", refusal { inspectBundle(apk(folder) + spare) })
        val open = refusal { inspectBundle(apk(folder + (EPISODE to pack))) }
        assertEquals("a file of a sealed title that is not sealed", open)
        assertEquals("a sealed title without keys.txt", refusal { inspectBundle(apk(folder, null)) })
        val stranger = refusal { inspectBundle(apk(folder, line(keys()))) }
        assertEquals("a seal that no listed key has signed", stranger)
        assertEquals("missing title metadata", refusal { inspectBundle(apk(folder - INDEX)) })
    }

    @Test
    fun aSealedBuildHoldsNoOpenTitle() {
        task.sealedBuild.set(true)
        inspect(folder)
        val open = archive(mapOf(ID to plain - PANEL)).mapKeys { "assets/titles/${it.key}" }
        for (inspect in listOf(::inspectApk, ::inspectBundle)) {
            assertEquals("an open title in a sealed build", refusal { inspect(open) })
        }
    }

    /** What only a sealed title may hold does not slip into an ordinary one. */
    @Test
    fun theRepliesOfTheWriterNeverStandInAnOpenTitle() {
        val open = archive(mapOf(ID to plain)).mapKeys { "assets/titles/${it.key}" }
        assertEquals("unexpected indexed path", refusal { inspectApk(open) })
        inspectApk(archive(mapOf(ID to plain - PANEL)).mapKeys { "assets/titles/${it.key}" })
    }

    private fun refusal(
        files: Map<String, ByteArray>,
        list: String? = trusted,
    ) = refusal { inspect(files, list) }

    private fun refusal(inspect: () -> Unit): String? =
        assertThrows(GradleException::class.java) { inspect() }.message?.removePrefix("Release contains ")

    private fun inspect(
        files: Map<String, ByteArray>,
        list: String? = trusted,
    ) = inspectApk(apk(files, list))

    private fun apk(
        files: Map<String, ByteArray>,
        list: String? = trusted,
    ): Map<String, ByteArray> =
        files.mapKeys { "assets/titles/$ID/${it.key}" } + ("assets/titles/catalog" to "$ID\n".encodeToByteArray()) +
            listOfNotNull(list).associate { KEYS to it.encodeToByteArray() }

    private fun inspectApk(entries: Map<String, ByteArray>) {
        val packages = temp.root.resolve("packages").apply { mkdirs() }
        writeArchive(packages.resolve("release.apk"), entries)
        task.packages.set(packages)
        task.inspect()
    }

    private fun inspectBundle(entries: Map<String, ByteArray>) {
        val file = temp.root.resolve("release.aab")
        writeArchive(file, entries.mapKeys { "base/${it.key}" })
        task.packages.set(null as File?)
        task.bundle.set(file)
        task.inspect()
    }

    private fun plainStatement(files: Map<String, ByteArray>) = files.getValue(STATEMENT).decodeToString()

    private fun slot(path: String) = if (path == EPISODE || path.startsWith("assets/")) "s1/e01" else "title"

    /** What `studioc seal` writes, as far as somebody without a key can see. */
    private fun sealed(
        files: Map<String, ByteArray> = plain,
        title: String = ID,
        episodes: List<String> = listOf("s1/e01"),
        doors: String = """{"mark":"A","number":1}""",
        slots: Map<String, String> = emptyMap(),
        index: String? = null,
    ): Map<String, ByteArray> {
        val inside = files + (INDEX to ReleaseArchiveFixture.index(ID, ReleaseArchiveFixture.inventory(files)))
        val sealed = inside.mapValues { (path, bytes) -> seal(bytes, slots[path] ?: slot(path)) }
        val list = sealed.toSortedMap().entries.joinToString("") { (path, bytes) -> "${sha256(bytes)} $path\n" }
        val digests = """"files":"${sha256(list.encodeToByteArray())}","index":"${index ?: sha256(sealed.getValue(INDEX))}""""
        val days = episodes.joinToString(",") { "\"$it\"" }
        val statement = """{"doors":[$doors],"episodes":[$days],$digests,"title":"$title","version":1}""".encodeToByteArray()
        return sealed + (FILES to list.encodeToByteArray()) +
            mapOf(STATEMENT to statement, SIGNATURE to sign(statement, signer))
    }

    private fun seal(
        bytes: ByteArray,
        slot: String,
    ): ByteArray =
        "STSL".encodeToByteArray() + VERSION + slot.length.toByte() + slot.encodeToByteArray() +
            ByteArray(NONCE + bytes.size + TAG) { (it + bytes.contentHashCode()).toByte() }

    private fun sign(
        statement: ByteArray,
        keys: KeyPair,
    ): ByteArray {
        val body =
            Signature.getInstance("SHA256withECDSA").run {
                initSign(keys.private)
                update(statement)
                sign()
            }
        val name = sha256(keys.public.encoded).take(KEY_NAME)
        return "$name ${Base64.getEncoder().encodeToString(body)}\n".encodeToByteArray()
    }

    private fun line(keys: KeyPair): String = Base64.getEncoder().encodeToString(keys.public.encoded) + " # a name"

    private fun keys(curve: String = "secp256r1"): KeyPair =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec(curve)) }.generateKeyPair()
}
