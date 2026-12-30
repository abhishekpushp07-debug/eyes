package studio.platform

import android.content.Context
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.platform.seal.TitleSeal
import studio.platform.seal.files
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.script.model.seal.BrokenSeal
import studio.script.model.seal.Door
import studio.script.model.seal.SealStatement
import studio.script.model.seal.SealVerdict
import java.io.File
import java.io.IOException
import java.io.InputStream

internal class TitleSource(
    val title: TitlePack,
    /** When a file was last written, by its path in the index. The files in the app itself never change. */
    val modified: (String) -> Long?,
    val index: PackIndex,
    val seal: SealStatement?,
    val open: (String) -> InputStream,
)

internal const val ROOT = "titles"

/** The two places where a title may lie, the app itself and its private storage. The newer whole folder is taken. */
internal class TitleFolders(
    private val app: Context,
    private val release: Boolean,
    private val seal: TitleSeal,
) {
    /** The build that waits for its invitation. Nothing when the title opens, is broken or is not here. */
    fun lock(id: TitleId): SealStatement? {
        val known = TitleId.of(id.value).getOrNull()?.takeIf { seal.stands } ?: return null
        return if (select(known).getOrNull() == null) waiting(known, null) ?: waiting(known, folder(known)) else null
    }

    /** The door through which a player came in here. Nothing in a build that has no doors. */
    fun door(id: TitleId): Door? {
        val statement = seal(id) ?: return null
        return statement.doors.firstOrNull { seal.doors.key(id, it) != null }
    }

    /** What the studio signed for a title that can be read. */
    fun seal(id: TitleId): SealStatement? = select(id).getOrNull()?.seal

    fun select(id: TitleId): Outcome<TitleSource> {
        if (TitleId.of(id.value).getOrNull() == null) return missing()
        val installed = read(id, folder(id))
        val bundled = read(id, null)
        val local = installed.getOrNull()
        val apk = bundled.getOrNull()
        return when {
            local == null && apk == null &&
                bundled.problemsOrEmpty().all {
                    it.code == ProblemCode.ASSET_MISSING
                }
            -> installed

            local == null -> bundled

            apk == null -> installed

            apk.index.version > local.index.version -> bundled

            else -> installed
        }
    }

    private fun folder(id: TitleId) = File(app.filesDir, "$ROOT/${id.value}")

    private fun file(
        id: TitleId,
        installed: File?,
        path: String,
    ): InputStream {
        if (installed == null) return app.assets.open("$ROOT/${id.value}/$path")
        val file = File(installed, path)
        if (file.canonicalFile != file) throw IOException("Invalid pack path")
        return file.inputStream()
    }

    private fun waiting(
        id: TitleId,
        installed: File?,
    ): SealStatement? {
        val verdict = checked { Outcome.Ok(seal.verdict(id) { file(id, installed, it) }) }.getOrNull()
        return (verdict as? SealVerdict.Locked)?.statement
    }

    private fun read(
        id: TitleId,
        installed: File?,
    ): Outcome<TitleSource> =
        checked {
            val files = { path: String -> file(id, installed, path) }
            when (val verdict = seal.verdict(id, files)) {
                is SealVerdict.Open -> source(id, installed, verdict, verdict.files(files))
                is SealVerdict.Locked -> problem(ProblemCode.PACK_HASH_MISMATCH, "Needs an invitation")
                is SealVerdict.Refused -> problem(ProblemCode.PACK_HASH_MISMATCH, "Seal refused: ${verdict.why}")
            }
        }

    private fun source(
        id: TitleId,
        installed: File?,
        verdict: SealVerdict.Open,
        open: (String) -> InputStream,
    ): Outcome<TitleSource> {
        val index = PackIndex.read(id, open)
        val bytes = index.pack("title.pack", open)
        return PackReader.readTitle(bytes, id, release).map { pack ->
            require(index.version == pack.manifest.version && index.engineApi == pack.manifest.engineApi)
            val modified = { path: String -> installed?.let { File(it, verdict.place(path)).lastModified() } }
            TitleSource(pack, modified, index, verdict.statement, open)
        }
    }
}

internal fun <R> checked(read: () -> Outcome<R>): Outcome<R> =
    try {
        read()
    } catch (_: PackIntegrityFailure) {
        mismatch()
    } catch (_: BrokenSeal) {
        mismatch()
    } catch (_: IOException) {
        missing()
    } catch (_: IllegalArgumentException) {
        missing()
    } catch (_: NoSuchElementException) {
        missing()
    }

internal fun mismatch() = problem(ProblemCode.PACK_HASH_MISMATCH, "Pack changed during load")

internal fun missing() = problem(ProblemCode.ASSET_MISSING, "Asset unavailable")

private fun problem(
    code: ProblemCode,
    message: String,
) = Outcome.Err(listOf(Problem(code, Severity.ERROR, message)))
