package studio.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.Compat
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import studio.script.model.Lexicons
import studio.script.model.pack.TitlePack
import studio.ui.kit.tokens.ColorTokens

internal sealed interface BootResult {
    data class Ready(
        val pack: TitlePack,
        val session: TitleSession,
    ) : BootResult

    enum class Failure(
        val message: String,
    ) : BootResult {
        PackMissing("A required episode is missing."),
        PackDamaged("This title could not be read."),
        SaveDamaged("Your saved progress couldn’t be read."),
        AlreadyOpen("This story is already open. Close it before trying again."),
        NeedsNewerApp("This title needs a newer version of the app."),
        Storage("There’s too little space to save this story."),
    }
}

internal class TitleBoot(
    private val graph: AppGraph,
) {
    suspend fun open(
        scope: CoroutineScope,
        id: TitleId,
        preview: (TitlePack) -> Unit = {},
    ): BootResult =
        withContext(graph.dispatchers.io) {
            val read = graph.packs.title(id)
            val pack = read.getOrNull() ?: return@withContext failure(read)
            val manifest = pack.manifest
            if (Compat.checkTitle(
                    manifest.engineApi,
                ) is Outcome.Err
            ) {
                return@withContext BootResult.Failure.NeedsNewerApp
            }
            if (manifest.seasons
                    .firstOrNull()
                    ?.episodes
                    .isNullOrEmpty()
            ) {
                return@withContext BootResult.Failure.PackMissing
            }
            preview(pack)
            val base = if (manifest.phone.dark) ColorTokens.Dark else ColorTokens.Light
            base.withOverrides(manifest.phone.tokens)
            Lexicons.layered(pack.lexicon)
            graph.plugins.launcher(manifest.apps)
            manifest.vocab.tools.values
                .forEach { graph.plugins.surface(it) }
            val result = graph.session(id).open(scope, pack)
            val session = result.getOrNull() ?: return@withContext failure(result)
            session.paused(pack)
        }

    private suspend fun TitleSession.paused(pack: TitlePack): BootResult {
        val session = this
        session.intent(Intent.Pause)
        val state =
            session.state.first {
                it.director.mode == DirectorMode.PAUSED ||
                    it.status == SessionStatus.EPISODE_ENDED ||
                    it.status == SessionStatus.CLOSED ||
                    it.status == SessionStatus.FAULTED
            }
        if (state.status == SessionStatus.CLOSED || state.status == SessionStatus.FAULTED) {
            session.intent(Intent.Close)
            return BootResult.Failure.PackDamaged
        }
        return BootResult.Ready(pack, session)
    }

    private fun failure(result: Outcome<*>): BootResult.Failure =
        when (result.problemsOrEmpty().firstOrNull()?.code) {
            ProblemCode.SAVE_SESSION_OPEN -> BootResult.Failure.AlreadyOpen

            ProblemCode.ASSET_MISSING, ProblemCode.PACK_WRONG_EPISODE -> BootResult.Failure.PackMissing

            ProblemCode.SAVE_CORRUPT, ProblemCode.SAVE_UNRECOVERABLE -> BootResult.Failure.SaveDamaged

            ProblemCode.SAVE_WRITE_FAILED -> BootResult.Failure.Storage

            ProblemCode.PACK_ENGINE_TOO_OLD,
            ProblemCode.PACK_FORMAT_TOO_NEW,
            ProblemCode.SAVE_FORMAT_TOO_NEW,
            -> BootResult.Failure.NeedsNewerApp

            else -> BootResult.Failure.PackDamaged
        }
}
