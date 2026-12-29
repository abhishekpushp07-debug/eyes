package studio.script.compiler.resolve

import studio.kernel.AppId
import studio.kernel.Checked
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ThreadNames
import studio.script.model.TitleManifest
import studio.script.model.groupContact

public sealed interface Context {
    public data class InThread(
        val id: ThreadId,
    ) : Context

    public data class InApp(
        val id: AppId,
    ) : Context

    public data object InScene : Context
}

public object ContextResolver {
    public fun resolve(
        episode: EpisodeAst,
        manifest: TitleManifest,
        cast: Cast,
    ): Checked<Map<SourceRef, Context>> = resolve(episode, manifest, cast) { null }

    /** [within] names the conversations of the phone in the hand at a line, and is null for a title on one phone. */
    internal fun resolve(
        episode: EpisodeAst,
        manifest: TitleManifest,
        cast: Cast,
        within: (Int) -> Set<ThreadId>?,
    ): Checked<Map<SourceRef, Context>> {
        val cursor = ContextCursor(manifest, cast, within)
        val contexts =
            buildMap {
                for (item in episode.items) put(item.ref, cursor.assign(item))
            }
        return Checked(contexts, cursor.warnings)
    }
}

/** Follow file order, including switches inside alternatives. The raw thread register stays untouched. */
private class ContextCursor(
    private val manifest: TitleManifest,
    private val cast: Cast,
    private val within: (Int) -> Set<ThreadId>?,
) {
    val warnings = mutableListOf<Problem>()
    private var phone: Set<ThreadId>? = null
    private var current: Context = Context.InScene
    private var inside = false
    private var inherited = false
    private var inferredFrom: Context? = null
    private val ledger = manifest.apps.find { it.kind == "ledger" }
    private val dayPage = ledger?.let { Context.InApp(it.id) }
    private val grammar = EventGrammar(manifest)
    private val answers by lazy { CallAnswers(manifest, cast) }
    private val player = cast.contacts.find { it.kind == ContactKind.ME }?.id
    private val directChats =
        cast.threads.filter {
            it.kind in SpeakerResolver.directThreads && it.members.size == PAIR && player in it.members
        }
    private val openings =
        manifest.eventPatterns
            .filter { it.kind in setOf("ledger.open", "scene.open") }
            .map { it.kind to Regex(it.pattern) }

    private var call: Context? = null
    private var beforeCall: Context = Context.InScene
    private var hungUp = false
    private var pickedUpInside = false

    fun assign(item: Item): Context {
        turn(within(item.ref.line))
        if (hungUp && item !is Item.Note) afterCall(item)
        when (item) {
            is Item.BranchOpen -> openBranch()
            is Item.BranchClose -> closeBranch()
            is Item.ThreadSwitch -> switch(item.name.trim())
            is Item.Event -> return event(item)
            is Item.Message, is Item.Pin -> playable(item)
            is Item.Choice -> ask(item)
            is Item.Note, is Item.Notif, is Item.LedgerLine -> Unit
        }
        return current
    }

    /** The line is dead, so the story goes on where it was before. A message still has to name its chat. */
    private fun afterCall(item: Item) {
        hungUp = false
        if (item is Item.Message || item is Item.ThreadSwitch || item is Item.BranchClose) return
        if (inside) inferredFrom = current
        current = beforeCall
    }

    private fun openBranch() {
        inside = true
        pickedUpInside = false
    }

    /** Nothing that was open on one phone is open on the next. */
    private fun turn(to: Set<ThreadId>?) {
        if (to == phone) return
        phone = to
        call = null
        beforeCall = Context.InScene
        hungUp = false
        current = Context.InScene
        inherited = false
        inferredFrom = null
    }

    private fun ThreadDef.isHere(): Boolean = phone?.contains(id) != false

    private fun closeBranch() {
        inside = false
        // An inferred chat belongs only to the path that delivered its message.
        inferredFrom?.let { current = it }
        inferredFrom = null
        // Who did not pick up on the other road is not on the line. Who spoke before the branch still is.
        if (!pickedUpInside || current != call) return
        current = beforeCall
        inherited = false
    }

    private fun switch(name: String) {
        inferredFrom = null
        val app = manifest.apps.find { it.label == name }
        val before = current
        current =
            if (app == null) {
                Context.InThread(cast.idOf(name, manifest.vocab))
            } else {
                Context.InApp(app.id)
            }
        val kind = cast.thread(name)?.kind ?: ThreadNames.classify(name, manifest.vocab).value.kind
        if (kind == ThreadKind.CALL) {
            if (before != call) {
                beforeCall = before
                pickedUpInside = inside
            }
            call = current
        }
        inherited = inside && current is Context.InThread
    }

    private fun playable(item: Item) {
        if (!inside && inherited) warn(item.ref)
        if (item !is Item.Message) return
        if (current != Context.InScene && current != dayPage) return

        val sender = SpeakerResolver.speaker(item.who, manifest, cast)
        val thread = directChats.singleOrNull { sender != player && sender in it.members && it.isHere() }
        if (thread == null) {
            warn(item.ref, "Use an explicit thread heading. This sender has no unique one-to-one chat.")
        } else {
            if (inside) inferredFrom = current
            current = Context.InThread(thread.id)
        }
    }

    private fun ask(item: Item.Choice) {
        playable(item)
        hungUp = current == call && answers.allHangUp(item, current)
    }

    private fun event(item: Item.Event): Context {
        val text = item.text
        val kind = openings.firstOrNull { it.second.matches(text) }?.first
        when {
            kind == "scene.open" -> {
                current = Context.InScene
            }

            ledger != null && (kind == "ledger.open" || text == "${ledger.label} · your day page") -> {
                current = Context.InApp(ledger.id)
            }

            else -> {
                return eventDestination(item)
            }
        }
        inherited = false
        inferredFrom = null
        return current
    }

    private fun eventDestination(item: Item.Event): Context {
        val event = grammar.classify(item.text)
        if (event.kind.startsWith("group.")) checkNames(event.fields, item.ref)
        hungUp = event.kind == EventKinds.CALL_ENDED && current == call
        val name = event.fields["thread"] ?: return current
        val thread = cast.thread(name) ?: cast.threads.singleOrNull { it.title == name && it.isHere() }
        return thread?.let { Context.InThread(it.id) } ?: current
    }

    private fun checkNames(
        fields: Map<String, String>,
        ref: SourceRef,
    ) {
        for ((field, value) in fields) {
            if (field !in groupNames) continue
            val labels = if (field == "members") value.split(',') else listOf(value)
            for (label in labels) {
                if (cast.groupContact(label) != null) continue
                warnings.add(
                    Problem(
                        ProblemCode.SEMANTIC_CONTACT_UNKNOWN,
                        Severity.WARNING,
                        "Unknown or ambiguous group contact '${label.trim()}'. Use a full name or declare an alias.",
                        ref,
                    ),
                )
            }
        }
    }

    private fun warn(
        ref: SourceRef,
        message: String = "Repeat the thread heading after the branch to make the destination explicit",
    ) {
        warnings.add(
            Problem(
                ProblemCode.SEMANTIC_CONTEXT_LEAK,
                Severity.WARNING,
                message,
                ref,
            ),
        )
    }

    private companion object {
        const val PAIR = 2
        val groupNames = setOf("who", "actor", "target", "members", "member", "contact")
    }
}
