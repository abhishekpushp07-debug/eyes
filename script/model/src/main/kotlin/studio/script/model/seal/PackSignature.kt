package studio.script.model.seal

import studio.kernel.Hash
import java.math.BigInteger
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPair
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECFieldFp
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** ECDSA over P-256 with SHA-256, made by the platform, over the exact bytes of the statement. */
public class PackSignature private constructor(
    /** The name of the signing key. It is derived from the key itself, so a name cannot lie for long. */
    public val key: String,
    internal val bytes: ByteArray,
) {
    /** One line of text, `name signature`. */
    public fun encode(): ByteArray = "$key ${Base64.getEncoder().encodeToString(bytes)}\n".encodeToByteArray()

    public companion object {
        internal const val ALGORITHM = "SHA256withECDSA"
        private val line = Regex("""([0-9a-f]{16}) ([A-Za-z0-9+/]{80,120}={0,2})\n""")

        public fun read(bytes: ByteArray): PackSignature? {
            val match = line.matchEntire(String(bytes, Charsets.US_ASCII)) ?: return null
            val (key, body) = match.destructured
            return decode(body)?.let { PackSignature(key, it) }
        }

        /** Only ever called on the owner's computer, with a key that never leaves it. */
        public fun sign(
            statement: ByteArray,
            keys: KeyPair,
        ): PackSignature {
            val name = requireNotNull(PackKey.name(keys.public.encoded)) { "Not a P-256 key" }
            val signature =
                Signature.getInstance(ALGORITHM).run {
                    initSign(keys.private)
                    update(statement)
                    sign()
                }
            return PackSignature(name, signature)
        }
    }
}

/**
 * The keys a phone trusts, normally two: the one in use and the next one, whose private half has never signed anything.
 * That is how a key is changed without a day on which nothing opens.
 */
public class TrustedKeys private constructor(
    private val keys: Map<String, PublicKey>,
) {
    public val names: Set<String> get() = keys.keys

    public fun trusts(
        signature: PackSignature,
        statement: ByteArray,
    ): Boolean {
        val key = keys[signature.key] ?: return false
        return try {
            Signature.getInstance(PackSignature.ALGORITHM).run {
                initVerify(key)
                update(statement)
                verify(signature.bytes)
            }
        } catch (_: GeneralSecurityException) {
            false
        }
    }

    public companion object {
        /** What stands for a list that is there and cannot be read. It must never mean "trust everybody". */
        public val NOBODY: TrustedKeys = TrustedKeys(emptyMap())

        /** One public key a line, in Base64 of its X.509 form; `#` begins a remark. One bad line refuses the list. */
        public fun read(text: String): TrustedKeys? {
            val lines = text.lineSequence().map { it.substringBefore('#').trim() }.filter(String::isNotEmpty)
            val keys = lines.map(PackKey::read).toList()
            return if (keys.isEmpty() || null in keys) null else TrustedKeys(keys.filterNotNull().toMap())
        }

        /** The line of [read] for one key. */
        public fun line(key: PublicKey): String? =
            PackKey.name(key.encoded)?.let { "${Base64.getEncoder().encodeToString(key.encoded)} # $it" }
    }
}

private object PackKey {
    /** The fixed beginning of every X.509 encoded P-256 key with an uncompressed point. No other curve has it. */
    private val beginning = "3059301306072a8648ce3d020106082a8648ce3d03010703420004".hexToByteArray()
    private const val POINT = 64
    private const val NAME = 16

    fun name(encoded: ByteArray): String? {
        val shape = encoded.size == beginning.size + POINT && beginning.indices.all { encoded[it] == beginning[it] }
        return if (shape) Hash.sha256(encoded).hex.take(NAME) else null
    }

    fun read(line: String): Pair<String, PublicKey>? {
        val encoded = decode(line) ?: return null
        val name = name(encoded) ?: return null
        return try {
            val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(encoded))
            if (key is ECPublicKey && key.onCurve()) name to key else null
        } catch (_: GeneralSecurityException) {
            null
        }
    }

    /** Some platforms take a damaged key without a word. The next key would then fail on the day it is needed. */
    private fun ECPublicKey.onCurve(): Boolean {
        val prime = (params.curve.field as? ECFieldFp ?: return false).p
        val (x, y) = w.affineX to w.affineY
        return (y * y - (x * x + params.curve.a) * x - params.curve.b).mod(prime) == BigInteger.ZERO
    }
}

internal fun decode(text: String): ByteArray? =
    try {
        Base64.getDecoder().decode(text)
    } catch (_: IllegalArgumentException) {
        null
    }
