package studio.engine.session

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import studio.engine.save.SaveCodec
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.model.pack.TitlePack
import java.io.IOException

internal fun SessionState.permitsRestart(): Boolean =
    viewState.route == "title" && status != SessionStatus.EPISODE_ENDED

/** The actor waits for its writer before entering these operations and accepts no other input until they finish. */
internal suspend fun SessionStorage.perform(
    intent: Intent.Slot,
    title: TitlePack,
    seed: Long,
): Outcome<Restored?> =
    withContext(io) {
        try {
            when (intent) {
                is Intent.ResetTitle -> {
                    if (intent.confirmed) {
                        store.clear()
                        Outcome.Ok(null)
                    } else {
                        denied()
                    }
                }

                is Intent.ExportSave -> {
                    val result = if (debug) store.load().map(SaveCodec::encode) else denied()
                    intent.reply.complete(result)
                    result.map { null }
                }

                is Intent.ImportSave -> {
                    if (debug) restoreImport(intent, title, seed) else denied()
                }

                Intent.RestartEpisode -> {
                    denied()
                }
            }
        } catch (_: IOException) {
            issue(ProblemCode.SAVE_WRITE_FAILED, "Could not change the automatic save")
        }
    }

private suspend fun SessionStorage.restoreImport(
    intent: Intent.ImportSave,
    title: TitlePack,
    seed: Long,
): Outcome<Restored> {
    val file = SaveCodec.decode(intent.contents)
    if (file is Outcome.Err) return file
    val decoded = checkNotNull(file.getOrNull())
    val packs = source
    return if (decoded.titleId != title.manifest.id || packs == null) {
        issue(ProblemCode.SAVE_CORRUPT, "Save belongs to another title")
    } else {
        packs.restore(title, decoded, seed).flatMap { boot -> store.save(decoded).map { boot } }
    }
}

internal fun denied(): Outcome.Err = issue(ProblemCode.ENGINE_INPUT_INVALID, "This save operation is unavailable")

internal suspend fun Channel<suspend () -> Unit>.barrier(
    reader: Job,
    action: suspend () -> Boolean,
): Boolean {
    val result = CompletableDeferred<Boolean>()
    val completion = reader.invokeOnCompletion { result.complete(false) }
    return try {
        val queued = trySend { result.complete(action()) }
        if (queued.isFailure) false else result.await()
    } finally {
        completion.dispose()
    }
}

internal fun SessionState.canAdvance(n: Int): Boolean =
    status == SessionStatus.EPISODE_ENDED && n ==
        view.raw.episode.episode
            .inc()
