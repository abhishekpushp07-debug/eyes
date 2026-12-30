package studio.script.model.seal

import studio.kernel.Hash
import studio.kernel.TitleId
import java.io.IOException
import java.io.InputStream

/** Why a folder is not played. Each has its own cause, so a test can tell which wall stopped a tampering. */
public enum class SealFault { UNSIGNED, UNKNOWN_KEY, BAD_SIGNATURE, WRONG_TITLE, WRONG_INDEX }

public sealed interface SealVerdict {
    /** [read] gives the plain bytes of a path. Null means the file is not the one that was sealed. */
    public class Open internal constructor(
        public val statement: SealStatement?,
        private val sealed: ((String, InputStream, Long) -> InputStream?)?,
        /** Where a file lies in the folder, see [KeyRing.place]. */
        public val place: (String) -> String,
        public val read: (String) -> ByteArray?,
    ) : SealVerdict {
        /** The same for the [file] at its [place], of this [length], that is too large to hold, see [SealedPack.stream]. */
        public fun stream(
            path: String,
            file: InputStream,
            length: Long,
        ): InputStream? = if (sealed == null) file else sealed(path, file, length)
    }

    /** Genuine, and waiting for its invitation. Nothing of the story can be read. */
    public class Locked(
        public val statement: SealStatement,
    ) : SealVerdict

    public class Refused(
        public val why: SealFault,
    ) : SealVerdict
}

/**
 * The one road by which a phone reads a title folder. First the signature over the statement, then the digest of the
 * index: nothing is believed before the thing that vouches for it was. The index holds the digest of every plain file and
 * is sealed itself; whoever asks for a file compares it, sealed or not.
 *
 * Without [trusted] keys, as in every build that has no seal, a folder is read as it lies there. With them an unsigned
 * folder is refused, so the seal cannot be walked round by deleting two files.
 *
 * @param load the bytes of a path; throws [IOException] when there is none.
 */
public class SealedFolder(
    private val title: TitleId,
    private val trusted: TrustedKeys?,
    private val load: (String) -> ByteArray,
) {
    /**
     * @param key the stored key of a door, if this phone has one for it.
     * @throws IOException when the folder has no index, which is a missing title and not a broken seal.
     */
    public fun open(key: (Door) -> ByteArray?): SealVerdict {
        if (trusted == null) return SealVerdict.Open(null, null, { it }, load)
        val (statement, fault) = statement(trusted)
        // The bytes that were checked are the ones that are given out: the file may change behind them.
        val index = load(INDEX)
        return when {
            statement == null -> SealVerdict.Refused(fault)
            statement.title != title -> SealVerdict.Refused(SealFault.WRONG_TITLE)
            Hash.sha256(index).hex != statement.index -> SealVerdict.Refused(SealFault.WRONG_INDEX)
            !statement.sealed -> SealVerdict.Open(statement, null, { it }) { if (it == INDEX) index else load(it) }
            else -> unlock(statement, index, key)
        }
    }

    private fun statement(trusted: TrustedKeys): Pair<SealStatement?, SealFault> {
        val bytes = optional(SealStatement.FILE)
        val signature = optional(SealStatement.SIGNATURE_FILE)
        if (bytes == null || signature == null) return null to SealFault.UNSIGNED
        val signed = PackSignature.read(signature) ?: return null to SealFault.BAD_SIGNATURE
        if (signed.key !in trusted.names) return null to SealFault.UNKNOWN_KEY
        val statement = if (trusted.trusts(signed, bytes)) SealStatement.read(bytes) else null
        return statement to SealFault.BAD_SIGNATURE
    }

    private fun optional(path: String): ByteArray? =
        try {
            load(path)
        } catch (_: IOException) {
            null
        }

    private fun unlock(
        statement: SealStatement,
        index: ByteArray,
        key: (Door) -> ByteArray?,
    ): SealVerdict {
        val ring = statement.doors.firstNotNullOfOrNull { door -> key(door)?.let { KeyRing.open(door, it, title) } }
        if (ring == null) return SealVerdict.Locked(statement)
        val plain = unseal(INDEX, index, ring) ?: return SealVerdict.Refused(SealFault.WRONG_INDEX)
        val stream = { path: String, file: InputStream, length: Long ->
            SealedPack.stream(file, length, title, path, ring::get)
        }
        return SealVerdict.Open(statement, stream, ring::place) {
            if (it == INDEX) plain else unseal(it, load(ring.place(it)), ring)
        }
    }

    private fun unseal(
        path: String,
        sealed: ByteArray,
        ring: KeyRing,
    ): ByteArray? {
        val pack = SealedPack.read(sealed) ?: return null
        return ring[pack.slot]?.let { pack.open(it, title, path) }
    }

    public companion object {
        public const val INDEX: String = "index.json"
    }
}
