package studio.script.model.seal

import org.junit.Test
import studio.kernel.Hash
import studio.kernel.TitleId
import java.io.IOException
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class SealedFolderTest {
    private val random = SecureRandom()
    private val title = TitleId("mini")
    private val signer = keys()
    private val trusted = assertNotNull(TrustedKeys.read(assertNotNull(TrustedKeys.line(signer.public))))
    private val plain =
        mapOf(
            "index.json" to """{"files":[],"title":"mini"}""".encodeToByteArray(),
            "title.pack" to "names and faces".encodeToByteArray(),
            "s1/e01.pack" to "the first day".encodeToByteArray(),
            "assets/a1" to "a photograph".encodeToByteArray(),
        )
    private val slots =
        mapOf("index.json" to "title", "title.pack" to "title", "s1/e01.pack" to "s1/e01", "assets/a1" to "s1/e01")
    private val ring = KeyRing(slots.values.toSet().associateWith { bytes(SealedPack.KEY_BYTES) })
    private val place = DoorPlace(title, FIRST, BuildMark.create(bytes(BuildMark.LENGTH)))
    private val doorKey = bytes(SealedPack.KEY_BYTES)

    private fun bytes(size: Int) = ByteArray(size).also(random::nextBytes)

    private fun keys() =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    private fun statement(
        files: Map<String, ByteArray>,
        doors: List<Door>,
    ) = SealStatement(
        title,
        FIRST,
        Hash.sha256(files.getValue("index.json")).hex,
        Hash.sha256(SealStatement.list(files)).hex,
        listOf("s1/e01"),
        "en",
        doors,
    )

    private fun signed(
        files: Map<String, ByteArray>,
        doors: List<Door> = emptyList(),
    ): Map<String, ByteArray> {
        val statement = statement(files, doors).encode()
        return files + mapOf("seal.json" to statement, "seal.sig" to PackSignature.sign(statement, signer).encode())
    }

    private val files =
        plain.entries.associate { (path, bytes) ->
            val slot = slots.getValue(path)
            ring.place(path) to
                SealedPack.seal(bytes, slot, assertNotNull(ring[slot]), bytes(SealedPack.NONCE), title, path)
        }

    private fun sealed(files: Map<String, ByteArray> = this.files) =
        signed(files, listOf(ring.wrap(place, doorKey, bytes(SealedPack.NONCE))))

    private fun open(
        files: Map<String, ByteArray>,
        keys: TrustedKeys? = trusted,
        key: ByteArray? = doorKey,
        id: TitleId = title,
    ) = SealedFolder(id, keys) { files[it] ?: throw IOException("No $it") }.open { key }

    private fun fault(
        files: Map<String, ByteArray>,
        keys: TrustedKeys? = trusted,
        id: TitleId = title,
    ) = assertIs<SealVerdict.Refused>(open(files, keys, id = id)).why

    @Test
    fun aSealedFolderReadsLikeThePlainOne() {
        val files = sealed()
        val verdict = assertIs<SealVerdict.Open>(open(files))
        for ((path, bytes) in plain) assertContentEquals(bytes, verdict.read(path), path)
        assertEquals(listOf("s1/e01"), verdict.statement?.episodes)
        assertFailsWith<IOException> { verdict.read("s1/e02.pack") }
    }

    /** Whoever guesses what a short paper says, or owns the same picture, could prove it with a digest. */
    @Test
    fun nobodyWithoutAnInvitationFindsTheDigestOfAPlainFile() {
        val build = sealed() + ("seal.files" to SealStatement.list(files))
        val all = build.map { (path, bytes) -> path + bytes.toString(Charsets.ISO_8859_1) }.joinToString("\n")
        for ((path, bytes) in plain) {
            val digest = Hash.sha256(bytes).hex
            assertFalse(digest in all || digest.hexToByteArray().toString(Charsets.ISO_8859_1) in all, path)
        }
        assertFalse("assets/a1" in all)
        assertContentEquals(plain["assets/a1"], assertIs<SealVerdict.Open>(open(build)).read("assets/a1"))
    }

    /** By a name that anybody can work out, whoever owns the picture could still prove that it is in here. */
    @Test
    fun aPictureHasAnotherNameInEveryBuild() {
        val next = KeyRing(ring.slots.associateWith { bytes(SealedPack.KEY_BYTES) })
        assertNotEquals(ring.place("assets/a1"), next.place("assets/a1"))
        assertEquals("s1/e01.pack", ring.place("s1/e01.pack"))
    }

    /** A delivery may give its files other names. What counts is the path by which the title asks for them. */
    @Test
    fun aFileMayLieUnderAnotherNameOnTheDisk() {
        fun name(path: String) = "unit-" + path.replace('/', '.')

        val disk = sealed().mapKeys { (path, _) -> name(path) }
        val folder = SealedFolder(title, trusted) { path -> disk[name(path)] ?: throw IOException("No $path") }
        val verdict = assertIs<SealVerdict.Open>(folder.open { doorKey })
        for ((path, bytes) in plain) assertContentEquals(bytes, verdict.read(path), path)
    }

    @Test
    fun withoutTrustedKeysEverythingIsAsItWas() {
        val verdict = assertIs<SealVerdict.Open>(open(plain, keys = null))
        assertNull(verdict.statement)
        for ((path, bytes) in plain) assertSame(bytes, verdict.read(path))
    }

    @Test
    fun aReleaseIsSignedAndNeedsNoInvitation() {
        val verdict = assertIs<SealVerdict.Open>(open(signed(plain), key = null))
        for ((path, bytes) in plain) assertContentEquals(bytes, verdict.read(path))
    }

    @Test
    fun aLockedFolderGivesNothingButItsStatement() {
        for (key in listOf(null, bytes(SealedPack.KEY_BYTES))) {
            assertEquals(FIRST, assertIs<SealVerdict.Locked>(open(sealed(), key = key)).statement.doors.size)
        }
    }

    @Test
    fun everyTamperingMeetsItsOwnWall() {
        val files = sealed()
        val other = keys()
        val statement = files.getValue("seal.json")
        assertEquals(SealFault.UNSIGNED, fault(plain))
        assertEquals(SealFault.UNSIGNED, fault(files - "seal.sig"))
        assertEquals(
            SealFault.UNKNOWN_KEY,
            fault(files + ("seal.sig" to PackSignature.sign(statement, other).encode())),
        )
        assertEquals(SealFault.UNKNOWN_KEY, fault(files, TrustedKeys.NOBODY))
        assertEquals(SealFault.BAD_SIGNATURE, fault(files + ("seal.json" to statement(files, emptyList()).encode())))
        assertEquals(SealFault.BAD_SIGNATURE, fault(files + ("seal.sig" to statement)))
        assertEquals(SealFault.WRONG_INDEX, fault(files + ("index.json" to plain.getValue("title.pack"))))
        // Signed as it is, and in clear: such a build would give every digest away.
        val clear = sealed(this.files + ("index.json" to plain.getValue("index.json")))
        assertEquals(SealFault.WRONG_INDEX, fault(clear))
        // Before he types his code he hears that the build is damaged, and not after it.
        val damaged = files + ("index.json" to plain.getValue("title.pack"))
        assertEquals(SealFault.WRONG_INDEX, assertIs<SealVerdict.Refused>(open(damaged, key = null)).why)
        assertEquals(SealFault.WRONG_TITLE, fault(files, id = TitleId("other")))
    }

    /** Nobody may show one index to the check and another one to the reader. */
    @Test
    fun theIndexThatWasCheckedIsTheOneThatIsRead() {
        for (files in listOf(sealed(), signed(plain))) {
            val later = files.toMutableMap()
            val verdict = assertIs<SealVerdict.Open>(open(later))
            later["index.json"] = bytes(SealedPack.NONCE)
            assertContentEquals(plain["index.json"], verdict.read("index.json"))
        }
    }

    @Test
    fun aFileThatIsNotTheSealedOneIsNotRead() {
        val files = sealed()
        val day = "s1/e01.pack"
        val whole = files.getValue(day)
        val strange = KeyRing(ring.slots.associateWith { bytes(SealedPack.KEY_BYTES) })
        val broken =
            mapOf(
                "plain" to plain.getValue(day),
                "of another path" to files.getValue("title.pack"),
                "cut" to whole.copyOf(whole.size.dec()),
                "of another edition" to
                    SealedPack.seal(
                        whole,
                        "s1/e01",
                        assertNotNull(strange["s1/e01"]),
                        bytes(SealedPack.NONCE),
                        title,
                        day,
                    ),
                "of an unknown slot" to
                    SealedPack.seal(
                        whole,
                        "s1/e09",
                        assertNotNull(ring["s1/e01"]),
                        bytes(SealedPack.NONCE),
                        title,
                        day,
                    ),
            )
        for ((name, bytes) in broken) {
            assertNull(assertIs<SealVerdict.Open>(open(files + (day to bytes))).read(day), name)
        }
    }

    private companion object {
        const val FIRST = 1
    }
}
