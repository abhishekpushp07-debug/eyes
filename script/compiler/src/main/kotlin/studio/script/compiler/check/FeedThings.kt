package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.PinBinding
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.ir.Body
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.PostTarget
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.ir.asItStands
import studio.script.model.ir.pictureSource
import studio.script.model.story.Comment
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.StoryLine

/**
 * One thing of a feed, and all that can take it away: its end, a line that changes it, and what it stands under.
 * Beside each change stands what is lost with it, or null when nothing is.
 */
internal class FeedThing(
    val line: StoryLine,
    val name: String,
    val ends: StoryInstant?,
    private val changes: List<Pair<Change, String?>>,
    private val host: FeedThing?,
) {
    /** Whether a change can take away what is needed of it. */
    val isFleeting: Boolean = changes.any { (_, lost) -> lost != null }
    val facts: List<Fact> =
        changes.flatMap { (change) -> change.later + change.at } + line.passed() + host?.facts.orEmpty()

    /** Why nobody sees it at this [minute] of the road, or null when it is there. Without a minute no end counts. */
    fun lacking(
        road: Road,
        minute: StoryInstant? = null,
    ): String? {
        if (line.passed() !in road.facts) return "does not come before it"
        val happened = changes.filter { (change) -> change.happens(road) }
        val lost = (happened.find { (change) -> change.words == null } ?: happened.lastOrNull())?.second
        return when {
            lost != null -> {
                lost
            }

            ends != null && minute != null && minute >= ends -> {
                "is gone at ${ends.typed()}, and it is ${minute.typed()}"
            }

            else -> {
                host?.lacking(road, minute)?.let { "stands under ${host.name}, which $it" }
            }
        }
    }
}

