package studio.script.cli

import studio.script.model.seal.TrustedKeys
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Made by the JDK's own keytool, as the owner makes the real one, and gone with the test's folder. */
internal class ThrowawayStore(
    folder: Path = Files.createTempDirectory("store-"),
    kind: List<String> = CURVE,
) {
    val file: Path = folder.resolve("seal.p12")
    val phrase = "throwaway-" + System.nanoTime()

    init {
        add(NAME, kind)
    }

    /** One more key beside those that are there. */
    fun add(
        name: String,
        kind: List<String> = CURVE,
    ) {
        val tool = Path.of(System.getProperty("java.home"), "bin", "keytool").toString()
        val fixed = listOf(tool, "-genkeypair", "-alias", name, "-dname", "CN=throwaway", "-storetype", "PKCS12")
        val process = ProcessBuilder(fixed + kind + listOf("-keystore", "$file", "-storepass:env", SigningKeys.PASS))
        process.environment()[SigningKeys.PASS] = phrase
        val log = file.resolveSibling("keytool.log").toFile()
        val run = process.redirectErrorStream(true).redirectOutput(log).start()
        assertTrue(run.waitFor(PATIENCE, TimeUnit.SECONDS))
        assertEquals(SUCCESS, run.exitValue())
    }

    /** A store that was put together by hand, with the wrong certificate beside the key. */
    fun takeCertificateOf(other: ThrowawayStore) {
        val store = KeyStore.getInstance(file.toFile(), phrase.toCharArray())
        val strange = KeyStore.getInstance(other.file.toFile(), other.phrase.toCharArray()).getCertificate(NAME)
        store.setKeyEntry(NAME, store.getKey(NAME, phrase.toCharArray()), phrase.toCharArray(), arrayOf(strange))
        Files.newOutputStream(file).use { store.store(it, phrase.toCharArray()) }
    }

    /** What the app is given to trust, read from the store by the JDK alone. */
    val trustedLine: String by lazy {
        val store = KeyStore.getInstance(file.toFile(), phrase.toCharArray())
        checkNotNull(TrustedKeys.line(store.getCertificate(NAME).publicKey))
    }

    fun environment(name: String): String? = mapOf(SigningKeys.STORE to "$file", SigningKeys.PASS to phrase)[name]

    companion object {
        val CURVE = listOf("-keyalg", "EC", "-groupname", "secp256r1")
        private const val NAME = "seal"
        private const val PATIENCE = 60L
    }
}
