package studio.kernel

import java.security.MessageDigest

/** A canonical SHA-256 digest. Only [hex] identifies content, [short] is for display. */
@JvmInline
public value class ContentHash(
    public val hex: String,
) {
    init {
        require(hex.length == HEX_LENGTH && hex.all { it in '0'..'9' || it in 'a'..'f' })
    }

    public val short: String get() = hex.take(DISPLAY_LENGTH)

    private companion object {
        const val HEX_LENGTH = 64
        const val DISPLAY_LENGTH = 12
    }
}

public object Hash {
    public fun sha256(bytes: ByteArray): ContentHash =
        ContentHash(MessageDigest.getInstance("SHA-256").digest(bytes).toHexString())

    /** FNV-1a over unsigned UTF-8 octets. Long overflow supplies the specified wraparound. */
    public fun fnv1a64(text: String): Long {
        var hash = OFFSET
        for (byte in text.encodeToByteArray()) {
            hash = (hash xor (byte.toLong() and OCTET)) * PRIME
        }
        return hash
    }

    private const val OFFSET = -3750763034362895579L // 0xcbf29ce484222325
    private const val PRIME = 0x100000001b3L
    private const val OCTET = 0xffL
}
