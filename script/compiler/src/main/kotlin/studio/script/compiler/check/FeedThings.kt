package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.StoryInstant
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.PinBinding
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Target
import studio.script.model.ir.pictureSource
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.StoryLine

/** One thing of a feed, and all that can take it away: its end, a line that deletes it, and what it stands under. */
internal class FeedThing(
    val line: StoryLine,
    val name: String,
    val ends: StoryInstant?,
    private val deletions: List<Fact>,
    private val host: FeedThing?,
) {
    val facts: List<Fact> = deletions + line.passed() + host?.facts.orEmpty()

    /** Why nobody sees it at this [minute] of the road, or null when it is there. Without a minute no end counts. */
    fun lacking(
        road: Road,
        minute: StoryInstant? = null,
    ): String? =
        when {
            line.passed() !in road.facts -> {
                "does not come before it"
            }

            deletions.any(road.facts::contains) -> {
                "is deleted before it"
            }

            ends != null && minute != null && minute >= ends -> {
                "is gone at ${ends.typed()}, and it is ${minute.typed()}"
            }

            else -> {
                host?.lacking(road, minute)?.let { "stands under ${host.name}, which $it" }
            }
        }
}

/** Everything that stands in the feeds of a season, and the pins that show some of it. */
internal class FeedThings(
    private val input: SeasonInput,
    private val lines: SeasonLines,
) {
    private val sources = PaperSources(input.tree, input.episodes, input.source.fileDeclarations().getOrNull())
    private val rows = input.episodes.mapNotNull { it.tables.of(SocialTable.TABLE) }.flatMap { it.value.rows }
    private val named = rows.filter { it.id.isNotEmpty() }.associateBy { it.id }
    private val places = RoadWords(input.episodes)
    private val deletions =
        input.episodes
            .mapNotNull { it.tables.of(EditTable.TABLE) }
            .flatMap { it.value.edit }
            .filter { (lines.op(it.at) as? Op.Sys)?.event?.kind == Edit.DELETED }
            .groupBy({ it.of }, { it.at.passed() })
    private val films: Map<AssetId, List<StoryLine>> =
        (rows.filterIsInstance<Reel>().map { it.clip to it.at } + sent()).groupBy({ it.first }, { it.second })
    private val shown: List<Pair<PinBinding, FeedThing>> =
        input.tree.episodes.flatMap { tree ->
            tree.bindings.overrides.pins.values
                .flatMap { pin -> sources(tree, pin).map { pin to it } }
        }

    /** Every clip of the story. */
    val clips: Set<AssetId> get() = films.keys

    /** What the pin shows: one thing, or all that have the clip of its picture. Empty when it comes from somewhere else. */
    fun shownBy(pin: PinId): List<FeedThing> = shown.filter { (binding) -> binding.pin.id == pin }.map { it.second }

    /** The reels with this clip, and the messages that bring it. */
    fun showing(clip: AssetId): List<FeedThing> = films[clip].orEmpty().distinct().map(::thing)

    fun pins(things: List<FeedThing>): Set<PinId> =
        shown.filter { (_, thing) -> things.any { it.line == thing.line } }.map { (pin) -> pin.pin.id }.toSet()

    /** The things of which each one alone is enough for [answer]. */
    fun things(
        answer: Target,
        question: Fact.Passed,
    ): List<FeedThing> =
        when (answer) {
            is PostTarget -> listOfNotNull(named[answer.id]?.at)
            is CommentTarget -> listOfNotNull(named[answer.id]?.at)
            is Target.Message -> sources.of(answer, question).orEmpty().map { lines.line(it.place) }
            else -> emptyList()
        }.filter(lines::inFeed).map(::thing)

    /** A page rings no bell. Somebody has to lead the player to a story when only he can take the pin that shows it. */
    fun unnoticed(): List<Problem> =
        shown.mapNotNull { (pin, story) ->
            val ends = story.ends?.takeIf { pin.mode == GrantMode.MANUAL && !led(story, it) } ?: return@mapNotNull null
            val says = "Only ${story.name} gives the pin ${pin.pin.id}, and nothing leads the player there"
            val advice = "Let a notice or a message name the app, the page or the person before ${ends.typed()}"
            Problem(ProblemCode.BIND_SOCIAL_GONE, Severity.WARNING, "$says. $advice", pin.block.ref)
        }

    private fun led(
        story: FeedThing,
        ends: StoryInstant,
    ): Boolean {
        val names = names(story.line).map { " ${Fold.normalize(it)} " }
        return input.episodes
            .filter { it.pack.header.episode >= story.line.episode }
            .flatMap { part ->
                part.pack.ops.indices
                    .map { lines.line(Fact.Passed(part.pack.header.episode, it)) }
            }.takeWhile { line -> lines.op(line).clock?.let { it >= ends } != true }
            .filterNot(lines::inFeed)
            .flatMap(lines::words)
            .any { words -> names.any { it in " ${Fold.normalize(words)} " } }
    }

    private fun names(line: StoryLine): List<String> {
        val page = lines.thread(line)
        val poster = (lines.op(line) as? Op.Say)?.from
        val people =
            input.source.cast.contacts
                .filter { it.id == poster }
        return listOfNotNull(lines.feeds[page?.host]?.label, page?.title) + people.flatMap { it.aliases + it.name }
    }

    private fun sent(): List<Pair<AssetId, StoryLine>> =
        input.episodes.flatMap { part ->
            part.pack.ops.withIndex().flatMap { (pc, op) ->
                val line = lines.line(Fact.Passed(part.pack.header.episode, pc))
                ((op as? Op.Say)?.body as? Body.Media)?.assets.orEmpty().map { it to line }
            }
        }

    private fun sources(
        tree: SeasonEpisode,
        pin: PinBinding,
    ): List<FeedThing> {
        val source = pin.source ?: return emptyList()
        pictureSource(source)?.let { return showing(it.clip) }
        val item = Anchors(input.tree, tree).at(source, pin.block.ref).getOrNull() ?: return emptyList()
        val place = input.episodes.first { it.pack.header.episode == tree.number }.place(item.ref) ?: return emptyList()
        return listOf(lines.line(place)).filter(lines::inFeed).map(::thing)
    }

    private fun thing(line: StoryLine): FeedThing {
        val row = rows.find { it.at == line }
        val kind =
            when (row) {
                is Story -> "the story '${row.id}'"
                is Reel -> "the reel '${row.id}'"
                is Comment -> "the comment"
                else -> if (lines.inFeed(line)) "the post" else "the message"
            }
        val ends = (row as? Story)?.let { lines.minute(line)?.plus(it.minutes.toLong()) }
        val host = (row as? Comment)?.let { named[it.on] }?.let { thing(it.at) }
        return FeedThing(line, "$kind (${places.place(line.passed())})", ends, deletions[line].orEmpty(), host)
    }
}

internal fun StoryLine.passed(): Fact.Passed = Fact.Passed(episode, pc)