/** Everything that stands in the feeds of a season, the pins that show some of it, and what was changed in a chat. */
internal class FeedThings(
    private val input: SeasonInput,
    private val lines: SeasonLines,
) {
    private val sources = PaperSources(input.tree, input.episodes, input.source.fileDeclarations().getOrNull())
    private val rows = input.episodes.mapNotNull { it.tables.of(SocialTable.TABLE) }.flatMap { it.value.rows }
    private val named = rows.filter { it.id.isNotEmpty() }.associateBy { it.id }
    private val places = RoadWords(input.episodes)
    private val changes = FeedChanges(input, lines, places).byMessage
    private val reels = rows.filterIsInstance<Reel>().groupBy({ it.clip }, { it.at })
    private val sent = sent()

    /** The words of each line. A pin that shows a thing of a feed says no more than the thing, and is asked for beside it. */
    private val said by lazy {
        val pins = shown.map { (pin) -> pin.pin.id }
        input.tree.episodes
            .flatMap { it.ast?.items.orEmpty() }
            .filterNot { it is Item.Pin && it.id in pins }
            .flatMap { it.saidWords() }
    }
    private val shown: List<Pair<PinBinding, FeedThing>> =
        input.tree.episodes.flatMap { tree ->
            tree.bindings.overrides.pins.values
                .flatMap { pin -> sources(tree, pin).map { pin to it } }
        }

    /** Every clip of the story. */
    val clips: Set<AssetId> get() = reels.keys + sent.keys

    /** Whether it stands in a feed and not in a chat. */
    fun holds(thing: FeedThing): Boolean = lines.inFeed(thing.line)

    /** What the pin shows: one thing, or all with the clip of its picture. Empty when nothing can take that away. */
    fun shownBy(pin: PinId): List<FeedThing> = shown.filter { (binding) -> binding.pin.id == pin }.map { it.second }

    /** The reels with this clip, and the messages that bring it. */
    fun showing(clip: AssetId): List<FeedThing> = (reels[clip].orEmpty() + sent[clip].orEmpty()).distinct().map(::thing)

    /** The pins that show one of these. In a chat the message itself is asked for, and no paper of it will do. */
    fun pins(things: List<FeedThing>): Set<PinId> =
        shown
            .filter { (_, shows) -> things.any { it.line == shows.line && holds(it) } }
            .map { (pin) -> pin.pin.id }
            .toSet()

    /**
     * The things of which each one alone is enough for [answer]. In a chat nothing goes by itself, so its messages count
     * only when one of them was changed.
     */
    fun things(
        answer: Target,
        question: Fact.Passed,
    ): List<FeedThing> =
        when (answer) {
            is PostTarget -> listOfNotNull(named[answer.id]?.at).map(::thing)
            is CommentTarget -> listOfNotNull(named[answer.id]?.at).map(::thing)
            is Target.Message -> sources.of(answer, question).orEmpty().map { said(answer, lines.line(it.place)) }
            is Moment -> reel(answer.clip)
            is Stretch -> reel(answer.clip)
            is RegionAt -> reel(answer.clip)
            else -> emptyList()
        }.takeIf { things -> things.any { it.isFleeting || holds(it) } }.orEmpty()

    /**
     * What in a feed says these [words], in any order, and all from which he can have them elsewhere before the question
     * [asked], each on some road only: a line, or an answer that he gave. Nothing when no feed says them, or when everybody
     * hears them elsewhere. Words that everybody uses are no knowledge.
     */
    fun saying(
        words: String,
        asked: SourceRef?,
    ): Pair<List<FeedThing>, List<Fact>> {
        val told = Fold.normalize(words).split(' ').filterNot { it in EverydayWords }
        val from = said.takeWhile { it.ref != asked }.filter { it.words.containsAll(told) }
        val (answers, spoken) = from.partition { it.option != null }
        val places = spoken.map { episode(it.ref)?.place(it.ref)?.let(lines::line) }
        // What was taken down or changed in a chat can be missing there as it can in a feed.
        val (things, others) = places.filterNotNull().partition { lines.inFeed(it) || it in changes }
        val known = told.isEmpty() || null in places || things.none(lines::inFeed) || others.any(::isForAll)
        if (known) return emptyList<FeedThing>() to emptyList()
        return things.map(::thing) to others.map(StoryLine::passed) + answers.mapNotNull { episode(it.ref)?.chosen(it) }
    }

    private fun isForAll(line: StoryLine) =
        input.episodes.any { it.pack.header.episode == line.episode && it.pack.guard(line.pc) == null }

    private fun episode(ref: SourceRef) = input.episodes.find { ref in it.sources.refs }

    /** Every line that brings an [answer] of another kind. None when he has it from the start, or never. */
    fun brought(
        answer: Target,
        question: Fact.Passed,
    ): List<Source> = sources.of(answer, question).orEmpty()

    /** These words are the answer, wherever they stand among others. */
    private fun said(
        answer: Target.Message,
        line: StoryLine,
    ) = thing(line) { words -> answer.fragment.asItStands() in words.asItStands() }

    /** A question can open a clip that a message brought, whatever became of it. A reel is only in the feed. */
    private fun reel(clip: AssetId): List<FeedThing> = if (clip in sent) emptyList() else showing(clip)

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

    private fun sent(): Map<AssetId, List<StoryLine>> =
        lines
            .all(input)
            .flatMap { (line, op) -> ((op as? Op.Say)?.body as? Body.Media)?.assets.orEmpty().map { it to line } }
            .groupBy({ it.first }, { it.second })

    private fun sources(
        tree: SeasonEpisode,
        pin: PinBinding,
    ): List<FeedThing> {
        val source = pin.source ?: return emptyList()
        pictureSource(source)?.let { return showing(it.clip) }
        val item = Anchors(input.tree, tree).at(source, pin.block.ref).getOrNull() ?: return emptyList()
        val place = input.episodes.first { it.pack.header.episode == tree.number }.place(item.ref) ?: return emptyList()
        val line = lines.line(place)
        // What he keeps holds the words it has then. Only the first ones are this pin.
        return if (lines.inFeed(line) || line in changes) listOf(thing(line) { false }) else emptyList()
    }

    private fun thing(line: StoryLine): FeedThing = thing(line) { true }

    /** [stays] says whether the player still finds what he needs when the line has these other words. */
    private fun thing(
        line: StoryLine,
        stays: (String) -> Boolean,
    ): FeedThing {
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
        val lost = changes[line].orEmpty().map { it to it.takes(stays) }
        return FeedThing(line, "$kind (${places.place(line.passed())})", ends, lost, host)
    }
}

internal fun StoryLine.passed(): Fact.Passed = Fact.Passed(episode, pc)
