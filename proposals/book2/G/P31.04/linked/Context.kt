package studio.script.compiler.resolve

import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.model.TitleManifest

data class Appearance(val episode: Int, val ref: SourceRef)
sealed interface Context {
    data object InScene : Context
    class InThread(val id: ThreadId) : Context
}
class ResolvedEpisodes {
    val contexts = emptyMap<SourceRef, Context>()
    val problems = emptyList<Problem>()
}

// Thread, speaker and clock resolution are outside the document check.
object ResolveEpisodes {
    fun resolve(episodes: List<EpisodeAst>, manifest: TitleManifest, cast: Unit, strict: Boolean) = ResolvedEpisodes()
}
