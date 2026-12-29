package studio.engine.save

import studio.engine.session.FileSpace
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SaveFormat
import studio.kernel.Severity
import java.io.IOException

/** The caller serializes writes. Temp and backup names belong to the same directory as the destination. */
public class AtomicFile(
    private val files: FileSpace,
    private val main: String,
    private val backup: String,
    private val temp: String,
) {
    /** A damaged primary must never displace a good backup. */
    public fun replace(
        bytes: ByteArray,
        rotate: Boolean,
    ) {
        files.writeTemp(temp, bytes)
        files.sync(temp)
        if (rotate && !files.rename(main, backup)) throw IOException("Could not retain $main")
        if (!files.rename(temp, main)) throw IOException("Could not install $main")
    }
}

/** The playthrough that a session owns. Each slot has a private folder, so a replay cannot reach the first save. */
public enum class SaveSlot { Main, Replay }

/** One automatic slot. A temp file alone never counts as a committed save. */
public class AtomicStore(
    public val files: FileSpace,
) {
    private val slot = AtomicFile(files, MAIN, BACKUP, TEMP)

    public fun exists(): Boolean = files.list().any { it == MAIN || it == BACKUP }

    public fun save(file: SaveFile): Outcome<Unit> =
        try {
            require(file.formatVersion == SaveFormat.CURRENT)
            val current = read(MAIN)
            val backup = read(BACKUP)
            val newer = current?.newer() ?: backup?.newer()
            if (newer != null) {
                newer
            } else {
                slot.replace(SaveCodec.encode(file), rotate = current is Outcome.Ok)
                Outcome.Ok(Unit)
            }
        } catch (_: IOException) {
            errorResult(ProblemCode.SAVE_WRITE_FAILED, "Unable to replace the automatic save")
        } catch (_: IllegalArgumentException) {
            errorResult(ProblemCode.SAVE_WRITE_FAILED, "Unable to encode the automatic save")
        }

    public fun load(): Outcome<SaveFile> = load {}

    internal fun load(onBackup: () -> Unit): Outcome<SaveFile> =
        try {
            val current = read(MAIN)
            if (current is Outcome.Ok || current?.newer() != null) {
                checkNotNull(current)
            } else {
                recover(current).also { if (it is Outcome.Ok) onBackup() }
            }
        } catch (_: IOException) {
            errorResult(ProblemCode.SAVE_UNRECOVERABLE, "Unable to read the automatic save")
        }

    /** The caller is responsible for confirming a reset with the player. */
    public fun clear() {
        files.delete(TEMP)
        files.delete(BACKUP)
        files.delete(MAIN)
    }

    private fun recover(current: Outcome<SaveFile>?): Outcome<SaveFile> {
        val backup = read(BACKUP)
        if (backup is Outcome.Ok) return backup
        return backup?.newer() ?: errorResult(
            ProblemCode.SAVE_UNRECOVERABLE,
            "$MAIN ${current.description()}, $BACKUP ${backup.description()}",
        )
    }

    private fun read(name: String): Outcome<SaveFile>? = files.read(name)?.let { SaveCodec.decode(it) }

    private fun Outcome<SaveFile>.newer(): Outcome.Err? =
        (this as? Outcome.Err)?.takeIf { failure ->
            failure.problems.any { it.code == ProblemCode.SAVE_FORMAT_TOO_NEW }
        }

    private fun Outcome<SaveFile>?.description(): String =
        this?.problemsOrEmpty()?.joinToString { it.code.name } ?: "missing"

    private fun errorResult(
        code: ProblemCode,
        message: String,
    ): Outcome.Err = Outcome.Err(listOf(Problem(code, Severity.ERROR, message)))

    public companion object {
        public const val MAIN: String = "slot.save"
        public const val BACKUP: String = "slot.bak"
        public const val TEMP: String = "slot.tmp"
    }
}
