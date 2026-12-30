package studio.script.compiler.resolve

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.Slug
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ThreadNames
import studio.script.model.Vocab

/** The person at the other end of a line. The player cannot ring himself. */
internal fun Cast.caller(name: String): ContactId? = resolve(name)?.takeIf { it.kind != ContactKind.ME }?.id

/**
 * Where a heading leads when the cast does not declare it word by word. A call goes to the line of the person, whatever
 * letters and whichever of the names stand there: of a Hindi name no letter is left in an id.
 */
internal fun Cast.idOf(
    written: String,
    vocab: Vocab,
): ThreadId {
    thread(written)?.let { return it.id }
    val name = ThreadNames.classify(written, vocab).value
    if (name.kind != ThreadKind.CALL) return ThreadId(Slug.of(written))
    val other = caller(name.title) ?: return ThreadId("call-" + Slug.of(name.title))
    val line = threads.firstOrNull { it.kind == ThreadKind.CALL && it.members.singleOrNull() == other }
    return line?.id ?: ThreadId("call-${other.value}")
}

/** What the title declares, and every call that the script opened by itself. */
internal fun Cast.withCalls(tree: SeasonTree): Cast {
    val calls = tree.resolved.threads.threads.values
    val opened = calls.filter { it.kind == ThreadKind.CALL && it !in threads }
    return if (opened.isEmpty()) this else Cast(contacts, threads + opened)
}

/** A call that could not be played is refused here, at its own line, before anybody's phone hangs in it. */
internal object CallResolver {
    fun check(
        tree: SeasonTree,
        source: TitleSource,
    ): List<Problem> {
        val (manifest, cast) = source.manifest to source.cast
        val table = tree.resolved.threads
        val player = cast.contacts.find { it.kind == ContactKind.ME }
        val nobody =
            table.threads.values
                .filter { it.kind == ThreadKind.CALL && (it.members - setOfNotNull(player?.id)).size != ONE }
                .map { unknown(table.first.getValue(it.id).ref, player?.takeIf { me -> me.id in it.members }) }
        val grammar = EventGrammar(manifest)
        return nobody +
            tree.episodes.flatMap { episode ->
                val answers =
                    CallAnswers(manifest, cast) {
                        episode.bindings.overrides.choices[it]
                            ?.effectMode
                    }
                val owner = { ref: SourceRef ->
                    source.phones
                        ?.turnAt(episode.story, ref.line)
                        ?.device
                        ?.owner
                }
                val road = CallWalk(tree.resolved, cast, grammar, answers, owner)
                episode.ast
                    ?.items
                    .orEmpty()
                    .forEach(road::read)
                road.finish()
            }
    }

    /** With two phones and one contact for ME and a [lead], both voices of their call would be the same person. */
    internal fun unknown(
        ref: SourceRef,
        lead: Contact? = null,
    ): Problem {
        val issue =
            if (lead == null) {
                "Nobody in the cast can be at the other end. Use the name or an alias of one contact."
            } else {
                "${lead.name} is ME in cast.toml, and ME is whoever holds the phone. A lead who is called on another " +
                    "phone needs a contact beside ME."
            }
        return Problem(ProblemCode.SEMANTIC_CONTACT_UNKNOWN, Severity.ERROR, issue, ref)
    }

    private const val ONE = 1
}

