package studio.script.compiler.resolve

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.StoryNotes
import studio.script.model.Cast
import studio.script.model.TitleManifest

public data class ResolvedEpisodes(
    val contexts: Map<SourceRef, Context>,
    val threads: ThreadTable,
    val speakers: Map<SourceRef, ContactId>,
    val times: Map<SourceRef, StoryInstant>,
    val problems: List<Problem>,
)

/** Each episode starts in scene at midnight. Diagnostics in one file do not discard other episodes. */
public object ResolveEpisodes {
    public fun resolve(
        episodes: List<EpisodeAst>,
        manifest: TitleManifest,
        cast: Cast,
        strict: Boolean = false,
    ): ResolvedEpisodes = resolve(episodes, manifest, cast, strict, null)

    internal fun resolve(
        episodes: List<EpisodeAst>,
        manifest: TitleManifest,
        cast: Cast,
        strict: Boolean,
        phones: PhoneCast?,
    ): ResolvedEpisodes {
        val contexts = mutableMapOf<SourceRef, Context>()
        val times = mutableMapOf<SourceRef, StoryInstant>()
        val problems = mutableListOf<Problem>()
        val grammar = EventGrammar(manifest)
        for (episode in episodes) {
            val notes = phones?.notes(episode) ?: StoryNotes()
            val context =
                ContextResolver.resolve(episode, manifest, cast) { line ->
                    phones?.turnAt(notes, line)?.let { phones.conversations(it.device.id) }
                }
            contexts.putAll(context.value)
            problems.addAll(context.warnings)
            val timing = TimeResolver.resolve(episode, notes, grammar::classify)
            timing.getOrNull()?.let(times::putAll)
            problems.addAll(timing.problemsOrEmpty())
        }
        val threads = ThreadResolver.resolve(episodes, manifest, cast, strict)
        val messages = SpeakerResolver.resolve(episodes, manifest, cast, contexts, threads, strict)
        problems.addAll(threads.problems)
        problems.addAll(messages.problems)
        return ResolvedEpisodes(contexts.toMap(), threads, messages.speakers, times.toMap(), problems.toList())
    }
}
