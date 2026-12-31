package studio.script.cli

import org.junit.Test
import studio.script.model.seal.BuildMark
import studio.script.model.seal.DoorPlace
import studio.script.model.seal.Invitation
import studio.script.model.seal.KeyRing
import studio.script.model.seal.SealStatement
import studio.script.model.seal.SealVerdict
import studio.script.model.seal.SealedFolder
import studio.script.model.seal.SealedPack
import studio.script.model.seal.TrustedKeys
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.Base64
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SealCommandTest {
    private val store = ThrowawayStore()
    private val invited = Invitation.create(DOOR, ByteArray(Invitation.RANDOM_BYTES) { it.toByte() })
    private val mark = BuildMark.create(ByteArray(BuildMark.LENGTH) { it.toByte() })
    private val title = PracticeTitle.folder.pack.manifest.id
    private val compiled = PracticeTitle.compiled()
    private val out = Files.createTempDirectory("sealed-")
    private val zeros = ByteArray(Invitation.RANDOM_BYTES)

    @Test
    fun whatWasSealedComesBackBitByBit() {
        val (code, printed) = run("s1/e01", doors("$DOOR ${mark.shown} ${invited.shown} # a guest"))
        assertEquals(SUCCESS, code, printed)
        assertFalse(invited.shown in printed || mark.shown in printed)
        val (released, slots) = PracticeTitle.folder.releasedThrough("s1/e01").run { folder to slots }
        val build = out.resolve("mini")
        val verdict = open(build) { invited }
        assertIs<SealVerdict.Open>(verdict)
        val inside = released.files + (INDEX to released.index())
        assertEquals(
            inside.keys.map(verdict.place).toSet() + setOf("seal.json", "seal.sig", "seal.files"),
            files(build),
        )
        for ((path, plain) in inside) {
            val sealed = Files.readAllBytes(build.resolve(verdict.place(path)))
            val slot = checkNotNull(SealedPack.read(sealed)).slot
            assertEquals(slots[path] ?: SealedPack.TITLE_SLOT, slot, path)
            assertEquals(SealedPack.sealedSize(plain.size.toLong(), slot), sealed.size.toLong())
            assertContentEquals(plain, verdict.read(path), path)
        }
        assertEquals(listOf("s1/e01"), verdict.statement?.episodes)
        assertEquals(PracticeTitle.folder.pack.manifest.locale, verdict.statement?.language)
        assertIs<SealVerdict.Locked>(open(build) { null })
    }

    @Test
    fun anOrdinaryReleaseIsSignedAndReadable() {
        val (code, printed) = run("s1/e02", "none")
        assertEquals(SUCCESS, code, printed)
        assertTrue(printed.startsWith("Signed, not sealed: s1/e01, s1/e02"), printed)
        val verdict = open(out.resolve("mini")) { null }
        assertIs<SealVerdict.Open>(verdict)
        for ((path, plain) in PracticeTitle.folder.files) assertContentEquals(plain, verdict.read(path), path)
    }

    /** Whoever has left still holds the keys of the builds he was let into. They must be worth nothing in the next one. */
    @Test
    fun aClosedDoorStaysClosedInTheNextBuild() {
        val released = PracticeTitle.folder.releasedThrough("s1/e02")
        val signer = SealedPractice.key()
        val staying = SealedPractice.guest
        val leaving = Guest(mark, invited)
        val first = released.seal(listOf(staying, leaving), signer)
        val second = released.seal(listOf(staying), signer)
        val held = checkNotNull(first.ring(leaving))
        val fresh = checkNotNull(second.ring(staying))
        assertEquals(setOf("title", "s1/e01", "s1/e02"), held.slots)
        assertEquals(held.slots, fresh.slots)
        val keys = (held.slots.map { held[it] } + fresh.slots.map { fresh[it] }).map { it?.toHexString() }
        assertEquals(keys, keys.distinct())
        assertNull(second.ring(leaving))
        for ((path, plain) in released.folder.files) {
            val pack = checkNotNull(SealedPack.read(second.getValue(fresh.place(path))))
            assertNull(pack.open(checkNotNull(held[pack.slot]), title, path), path)
            assertContentEquals(plain, pack.open(checkNotNull(fresh[pack.slot]), title, path), path)
        }
    }

    /**
     * The code of a guest closes his door in every build. Closed twice in the same way, two editions side by side would show
     * the keys of the next one to whoever holds those of the last.
     */
    @Test
    fun noDoorIsEverClosedTwiceInTheSameWay() {
        val released = PracticeTitle.folder.releasedThrough("s1/e01")
        val guests = listOf(SealedPractice.guest, Guest(mark, invited))
        val signer = SealedPractice.key()
        val builds =
            List(TWICE) {
                val statement = released.seal(guests, signer).getValue(SealStatement.FILE)
                checkNotNull(SealStatement.read(statement)).doors.map { Base64.getDecoder().decode(it.ring) }
            }
        val starts = builds.flatten().map { it.copyOf(RING_HEAD + SealedPack.NONCE).toHexString() }
        assertEquals(starts, starts.distinct())
        val nonces =
            List(TWICE) { released.seal(guests, signer).filterKeys { !it.startsWith("seal.") }.values }
                .flatten()
                .map { it.copyOfRange(SLOT_AT + checkNotNull(SealedPack.read(it)).slot.length, it.size) }
                .map { it.copyOf(SealedPack.NONCE).toHexString() }
        assertEquals(nonces, nonces.distinct(), "nor a file")
        for ((last, next) in builds.first().zip(builds.last())) {
            val same = (RING_HEAD + SealedPack.NONCE..<last.size).count { last[it] == next[it] }
            assertTrue(
                same < last.size / BYTE_PAIRS,
                "$same of ${last.size}: the names of the days lie at the same places",
            )
        }
    }

    /** A build server keeps what is printed here, and its log may be public. */
    @Test
    fun theLogOfABuildSaysNothingOfTheStory() {
        val pack = PracticeTitle.folder.pack
        val names =
            PracticeTitle.later + PracticeTitle.folder.lines() + pack.assets.keys + pack.places.values +
                pack.cast.contacts.map { it.name } +
                pack.manifest.seasons.flatMap { season ->
                    season.episodes.flatMap { listOfNotNull(it.name, it.logline) }
                }
        for (through in listOf("s1/e01", "s1/e02")) {
            val (code, printed) = run(through, doors("$DOOR ${mark.shown} ${invited.shown}"))
            assertEquals(SUCCESS, code, printed)
            assertEquals(emptyList(), names.filter { it.length > SIGN && it in printed }, printed)
            out.resolve("mini").toFile().deleteRecursively()
        }
    }

    /** The keys this guest gets out of any door of the build, whatever its number. */
    private fun Map<String, ByteArray>.ring(guest: Guest): KeyRing? =
        checkNotNull(SealStatement.read(getValue(SealStatement.FILE))).doors.firstNotNullOfOrNull { door ->
            KeyRing.open(door, guest.invitation.keyFor(DoorPlace(title, door.number, guest.mark)), title)
        }

    @Test
    fun aWrongListOfDoorsIsToldByItsLine() {
        val fine = "$DOOR ${mark.shown} ${invited.shown}"
        val slip = "8 ${mark.shown} ${invited.shown}"
        val wrong = "Line 2 of the doors is not `number mark code`"
        assertEquals(CONTENT_ERROR to wrong, run("s1/e01", doors("# list", slip)))
        assertEquals(CONTENT_ERROR to wrong, run("s1/e01", doors("# list", "$fine more")))
        val twice = "Two doors have the same number or the same mark"
        val sameNumber = "$DOOR ${BuildMark.create(zeros).shown} ${Invitation.create(DOOR, zeros).shown}"
        val sameMark = "8 ${mark.shown} ${Invitation.create(DOOR.inc(), zeros).shown}"
        for (other in listOf(fine, sameNumber, sameMark)) {
            assertEquals(CONTENT_ERROR to twice, run("s1/e01", doors(fine, other)), "nobody could tell the two apart")
        }
        assertEquals(CONTENT_ERROR, run("s1/e01", doors("# nobody")).first)
        assertFalse(Files.exists(out.resolve("mini")))
    }

    @Test
    fun nothingPrivateMayLieInARepository() {
        val checkout = Files.createTempDirectory("checkout-")
        Files.createDirectories(checkout.resolve(".git"))
        val list = Files.createDirectories(checkout.resolve("private")).resolve("doors")
        Files.writeString(list, "$DOOR ${mark.shown} ${invited.shown}")
        val (code, printed) = run("s1/e01", list.toString())
        assertEquals(CONTENT_ERROR, code)
        assertTrue("git work tree" in printed)
        assertEquals("There is no such private file", run("s1/e01", "$list.old").second)
    }

    @Test
    fun aBuildIsNeverOverwrittenAndABrokenFolderNeverSealed() {
        assertEquals(SUCCESS, run("s1/e01", "none").first)
        assertTrue("is there already" in run("s1/e01", "none").second)
        Files.write(compiled.resolve("s1/e02.pack"), byteArrayOf())
        assertEquals("A file is not the one the index describes: s1/e02.pack", run("s1/e01", "none").second)
    }

    /** The key signs, but the list the app gets from this store would never trust it. Only opening the finished build tells. */
    @Test
    fun aBuildThatDoesNotOpenAgainIsNeverLeftStanding() {
        store.takeCertificateOf(ThrowawayStore())
        for (list in listOf("none", doors("$DOOR ${mark.shown} ${invited.shown}"))) {
            val why = "The finished build does not open again. Nothing was written"
            assertEquals(CONTENT_ERROR to why, run("s1/e01", list))
            assertEquals(emptySet(), files(out))
        }
    }

    /** The length alone would let a changed word through, and the signature would then vouch for it. */
    @Test
    fun aFileChangedWithoutChangingItsLengthIsRefused() {
        for (path in PracticeTitle.folder.files.keys) {
            val file = compiled.resolve(path)
            val fine = Files.readAllBytes(file)
            Files.write(file, fine.copyOf().also { it[it.lastIndex] = it.last().inc() })
            val why = "A file is not the one the index describes: $path"
            assertEquals(CONTENT_ERROR to why, run("s1/e01", "none"))
            Files.write(file, fine)
        }
        assertFalse(Files.exists(out.resolve("mini")))
        assertEquals(SUCCESS, run("s1/e01", "none").first)
    }

    @Test
    fun otherCommandsAndWrongFlagsAreNotOurs() {
        val sink = PrintStream(ByteArrayOutputStream())
        assertNull(panelCommand(arrayOf("stats", "mini"), Fixtures.repoRoot(), sink))
        assertNull(panelCommand(emptyArray(), Fixtures.repoRoot(), sink))
        assertEquals(USAGE, call("seal", "$compiled").first)
        assertEquals(CONTENT_ERROR, call("seal", "$compiled", "--through", "s1/e01", "--key", "x").first)
        assertEquals(CONTENT_ERROR, call("seal", "$compiled", "--through").first)
    }

    /** Nobody without a key can see it in the finished build, so it has to be said before. */
    @Test
    fun whatIsNotFitForPlayersIsSealedOnlyWithAReason() {
        val why = "This folder was not compiled with --release. For you alone, say why: --draft <why>"
        for (more in listOf(emptyArray(), arrayOf("--draft", " "))) {
            assertEquals(CONTENT_ERROR to why, run("s1/e01", "none", *more))
            assertEquals(emptySet(), files(out))
        }
        val printed = run("s1/e01", "none", "--draft", "to weigh it").second
        assertTrue("A draft that no player can open: to weigh it" in printed, printed)
    }

    private fun doors(vararg lines: String): String =
        Files.createTempFile("doors-", ".txt").also { Files.write(it, lines.asList()) }.toString()

    private fun run(
        through: String,
        doors: String,
        vararg more: String = arrayOf("--draft", "a test"),
    ) = call("seal", "$compiled", "--through", through, "--doors", doors, "--out", "$out", *more)

    private fun call(vararg words: String): Pair<Int?, String> {
        val sink = ByteArrayOutputStream()
        val code = panelCommand(arrayOf(*words), Fixtures.repoRoot(), PrintStream(sink), store::environment)
        return code to sink.toString().trim()
    }

    private fun files(root: Path): Set<String> =
        Files.walk(root).use { paths ->
            paths
                .filter(Files::isRegularFile)
                .map { root.relativize(it).toString() }
                .toList()
                .toSet()
        }

    private fun open(
        build: Path,
        code: () -> Invitation?,
    ): SealVerdict =
        SealedFolder(title, TrustedKeys.read(store.trustedLine)) { Files.readAllBytes(build.resolve(it)) }
            .open { door -> code()?.keyFor(DoorPlace(title, door.number, mark)) }

    private companion object {
        const val DOOR = 7

        /** What stands before the nonce of a ring: magic, version, the length of `door` and `door`. */
        const val RING_HEAD = 10

        /** The same of any file, before the name of its key. */
        const val SLOT_AT = 6
        const val BYTE_PAIRS = 8
        const val TWICE = 2
        const val SIGN = 1
    }
}