/** Follow file order. Alternatives may each speak and end the same call. */
private class CallWalk(
    private val resolved: ResolvedEpisodes,
    private val cast: Cast,
    private val grammar: EventGrammar,
    private val answers: CallAnswers,
    private val owner: (SourceRef) -> ContactId?,
) {
    private class Open(
        val line: ThreadDef,
        val ref: SourceRef,
    )

    private val player = cast.contacts.find { it.kind == ContactKind.ME }?.id
    private val problems = mutableListOf<Problem>()
    private val strayEnds = mutableListOf<SourceRef>()
    private var writtenHere = false
    private var inside = false
    private var open: Open? = null
    private var beforeBranch: Open? = null

    /** Ended in one alternative or in one answer only. The other road still has to end it. */
    private var half: Open? = null

    /** The answer that hung up while another road stayed on the line. */
    private var gone: SourceRef? = null

    /** The phone rings with this person, or dials them. */
    private var ringing: ContactId? = null

    fun read(item: Item) {
        when (item) {
            is Item.BranchOpen -> {
                branch(true)
            }

            is Item.BranchClose -> {
                branch(false)
            }

            // What happened in an old chat is over.
            is Item.Event -> {
                if (thread(item.ref)?.kind == ThreadKind.ARCHIVE) spoken(item.ref) else event(item)
            }

            // A question on a ringing phone neither answers it nor hangs up.
            is Item.Choice -> {
                if (ringing == null) spoken(item.ref)
                resolved.contexts[item.ref]?.let { ask(item, it) }
            }

            is Item.Message, is Item.Pin -> {
                spoken(item.ref)
            }

            else -> {
                return
            }
        }
    }

    private fun branch(opens: Boolean) {
        inside = opens
        if (opens) {
            beforeBranch = open
        } else if (open == null && beforeBranch != null) {
            half = beforeBranch
        }
    }

    /** Each answer is a road. The call is over when all of them have hung up. */
    private fun ask(
        item: Item.Choice,
        context: Context,
    ) {
        val ends = answers.hangUps(item, context)
        if (ends.isEmpty()) return
        val call = open ?: half
        for (end in ends) {
            if (call != null && !end.last) refuse(end.ref, "This answer hangs up, and the talk goes on after it.")
            close(call, cast.caller(end.who), end.ref)
        }
        val over = answers.allHangUp(item, context)
        if (over) ringing = null
        open = null
        half = call.takeUnless { over }
        gone = ends.first().ref.takeIf { half != null }
    }

    private fun event(item: Item.Event) {
        val event = grammar.classify(item.text)
        val who = event.fields["who"]?.let(cast::caller)
        when (event.kind) {
            EventKinds.CALL_INCOMING -> ring(who, item.ref, incoming = true)
            EventKinds.CALL_DIALING -> ring(who, item.ref, incoming = false)
            EventKinds.CALL_ENDED -> end(who, item.ref)
            else -> spoken(item.ref)
        }
    }

    private fun ring(
        who: ContactId?,
        ref: SourceRef,
        incoming: Boolean,
    ) {
        if (open != null) return refuse(ref, BUSY)
        if (!inside) forgetHalf()
        // On her own phone nobody rings herself. On the other one she is at the other end.
        if (if (who == null) incoming else who == owner(ref)) problems.add(CallResolver.unknown(ref))
        writtenHere = writtenHere || incoming
        ringing = who
    }

    private fun thread(ref: SourceRef): ThreadDef? =
        (resolved.contexts[ref] as? Context.InThread)?.id?.let(resolved.threads.threads::get)

    /** The story goes on, and on one road nobody has hung up. */
    private fun forgetHalf() {
        neverEnds(half ?: return)
        half = null
        gone = null
    }

    /** Any item of the story: on the line it opens the call, on the main road elsewhere it needs the line closed. */
    private fun spoken(ref: SourceRef) {
        ringing = null
        val line = thread(ref)?.takeIf { it.kind == ThreadKind.CALL }
        if (line != null && line == half?.line) stayOn()
        val before = open?.line
        if (!inside && line != null && line == before) goesOnWithout()
        if (!inside) forgetHalf()
        if (line == null || line == before) return
        if (before != null) refuse(ref, BUSY)
        open = Open(line, ref)
        writtenHere = true
    }

    /** Whoever did not hang up is still on the line. */
    private fun stayOn() {
        open = half
        half = null
    }

    /** The roads have met again, and one of them has no line any more. */
    private fun goesOnWithout() {
        gone?.let { refuse(it, GONE) }
        gone = null
    }

    private fun end(
        who: ContactId?,
        ref: SourceRef,
    ) {
        close(open ?: half, who, ref)
        if (open == null) half = null
        open = null
        ringing = null
        gone = null
    }

    private fun close(
        call: Open?,
        who: ContactId?,
        ref: SourceRef,
    ) {
        if (call == null) {
            if (ringing == null || ringing != who) strayEnds.add(ref)
        } else if (call.line.members.singleOrNull { it != player } != who) {
            refuse(ref, "Somebody else is on the line.")
        }
    }

    fun finish(): List<Problem> {
        listOfNotNull(open, half).forEach(::neverEnds)
        if (writtenHere) strayEnds.forEach { refuse(it, OFF_SCREEN, Severity.WARNING) }
        return problems.sortedBy { it.ref?.line }
    }

    private fun neverEnds(call: Open) = refuse(call.ref, NEVER_ENDS)

    private fun refuse(
        ref: SourceRef,
        message: String,
        severity: Severity = Severity.ERROR,
    ) {
        problems.add(Problem(ProblemCode.STORY_RULE_FAILED, severity, message, ref))
    }

    private companion object {
        const val BUSY = "One call at a time. End the first call before the next one."
        const val NEVER_ENDS = "This call never ends. Close it with '* Voice call ended · …' on every road."
        const val GONE =
            "This answer hangs up, and below the talk goes on for everybody. End the call in every answer, " +
                "or put what follows under '% IF'."
        const val OFF_SCREEN = "No call is open here. Was it off the screen?"
    }
}
