package studio.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HashTest {
    @Test
    fun publishedSha256Vectors() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Hash.sha256(byteArrayOf()).hex,
        )
        val digest = Hash.sha256("abc".encodeToByteArray())
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", digest.hex)
        assertEquals("ba7816bf8f01", digest.short)
        assertFailsWith<IllegalArgumentException> { ContentHash(digest.short) }
        assertFailsWith<IllegalArgumentException> { ContentHash(digest.hex.uppercase()) }
    }

    @Test
    fun publishedFnvVectors() {
        assertEquals("cbf29ce484222325", Hash.fnv1a64("").toHexString())
        assertEquals("af63dc4c8601ec8c", Hash.fnv1a64("a").toHexString())
        assertEquals("85944171f73967e8", Hash.fnv1a64("foobar").toHexString())
    }

    @Test
    fun nonAsciiIncludesAllUtf8Bytes() {
        assertEquals("52ddd5bdce6b1c48", Hash.fnv1a64("é🙏").toHexString())
        assertEquals("b6406fde598bc079", Hash.fnv1a64("नमस्ते").toHexString())
    }
}
