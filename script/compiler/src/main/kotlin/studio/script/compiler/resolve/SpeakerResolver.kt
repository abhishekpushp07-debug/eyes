package studio.script.compiler.resolve

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.Slug
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest

public data class SpeakerTable(
    val speakers: Map<SourceRef, ContactId>,
    val problems: List<Problem>,
)

public object SpeakerResolver {
    internal val directThreads = setOf(ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER, ThreadKind.CALL)

    public fun speaker(
        token: String,
        manifest: TitleManifest,
        cast: Cast,
    ): ContactId? =
        when (token) {
            manifest.vocab.me -> cast.contacts.find { it.kind == ContactKind.ME }
            else -> cast.contacts.find { it.name == token } ?: cast.contacts.find { token in it.aliases }
        }?.id

    public fun outcomeSpeaker(
        beat: String,
        manifest: TitleManifest,
        cast: Cast,
    ): ContactId? = speaker(beat.substringBefore(": ", missingDelimiterValue = "").trim(), manifest, cast)

    // The two tables describe thread membership and the resolved location of a line.
    @Suppress("LongParameterList")
    public fun resolve(
        episodes: List<EpisodeAst>,
        manifest: TitleManifest,
        cast: Cast,
        contexts: Map<SourceRef, Context>,
        threads: ThreadTable,
        strict: Boolean = false,
    ): SpeakerTable {
        val speakers = mutableMapOf<SourceRef, ContactId>()
        val problems = mutableListOf<Problem>()
        val player = cast.contacts.find { it.kind == ContactKind.ME }?.id
        val messages = episodes.asSequence().flatMap { it.items }.filterIsInstance<Item.Message>()
        for (item in messages) {
            val id = speaker(item.who, manifest, cast)
            val context = contexts[item.ref] as? Context.InThread
            val thread = context?.let { threads.threads[it.id] }
            when {
                id == null -> problems.add(undeclared(item.ref, strict))
                id != player && thread.excludes(id) -> problems.add(misplaced(item.ref))
            }
            speakers[item.ref] = id ?: ContactId(Slug.of(item.who))
        }
        return SpeakerTable(speakers.toMap(), problems.toList())
    }

    private fun ThreadDef?.excludes(id: ContactId): Boolean =
        this != null && kind in directThreads && members.isNotEmpty() && id !in members

    private fun undeclared(
        ref: SourceRef,
        strict: Boolean,
    ): Problem =
        Problem(
            ProblemCode.SEMANTIC_SPEAKER_UNDECLARED,
            if (strict) Severity.ERROR else Severity.WARNING,
            "Declare the speaker as a contact or add the name as an alias.",
            ref,
        )

    private fun misplaced(ref: SourceRef): Problem =
        Problem(
            ProblemCode.SEMANTIC_SPEAKER_NOT_IN_THREAD,
            Severity.WARNING,
            "This speaker is outside the current chat. Check the last thread heading.",
            ref,
        )
}
