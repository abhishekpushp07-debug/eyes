package studio.script.cli

import org.junit.Test
import studio.script.model.seal.SealFault
import studio.script.model.seal.SealVerdict
import studio.script.model.seal.SealedFolder
import studio.script.model.seal.TrustedKeys
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Every key here is made by the JDK's keytool in this run and thrown away with its folder. */
internal class KeyRotationTest {
    private val compiled = PracticeTitle.compiled()

    @Test
    fun aKeyIsChangedWithoutADayOnWhichNothingOpens() {
        val first = ThrowawayStore()
        val second = ThrowawayStore()
        val third = ThrowawayStore()
        val before = list(first, second)
        val after = list(second, third)
        assertEquals(PAIR, before.names.size)
        val old = sealed(first)
        val new = sealed(second)
        // The app of today knows the next key already, so the first build of the new key needs no new app.
        assertIs<SealVerdict.Open>(open(old, before))
        assertIs<SealVerdict.Open>(open(new, before))
        // The app that comes with it has forgotten the old key and knows the one after.
        assertIs<SealVerdict.Open>(open(new, after))
        assertEquals(SealFault.UNKNOWN_KEY, assertIs<SealVerdict.Refused>(open(old, after)).why)
        assertIs<SealVerdict.Open>(open(sealed(third), after))
    }

    @Test
    fun theListHoldsPublicKeysOnly() {
        val store = ThrowawayStore()
        val (code, printed) = call(store, "keys", "trust", "${store.file}")
        assertEquals(SUCCESS to store.trustedLine, code to printed)
        assertFalse(store.phrase in printed)
        assertEquals(USAGE, call(store, "keys", "trust").first)
        assertEquals(USAGE, call(store, "keys", "show", "${store.file}").first)
    }

    @Test
    fun aStoreInsideARepositoryIsRefused() {
        val checkout = Files.createTempDirectory("checkout-")
        // A linked work tree has a file of this name, a clone has a folder.
        Files.createFile(checkout.resolve(".git"))
        val store = ThrowawayStore(Files.createDirectories(checkout.resolve("deep/private")))
        refused(store, "git work tree")
        val link = Files.createTempDirectory("outside-").resolve("seal.p12")
        Files.createSymbolicLink(link, store.file)
        assertTrue("git work tree" in call(store, "keys", "trust", "$link").second)
    }

    @Test
    fun aKeyOfAnotherKindIsRefused() {
        refused(ThrowawayStore(kind = listOf("-keyalg", "RSA", "-keysize", "2048")), "not a P-256 key")
        refused(ThrowawayStore(kind = listOf("-keyalg", "EC", "-groupname", "secp384r1")), "not a P-256 key")
    }

    /** Which of two keys would sign is nothing the program may guess. */
    @Test
    fun aStoreWithTwoKeysIsRefused() {
        val store = ThrowawayStore()
        store.add("another")
        refused(store, "exactly one key")
    }

    @Test
    fun aWrongPassPhraseAndABrokenStoreAreRefused() {
        val store = ThrowawayStore()
        val strange = ThrowawayStore()
        val asked = arrayOf("keys", "trust", "${store.file}")
        assertTrue("does not open" in call(strange, *asked).second)
        assertTrue(SigningKeys.PASS in call(null, *asked).second)
        assertTrue(
            SigningKeys.STORE in
                call(null, "seal", "$compiled", "--through", "s1/e01", "--doors", "none", "--out", "x").second,
        )
        Files.writeString(store.file, "no store")
        refused(store, "does not open")
        Files.delete(store.file)
        refused(store, "no such private file")
    }

    /** One sentence that says what is wrong, without a stack trace, the pass phrase or the private folder. */
    private fun refused(
        store: ThrowawayStore,
        why: String,
    ) {
        for (words in listOf(arrayOf("keys", "trust", "${store.file}"), seal(Files.createTempDirectory("out-")))) {
            val (code, printed) = call(store, *words)
            assertEquals(CONTENT_ERROR, code)
            assertTrue(why in printed, printed)
            assertEquals(printed, printed.lines().single())
            assertTrue(listOf(store.phrase, "${store.file}", "Exception").none(printed::contains), printed)
        }
    }

    private fun seal(out: Path) =
        arrayOf("seal", "$compiled", "--through", "s1/e01", "--doors", "none", "--out", "$out", "--draft", "a test")

    private fun sealed(store: ThrowawayStore): Path {
        val out = Files.createTempDirectory("sealed-")
        val (code, printed) = call(store, *seal(out))
        assertEquals(SUCCESS, code, printed)
        return out.resolve("mini")
    }

    /** Each store has a pass phrase of its own, so its owner asks for one line at a time. */
    private fun list(vararg stores: ThrowawayStore): TrustedKeys {
        val lines = stores.joinToString("\n") { call(it, "keys", "trust", "${it.file}").second }
        return checkNotNull(TrustedKeys.read(lines))
    }

    private fun open(
        build: Path,
        trusted: TrustedKeys,
    ) = SealedFolder(
        PracticeTitle.folder.pack.manifest.id,
        trusted,
    ) { Files.readAllBytes(build.resolve(it)) }.open { null }

    private fun call(
        store: ThrowawayStore?,
        vararg words: String,
    ): Pair<Int?, String> {
        val sink = ByteArrayOutputStream()
        val code = panelCommand(arrayOf(*words), Fixtures.repoRoot(), PrintStream(sink)) { store?.environment(it) }
        return code to sink.toString().trim()
    }

    private companion object {
        const val PAIR = 2
    }
}
