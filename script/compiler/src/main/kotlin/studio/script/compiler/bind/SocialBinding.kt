package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Slug
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.resolve.Context
import studio.script.model.ir.Op
import studio.script.model.story.Account
import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.Tally
import studio.script.model.story.Watcher

/** What a writer may put into the blocks of a feed. */
internal val socialKeys: Map<String, Set<String>> =
    mapOf(
        "account" to setOf("who", "about", "picture", "followers"),
        "account.followers" to setOf("time", "count"),
        "post" to setOf("id", "at", "likes"),
        "post.likes" to setOf("time", "count"),
        "story" to setOf("id", "at", "lasts", "watchers"),
        "story.watchers" to setOf("time", "who"),
        "reel" to setOf("id", "at", "clip", "poster", "words"),
        "comment" to setOf("id", "at", "on"),
    )

private val LINE = ProblemCode.BIND_SOCIAL_LINE
private val TWICE = ProblemCode.BIND_DUPLICATE_KEY

/**
 * Reads the blocks of a feed into the table `social`. The words, the writer and the minute stay in the script.
 * [earlier] holds the ids of the episodes before this one: a comment may stand under yesterday's post.
 */
internal class SocialBinding(
    private val lines: EpisodeLines,
    private val earlier: Set<String> = emptySet(),
) {
    private val problems = mutableListOf<Problem>()
    private val names = earlier.toMutableSet()
    private val hosts = mutableMapOf<String, Int>()
    private val taken = mutableMapOf<Int, BindingBlock>()
    private val pages = mutableSetOf<ContactId>()
    private var written = emptySet<String>()

    fun read(blocks: (String) -> List<BindingBlock>): Outcome<SocialTable> {
        written = listOf("post", "story", "reel").flatMap(blocks).mapNotNullTo(mutableSetOf()) { it["id"] }
        val posts = blocks("post").mapNotNull(::post)
        val stories = blocks("story").mapNotNull(::story)
        val reels = blocks("reel").mapNotNull(::reel)
        val comments = blocks("comment").mapNotNull(::comment)
        val accounts = blocks("account").mapNotNull(::account)
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        return Outcome.Ok(SocialTable(posts, stories, reels, comments, accounts))
    }

    private fun refuse(
        block: BindingBlock,
        message: String,
        code: ProblemCode = LINE,
    ): Nothing? {
        problems.add(invalid(block.ref, message, code))
        return null
    }

    private fun post(block: BindingBlock): Post? {
        val place = place(block) ?: return null
        return Post(place.id, place.item, tallies(block, "likes", place.at) ?: return null)
    }

    private fun story(block: BindingBlock): Story? {
        val place = place(block) ?: return null
        if ((lines.pack.ops[place.item] as Op.Say).meta.dated) {
            return refuse(
                block,
                "Line ${number(place.item)} $NO_CLOCK",
            )
        }
        val minutes = lasts(block) ?: return null
        return Story(place.id, place.item, minutes, watchers(block, place, minutes) ?: return null)
    }

    private fun reel(block: BindingBlock): Reel? {
        val place = place(block) ?: return null
        val clip = picture(block, "clip") ?: return null
        val poster = picture(block, "poster") ?: return null
        val words = block["words"]?.takeIf { it.isNotBlank() }
        if (words == null) {
            return refuse(block, "Write words = \"…\": what somebody reads who cannot see or hear the clip")
        }
        return Reel(place.id, place.item, clip, poster, words)
    }

    private fun comment(block: BindingBlock): Comment? {
        val item = line(block) ?: return null
        val on = under(block, item) ?: return null
        val id = if (block["id"] == null) lines.nameless(on, item) else name(block) ?: return null
        return Comment(id, item, on)
    }

    /** What a comment stands under: something further up in this episode, or anything of an earlier one. */
    private fun under(
        block: BindingBlock,
        item: Int,
    ): String? {
        val on =
            block["on"] ?: return refuse(block, "Write on = \"…\" with the id of the post this comment stands under")
        val host = hosts[on]
        return when {
            host != null && host > item -> {
                val order = "The comment on line ${number(item)} comes before '$on' on line ${number(host)}"
                refuse(block, "$order. Point at a line further down, or put the comment under another post")
            }

            host != null || on in earlier -> {
                on
            }

            // The block of that post was refused already, and one refusal is enough.
            on in written -> {
                null
            }

            else -> {
                val known = (hosts.keys + earlier).suggest(on)
                refuse(block, "No post, story or reel up to here is called '$on'$known")
            }
        }
    }

    private fun account(block: BindingBlock): Account? {
        val who = person(block) ?: return null
        if (!pages.add(who)) return refuse(block, "$who already has a page. One [[account]] is enough", TWICE)
        val picture = if (block["picture"] == null) null else picture(block, "picture") ?: return null
        val morning = StoryInstant(lines.pack.header.date, StoryClock(MIDNIGHT))
        return Account(who, block["about"].orEmpty(), picture, tallies(block, "followers", morning) ?: return null)
    }

    private class Place(
        val id: String,
        val item: Int,
        val at: StoryInstant,
    )

    private fun place(block: BindingBlock): Place? {
        val item = line(block) ?: return null
        val id = name(block) ?: return null
        hosts[id] = item
        val at = (lines.pack.ops[item] as Op.Say).at ?: return refuse(block, "Line ${number(item)} $NO_CLOCK")
        return Place(id, item, at)
    }

    private fun name(block: BindingBlock): String? {
        val id = block["id"] ?: return refuse(block, "Write id = \"…\", a short name of your own such as \"night-bus\"")
        val clean = "id = \"${Slug.of(id)}\""
        if (Slug.of(id) != id) return refuse(block, "Write $clean, not \"$id\": small letters, digits and hyphens")
        if (names.add(id)) return id
        return refuse(block, "Two things in the feed are called '$id'. Give this one a name of its own", TWICE)
    }

    /** The line a block stands on, which must be a message in a feed and not belong to another block. */
    private fun line(block: BindingBlock): Int? {
        val found = lines.message(block["at"], block.ref, LINE)
        val item = found.getOrNull()
        if (item == null) {
            found.problemsOrEmpty().forEach { problems.add(it.copy(message = it.message + headingHint())) }
            return null
        }
        if (!lines.inFeed(lines.refs[item])) return refuse(block, "Line ${number(item)} ${notInFeed(item)}")
        val other = taken.putIfAbsent(item, block) ?: return item
        val both = "Line ${number(item)} already belongs to the block on line ${other.ref.line} of this file"
        return refuse(block, "$both. One line of the script is one thing in the feed", TWICE)
    }

    private fun notInFeed(item: Int): String {
        val apps = lines.apps(EpisodeLines.SOCIAL)
        if (apps.isEmpty()) return "has no feed to stand in. Add an app with kind = \"social\" to title.toml first"
        val thread = lines.thread(lines.refs[item])?.title ?: "a scene"
        val label = apps.first().label
        return "stands in $thread, which is not a page of $label. Point at a line under @ $label · Name"
    }

    /** Under a heading that is only the app's name a message belongs to no page, and no anchor can find it. */
    private fun headingHint(): String {
        val apps = lines.apps(EpisodeLines.SOCIAL)
        val contexts = lines.anchors.tree.resolved.contexts
        val lost = apps.find { app -> lines.anchors.items.any { contexts[it.ref] == Context.InApp(app.id) } }
        if (lost == null) return ""
        return "\nLines under the heading @ ${lost.label} belong to no page. Write @ ${lost.label} · Name instead"
    }

    private fun lasts(block: BindingBlock): Int? {
        val raw = block["lasts"] ?: return Story.ONE_DAY
        val match = duration.matchEntire(raw.trim())
        if (match == null) return refuse(block, "lasts = \"$raw\" is not a length of time. Write \"24h\" or \"90m\"")
        val (count, unit) = match.destructured
        val minutes = if (unit == "h") count.toInt() * HOUR else count.toInt()
        if (minutes < SHORTEST) {
            return refuse(block, "A story stays up for at least $SHORTEST minutes, or hardly anybody meets it. $LONGER")
        }
        return minutes
    }

    private fun tallies(
        block: BindingBlock,
        key: String,
        from: StoryInstant,
    ): List<Tally>? {
        val rows = mutableListOf<Tally>()
        for (child in block.children(key)) {
            val at = if (child["time"] == null) from else time(child, from) ?: return null
            val count = child["count"]?.toLongOrNull()?.takeIf { it >= NONE }
            if (count == null) return refuse(block, "$key: write count = 12, a whole number without quotes")
            val last = rows.lastOrNull()?.at
            if (last != null && at <= last) {
                val order = "$key: ${at.written()} does not come after ${last.written()}"
                return refuse(block, "$order. Write the earliest number first, and ${nextDay(from)}")
            }
            if (at < from) return refuse(block, "$key: ${at.written()} is before ${from.written()}, ${nextDay(from)}")
            rows.add(Tally(at, count))
        }
        return rows
    }

    private fun watchers(
        block: BindingBlock,
        place: Place,
        minutes: Int,
    ): List<Watcher>? {
        val end = place.at + minutes.toLong()
        return block.children("watchers").map { child ->
            val who = person(child) ?: return null
            val at = time(child, place.at) ?: return null
            if (at < place.at || at >= end) {
                val up = "The story is up from ${place.at.written()} until ${end.written()}"
                return refuse(block, "$who cannot watch at ${at.written()}. $up; ${nextDay(place.at)}")
            }
            Watcher(who, at)
        }
    }

    private fun time(
        block: BindingBlock,
        from: StoryInstant,
    ): StoryInstant? =
        storyTime(block["time"].orEmpty(), from.date)
            ?: refuse(block, "'${block["time"].orEmpty()}' is not a time. Write \"22:06\", and ${nextDay(from)}")

    private fun nextDay(from: StoryInstant): String {
        val later = StoryInstant((from + Story.ONE_DAY.toLong()).date, StoryClock(HOUR))
        return "after midnight write the date too, as in \"${later.written()}\""
    }

    private fun person(block: BindingBlock): ContactId? {
        val name = block["who"] ?: return refuse(block, "Write who = \"…\" with a name from cast.toml")
        val near =
            lines.title.cast.contacts
                .flatMap { listOf(it.id.value, it.name) }
                .suggest(name)
        return lines.person(name)?.id ?: refuse(block, "Nobody in cast.toml is called '$name'$near")
    }

    private fun picture(
        block: BindingBlock,
        key: String,
    ): AssetId? {
        val raw = block[key].orEmpty()
        return AssetId.of(raw).getOrNull()
            ?: refuse(
                block,
                "$key = \"$raw\" names no file. Write its name without folder and ending, as in \"bus-stop\"",
            )
    }

    private fun number(item: Int): Int = lines.refs[item].line

    private companion object {
        val duration = Regex("""(\d{1,4}) ?([hm])""")
        const val LONGER = "Write lasts = \"30m\" or more, or leave it out for a whole day"
        const val HOUR = 60
        const val SHORTEST = 30
        const val MIDNIGHT = 0
        const val NONE = 0L
        const val NO_CLOCK = "has a date but no clock. A story burns down by the minute, so write 22:05 in the script"
    }
}

/** The slash keeps a name we made up apart from every name a writer can choose. */
internal fun EpisodeLines.nameless(
    host: String,
    item: Int,
): String = "$host/e${pack.header.episode}-${refs[item].line}"
