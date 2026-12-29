package studio.script.model.seal

import org.junit.Test
import studio.kernel.TitleId
import java.security.SecureRandom
import kotlin.experimental.xor
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SealedPackTest {
    private val random = SecureRandom()
    private val title = TitleId("mini")
    private val key = bytes(SealedPack.KEY_BYTES)
    private val slot = "s1/e03"
    private val path = "s1/e03.pack"
    private val words = "The lift stood still for nineteen minutes.".encodeToByteArray()

    private fun bytes(size: Int) = ByteArray(size).also(random::nextBytes)

    private fun seal(plain: ByteArray) = SealedPack.seal(plain, slot, key, bytes(SealedPack.NONCE), title, path)

    @Test
    fun everySizeComesBackUnchanged() {
        for (size in listOf(EMPTY, SINGLE, words.size, PIECE.dec(), PIECE, PIECE.inc(), PIECE + PIECE, LARGE)) {
            val plain = bytes(size)
            val sealed = seal(plain)
            assertEquals(SealedPack.sealedSize(size.toLong(), slot), sealed.size.toLong())
            assertContentEquals(plain, assertNotNull(SealedPack.read(sealed)).open(key, title, path))
        }
    }

    @Test
    fun noChangedByteOpens() {
        val sealed = seal(words)
        for (index in sealed.indices) {
            for (bit in listOf(LOW_BIT, HIGH_BIT)) {
                val broken = sealed.copyOf().also { it[index] = it[index] xor bit }
                assertNull(SealedPack.read(broken)?.open(key, title, path), "byte $index")
            }
        }
    }

    @Test
    fun aFileOpensOnlyInItsPlaceWithItsKey() {
        val pack = assertNotNull(SealedPack.read(seal(words)))
        assertNull(pack.open(key, title, "s1/e02.pack"))
        assertNull(pack.open(key, TitleId("other"), path))
        assertNull(pack.open(bytes(SealedPack.KEY_BYTES), title, path))
        for (size in listOf(EMPTY, SINGLE, SealedPack.KEY_BYTES.inc())) assertNull(pack.open(bytes(size), title, path))
        assertContentEquals(words, pack.open(key, title, path))
    }

    /** Title and path are kept apart, so no other pair of names can be read as the same place. */
    @Test
    fun aLetterCannotMoveFromThePathToTheTitle() {
        val pack =
            assertNotNull(SealedPack.read(SealedPack.seal(words, slot, key, bytes(SealedPack.NONCE), title, "s1")))
        assertNull(pack.open(key, TitleId("${title}s"), "1"))
        assertNotNull(pack.open(key, title, "s1"))
        assertFailsWith<IllegalArgumentException> { SealedPack.seal(words, slot, key, bytes(SINGLE), title, path) }
    }

    @Test
    fun everyCutFileIsRefusedQuietly() {
        val sealed = seal(words)
        for (length in sealed.indices) {
            assertNull(SealedPack.read(sealed.copyOf(length))?.open(key, title, path), "length $length")
        }
        assertNull(SealedPack.read(sealed + sealed)?.open(key, title, path))
        assertNull(SealedPack.read(words))
    }

    @Test
    fun noWordStandsInClearAndTwoSealsDiffer() {
        val first = seal(words)
        val shown = String(first, Charsets.ISO_8859_1)
        assertFalse(String(words).split(' ').any { it.length > SHORT && it in shown })
        assertFalse(first.contentEquals(seal(words)))
    }

    private companion object {
        const val PIECE = 64 * 1024
        const val LARGE = 3 * 1024 * 1024
        const val SHORT = 3
        const val EMPTY = 0
        const val SINGLE = 1
        const val LOW_BIT: Byte = 1
        const val HIGH_BIT: Byte = Byte.MIN_VALUE
    }
}
