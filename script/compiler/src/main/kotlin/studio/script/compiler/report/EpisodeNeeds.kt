package studio.script.compiler.report

import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.lower.routes
import studio.script.compiler.lower.tagBody
import studio.script.compiler.lower.toIr
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.sem.ChoiceContext
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.Present
import studio.script.compiler.sem.StoryNote
import studio.script.compiler.sem.Way
import studio.script.model.ir.Body
import studio.script.model.ir.Presentation
import kotlin.reflect.KClass

/** The line of the script a need belongs to, which for a note is the line beside it, and the block that says how it plays. */
internal class NeedPlace(
    val item: SourceRef,
    val binding: SourceRef?,
)

internal class PlacedNeed(
    val need: Need,
    val place: NeedPlace,
)

/** One episode, first the script in its order, then its binding file. */
internal class EpisodeNeeds(
    private val source: TitleSource,
    private val tree: SeasonTree,
    private val episode: SeasonEpisode,
) {
    private val overrides = episode.bindings.overrides
    private val grammar = EventGrammar(source.manifest)
    private val contexts =
        episode.ast?.let { ChoiceContext.resolve(it, tree.resolved.contexts) }.orEmpty() + overrides.routes(tree)
    private val found = mutableListOf<PlacedNeed>()

    fun find(): List<Need> = placed().map { it.need }

    fun placed(): List<PlacedNeed> {
        for (item in episode.ast?.items.orEmpty()) item(item)
        for (row in episode.story.placed) note(row.note, row.item)
        found.sortBy { it.need.ref.line }
        blocks()
        return found
    }

    private fun add(
        kind: NeedKind,
        name: String,
        ref: SourceRef,
        bound: Boolean = ref in overrides.choices || picture(ref) != null,
        place: NeedPlace = NeedPlace(ref, says(ref)),
    ) {
        // A table the compiler reads belongs to a phase that is here, so it needs no row in the list.
        val state = Abilities.state(kind, name)
        val plays = if (kind == NeedKind.TABLE) NeedState.Ready else state
        val need = Need(kind, name, episode.number, ref, plays, bound && plays == NeedState.Ready)
        found.add(PlacedNeed(need, place))
    }

    /** The block that says how the thing at [item] plays. A question without targets has only a name for its tool. */
    private fun says(item: SourceRef): SourceRef? {
        val question = overrides.choices[item]?.takeIf { it.options.values.any { row -> row.targets.isNotEmpty() } }
        return question?.block?.ref ?: picture(item)
    }

    private fun picture(ref: SourceRef): SourceRef? =
        (overrides.pins[ref]?.block ?: overrides.art[ref]?.block ?: overrides.models[ref]?.block)?.ref

    private fun item(item: Item) {
        when (item) {
            is Item.Choice -> {
                add(NeedKind.PROMPT, prompt(item), item.ref)
            }

            is Item.ThreadSwitch -> {
                add(NeedKind.SCREEN, screen(item.ref), item.ref)
            }

            is Item.Event -> {
                event(item)
            }

            is Item.Message -> {
                episode.media[item.ref]
                    ?.media
                    .orEmpty()
                    .forEach { media(it, item.ref) }
            }

            is Item.Pin -> {
                add(NeedKind.PAPER, "pin", item.ref)
            }

            is Item.LedgerLine -> {
                add(NeedKind.PAPER, "ledger", item.ref)
            }

            is Item.Notif -> {
                add(NeedKind.EVENT, "notification", item.ref)
            }

            is Item.Note, is Item.BranchOpen, is Item.BranchClose -> {
                return
            }
        }
    }

    /** The binding decides how a question is asked, else the script does, as in the lowering. */
    private fun prompt(item: Item.Choice): String {
        val binding = overrides.choices[item.ref]
        val written = Present.infer(item, contexts.getValue(item.ref), source.manifest.vocab)
        val present = binding?.present ?: written.toIr()
        if (present == Presentation.TOOL) {
            return binding?.block?.get("tool") ?: (written as? Present.Tool)?.kind ?: UNKNOWN
        }
        val word = toolWord.find(item.prompt)?.takeIf { binding?.present == null }
        return word?.groupValues?.last() ?: present.name.lowercase()
    }

    private fun screen(ref: SourceRef): String {
        val app =
            when (val place = tree.resolved.contexts[ref]) {
                is Context.InThread -> {
                    tree.resolved.threads.threads[place.id]
                        ?.host
                }

                is Context.InApp -> {
                    place.id
                }

                else -> {
                    return SCENE
                }
            }
        val declared =
            source.manifest.apps
                .find { it.id == app }
                ?.kind
        // Loose chapters have no title.toml yet, so nobody has declared the call app of a call.
        return declared ?: app?.value?.takeIf { Abilities.words(NeedKind.SCREEN, it) != null } ?: UNKNOWN
    }

    private fun event(item: Item.Event) {
        when (val kind = grammar.classify(item.text).kind) {
            EventKinds.LOCATION, "scene.open" -> add(NeedKind.SCREEN, SCENE, item.ref)
            EventKinds.LEDGER_OPEN -> add(NeedKind.SCREEN, "ledger", item.ref)
            else -> add(NeedKind.EVENT, kind, item.ref)
        }
    }

    private fun media(
        tag: Media,
        ref: SourceRef,
    ) {
        val kind = (tagBody(tag, "") as? Body.Media)?.kind ?: return add(NeedKind.EVENT, "forward", ref)
        when (tag) {
            is Media.Voice -> add(NeedKind.SOUND, kind, ref)
            is Media.Video -> add(NeedKind.FILM, kind, ref)
            else -> add(NeedKind.PICTURE, kind, ref)
        }
    }

    private fun note(
        note: StoryNote,
        item: SourceRef?,
    ) {
        val (kind, name) = if (note is StoryNote.How) way(note.way) else notes[note::class] ?: return
        val place = item ?: note.ref
        val told = if (note is StoryNote.How) says(place) else overrides.choices[place]?.block?.ref ?: picture(place)
        val bound = bound(note, place)
        add(kind, name, note.ref, bound, NeedPlace(place, told.takeIf { bound }))
    }

    private fun bound(
        note: StoryNote,
        place: SourceRef,
    ): Boolean {
        val question = overrides.choices[place]
        return when (note) {
            is StoryNote.Media -> picture(place) != null
            is StoryNote.Hint -> question?.hints.orEmpty().isNotEmpty()
            is StoryNote.Fuse -> question?.block?.get("deadline") != null
            is StoryNote.NoAnswer -> question?.onTimeout != null
            is StoryNote.How -> question != null && meets(question, note.way)
            else -> false
        }
    }

    private fun meets(
        question: InteractionBinding,
        way: Way,
    ): Boolean =
        when (way) {
            is Way.Search -> question.block["tool"] == "search"
            is Way.Film -> question.block["tool"] == "film"
            is Way.Thing -> question.options.values.any { row -> row.targets.any { it.startsWith("hotspot") } }
            else -> question.options.values.any { row -> row.targets.isNotEmpty() }
        }

    private fun way(way: Way): Pair<NeedKind, String> =
        when (way) {
            is Way.Film -> {
                NeedKind.FILM to "answer"
            }

            is Way.Thing -> {
                NeedKind.NOTE to "how.object"
            }

            is Way.Search -> {
                NeedKind.NOTE to
                    if (way.within == null && way.finds == null) "how.search" else "how.search.exact"
            }

            Way.Call -> {
                NeedKind.NOTE to "how.call"
            }

            Way.PhoneOrFace -> {
                NeedKind.NOTE to "how.channel"
            }

            Way.Other -> {
                NeedKind.NOTE to "how"
            }
        }

    private fun blocks() {
        val file = overrides.file ?: return
        for ((name, kind) in blocks) {
            file
                .blocks(
                    name,
                ).forEach { add(kind, name, it.ref, true, NeedPlace(it.ref, it.ref)) }
        }
        val story = file.story ?: return
        for (key in story.source.data.keys) {
            val table =
                story.tables.episode
                    .find { key in it.keys }
                    ?.table ?: continue
            val ref = SourceRef(story.file, story.source.line(key))
            add(NeedKind.TABLE, table.name, ref, true, NeedPlace(ref, ref))
        }
    }

    private companion object {
        const val SCENE = "scene"
        const val UNKNOWN = "unknown"

        /** A question that starts like a tool of the title, `WORD · `, while the title has no tool of that word. */
        val toolWord = Regex("""^(\p{Lu}{3,}) · """)

        /** THEN is for a person and AWAY END closes another note, so they ask for nothing. */
        val notes: Map<KClass<out StoryNote>, Pair<NeedKind, String>> =
            mapOf(
                StoryNote.Phone::class to (NeedKind.PHONE to "change"),
                StoryNote.Away::class to (NeedKind.PHONE to "away"),
                StoryNote.Same::class to (NeedKind.PHONE to "same"),
                StoryNote.Seen::class to (NeedKind.NOTE to "seen"),
                StoryNote.Locked::class to (NeedKind.NOTE to "locked"),
                StoryNote.RealTime::class to (NeedKind.NOTE to "realtime"),
                StoryNote.Draft::class to (NeedKind.NOTE to "draft"),
                StoryNote.Fuse::class to (NeedKind.NOTE to "fuse"),
                StoryNote.NoAnswer::class to (NeedKind.NOTE to "silence"),
                StoryNote.Media::class to (NeedKind.NOTE to "media"),
                StoryNote.Hint::class to (NeedKind.NOTE to "hint"),
                StoryNote.Ticks::class to (NeedKind.NOTE to "ticks"),
            )

        /** The blocks of a binding file that bring something of their own. The others describe a line of the script. */
        val blocks =
            mapOf(
                "doc" to NeedKind.PAPER,
                "info" to NeedKind.PAPER,
                "log" to NeedKind.TABLE,
                "model" to NeedKind.PICTURE,
                "stage" to NeedKind.SOUND,
            )
    }
}
