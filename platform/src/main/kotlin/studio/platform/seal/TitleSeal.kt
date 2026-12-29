package studio.platform.seal

import android.content.Context
import studio.kernel.TitleId
import studio.platform.PackIntegrityFailure
import studio.platform.bounded
import studio.script.model.seal.SealVerdict
import studio.script.model.seal.SealedFolder
import studio.script.model.seal.TrustedKeys
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

/**
 * Stands before every title folder on this phone. Whom the app trusts is a list inside the app itself. An app without
 * that list has nothing sealed and reads its folders as they lie there.
 */
public class TitleSeal(
    trusted: () -> TrustedKeys?,
    /** The doors through which a player came in on this phone. */
    public val doors: DoorKeys,
) {
    private val trusted by lazy(trusted)

    /** False in every public build. Then nobody has to look whether a title waits for somebody. */
    internal val stands: Boolean get() = trusted != null

    /** @param open a file of the folder as it lies there; throws [IOException] when there is none. */
    internal fun verdict(
        id: TitleId,
        open: (String) -> InputStream,
    ): SealVerdict {
        // A folder that is not there is missing. It is no broken seal.
        open(SealedFolder.INDEX).close()
        return SealedFolder(id, trusted) { path -> open(path).use { it.bounded(MAX_FILE) } }.open { doors.key(id, it) }
    }

    public companion object {
        private const val LIST = "seal/keys.txt"
        private const val MAX_FILE = 65 * 1024 * 1024

        public fun of(context: Context): TitleSeal = TitleSeal({ trusted(context) }, DoorKeys(context))

        /** A list that is there and cannot be read lets nobody in. */
        private fun trusted(context: Context): TrustedKeys? =
            try {
                val text = context.assets.open(LIST).use { it.bounded() }
                TrustedKeys.read(text.decodeToString()) ?: TrustedKeys.NOBODY
            } catch (_: FileNotFoundException) {
                null
            } catch (_: IOException) {
                TrustedKeys.NOBODY
            }
    }
}

/** Every file as it is read, a sealed one opened piece by piece in memory and never on disk. The index is the checked one. */
internal fun SealVerdict.Open.files(open: (String) -> InputStream): (String) -> InputStream =
    { path ->
        if (statement != null && path == SealedFolder.INDEX) {
            (read(path) ?: throw PackIntegrityFailure()).inputStream()
        } else {
            val file = open(place(path))
            stream(path, file, file.available().toLong()) ?: file.use { throw PackIntegrityFailure() }
        }
    }
