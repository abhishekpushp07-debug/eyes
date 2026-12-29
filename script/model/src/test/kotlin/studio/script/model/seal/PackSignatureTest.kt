package studio.script.model.seal

import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import kotlin.experimental.xor
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Every key here is made in the run and forgotten with it. */
class PackSignatureTest {
    private val statement = """{"title":"mini","version":3}""".encodeToByteArray()
    private val current = curve("secp256r1")
    private val next = curve("secp256r1")
    private val stranger = curve("secp256r1")
    private val phone =
        assertNotNull(TrustedKeys.read(listOf(current, next).joinToString("\n", "# two\n", "\n", transform = ::line)))

    private fun curve(name: String): KeyPair =
        KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec(name)) }.generateKeyPair()

    private fun line(keys: KeyPair) = assertNotNull(TrustedKeys.line(keys.public))

    private fun signature(keys: KeyPair) =
        assertNotNull(PackSignature.read(PackSignature.sign(statement, keys).encode()))

    @Test
    fun trustsTheKeyInUseAndTheNextOneOnly() {
        assertTrue(phone.trusts(signature(current), statement))
        assertTrue(phone.trusts(signature(next), statement))
        assertFalse(phone.trusts(signature(stranger), statement))
        assertFalse(TrustedKeys.NOBODY.trusts(signature(current), statement))
        assertEquals(setOf(signature(current).key, signature(next).key), phone.names)
    }

    @Test
    fun oneChangedByteIsRefused() {
        val signature = signature(current)
        for (index in statement.indices) {
            val changed = statement.copyOf().also { it[index] = it[index] xor LOW_BIT }
            assertFalse(phone.trusts(signature, changed), "byte $index")
        }
        val text = String(signature.encode(), Charsets.US_ASCII)
        val other = String(signature(current).encode(), Charsets.US_ASCII)
        assertFalse(phone.trusts(assertNotNull(read(text.take(HALF) + other.drop(HALF))), statement))
    }

    @Test
    fun aNameCannotBorrowAnotherKey() {
        val borrowed = signature(next).key + " " + body(stranger)
        assertFalse(phone.trusts(assertNotNull(read(borrowed)), statement))
        val swapped = signature(next).key + " " + body(current)
        assertFalse(phone.trusts(assertNotNull(read(swapped)), statement))
        val nobody = "0".repeat(signature(current).key.length) + " " + body(current)
        assertFalse(phone.trusts(assertNotNull(read(nobody)), statement))
    }

    /** The next key is needed only on the day the first one is lost. A slip in its line must show long before. */
    @Test
    fun aDamagedOrForeignKeyRefusesTheWholeList() {
        val good = next.public.encoded
        for (index in good.indices) {
            val bad = good.copyOf().also { it[index] = it[index] xor LOW_BIT }
            assertNull(TrustedKeys.read(line(current) + "\n" + Base64.getEncoder().encodeToString(bad)), "byte $index")
        }
        val rsa = KeyPairGenerator.getInstance("RSA").generateKeyPair()
        for (keys in listOf(curve("secp384r1"), curve("secp521r1"), rsa)) {
            val text = Base64.getEncoder().encodeToString(keys.public.encoded)
            assertNull(TrustedKeys.read(text))
            assertNull(TrustedKeys.read("${line(current)}\n$text"))
        }
    }

    @Test
    fun otherKeysAndBrokenListsAreRefused() {
        val long = curve("secp384r1")
        val rsa = KeyPairGenerator.getInstance("RSA").generateKeyPair()
        assertNull(TrustedKeys.line(long.public))
        assertNull(TrustedKeys.line(rsa.public))
        assertFailsWith<IllegalArgumentException> { PackSignature.sign(statement, long) }
        for (text in listOf(
            "",
            "# nobody\n",
            "not a key",
            line(current).substringAfter('M'),
            line(current) + "\nrubbish",
        )) {
            assertNull(TrustedKeys.read(text), text.take(HALF))
        }
        for (text in listOf("", "\n", body(current), String(signature(current).encode()).trim())) {
            assertNull(read(text), text.take(HALF))
        }
    }

    private fun body(keys: KeyPair) = String(PackSignature.sign(statement, keys).encode()).substringAfter(' ')

    private fun read(text: String) = PackSignature.read(text.encodeToByteArray())

    private companion object {
        const val HALF = 60
        const val LOW_BIT: Byte = 1
    }
}
