package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryInstant
import studio.script.model.ir.Op
import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialRow
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.StoryLine
import studio.script.model.story.Tally

/** What no row of a feed can know alone: the line it stands on, the others beside it and the minutes around it. */
internal object SocialRules : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val tables = input.episodes.mapNotNull { it.tables.of(SocialTable.TABLE) }
        val feed = Feed(SeasonLines(input), tables.flatMap { it.value.rows })
        return tables.flatMap { table ->
            val (posts, stories, reels, comments, accounts) = table.value
            val rows = mapOf("post" to posts, "story" to stories, "reel" to reels, "comment" to comments)
            rows.flatMap { (block, those) -> table.faults(block, those, ProblemCode.BIND_SOCIAL_LINE, feed::fault) } +
                table.faults("account", accounts, ProblemCode.BIND_SOCIAL_LINE) { account ->
                    if (accounts.first { it.who == account.who } === account) {
                        feed.tallies("followers", account.followers)
                    } else {
                        Fault("who", "'${account.who}' has a page already", ProblemCode.BIND_DUPLICATE_KEY)
                    }
                }
        }
    }
}

private class Feed(
    private val lines: SeasonLines,
    private val rows: List<SocialRow>,
) {
    private val named = rows.filter { it.id.isNotEmpty() }.groupBy { it.id }.mapValues { it.value.first() }
    private val hosts = named.filterValues { it !is Comment }

    fun fault(row: SocialRow): Fault? =
        misplaced(row.at)?.let { Fault("at", "${lines.number(row.at)} $it") } ?: twice(row) ?: when (row) {
            is Post -> tallies("likes", row.likes, lines.minute(row.at))
            is Story -> watchers(row)
            is Comment -> comment(row)
            is Reel -> null
        }

    private fun misplaced(line: StoryLine): String? {
        val page = lines.thread(line)
        val feeds = lines.apps.filter { it.kind == "social" }
        val feed = feeds.firstOrNull()?.label ?: return "needs a feed. Add an app with kind = \"social\" to title.toml"
        val messages = lines.messages(line)
        return when {
            lines.op(line) !is Op.Say -> "is not a message. Point at a line that somebody writes on a page"
            feeds.none { it.id == page?.host } -> "stands in ${page?.title}. Point at a line under @ $feed · Name"
            messages > ONE -> "becomes $messages messages. Give each picture a line of its own"
            lines.minute(line) == null -> "has a date but no clock. A feed runs by the minute, so write its clock"
            else -> null
        }
    }

    private fun twice(row: SocialRow): Fault? {
        val says =
            when {
                rows.first { it.at == row.at } !== row -> {
                    "at" to "${lines.number(row.at)} has a block already"
                }

                named.getOrDefault(row.id, row) !== row -> {
                    "id" to
                        "Two things are called '${row.id}'. Name this one anew"
                }

                else -> {
                    null
                }
            }
        return says?.let { (key, message) -> Fault(key, message, ProblemCode.BIND_DUPLICATE_KEY) }
    }

    /** The numbers under a thing in the order of time, and none [from] before it was there. */
    fun tallies(
        key: String,
        rows: List<Tally>,
        from: StoryInstant? = null,
    ): Fault? {
        val times = rows.map { it.at }
        val early = times.firstOrNull()?.takeIf { from != null && it < from }
        if (early != null) return Fault(key, "${early.typed()} is before the post, which is from ${from?.typed()}")
        val (last, next) = times.zipWithNext().find { (last, next) -> next <= last } ?: return null
        return Fault(key, "${next.typed()} does not come after ${last.typed()}. Write the earliest number first")
    }

    private fun watchers(story: Story): Fault? {
        val from = lines.minute(story.at) ?: return null
        val end = from + story.minutes.toLong()
        val (who, at) = story.watchers.find { it.at < from || it.at >= end } ?: return null
        val up = "The story is up from ${from.typed()} until ${end.typed()}"
        return Fault("watchers", "'$who' cannot watch at ${at.typed()}. $up")
    }

    private fun comment(row: Comment): Fault? {
        val host =
            hosts[row.on]
                ?: return Fault("on", "No post, story or reel is called '${row.on}'${hosts.keys.near(row.on)}")
        if (!host.at.isBefore(row.at)) {
            return Fault("on", "The comment comes before '${row.on}', which is on ${lines.number(host.at, row.at)}")
        }
        val end = (host as? Story)?.let { lines.minute(it.at)?.plus(it.minutes.toLong()) } ?: return null
        val minute = lines.minute(row.at)?.takeIf { it >= end } ?: return null
        val gone = "The story '${row.on}' is gone at ${end.typed()}, and this comment is from ${minute.typed()}"
        return Fault("on", "$gone. Let the story stay longer or the comment come earlier", ProblemCode.BIND_SOCIAL_GONE)
    }

    private companion object {
        const val ONE = 1
    }
}
