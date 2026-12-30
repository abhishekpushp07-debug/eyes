package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.StoryInstant
import studio.script.model.AppDef
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Target
import studio.script.model.story.Account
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
        return feed.questions(input) + feed.answers(input) +
            tables.flatMap { table ->
                val (posts, stories, reels, comments, accounts) = table.value
                val rows = mapOf("post" to posts, "story" to stories, "reel" to reels, "comment" to comments)
                rows.flatMap { (block, those) -> table.faults(block, those, CODE, feed::fault) } +
                    table.faults("account", accounts, CODE) { feed.account(it, accounts) }
            }
    }
}

private val CODE = ProblemCode.BIND_SOCIAL_LINE

private class Feed(
    private val lines: SeasonLines,
    private val rows: List<SocialRow>,
) {
    private val feeds = lines.feeds
    private val named = rows.filter { it.id.isNotEmpty() }.groupBy { it.id }.mapValues { it.value.first() }
    private val hosts = named.filterValues { it !is Comment }
    private val talk = named.keys - hosts.keys

    /** Nobody can answer in a feed, so the story would stand still there. What counts is where the question is shown. */
    fun questions(input: SeasonInput): List<Problem> =
        input.episodes.flatMap { episode ->
            var feed: AppDef? = null
            episode.pack.ops.mapIndexedNotNull { pc, op ->
                if (op is Op.Enter) feed = feeds[(op.context as? OpContext.InApp)?.id ?: lines.thread(op.context)?.host]
                val name = feed?.takeIf { op is Op.Ask }?.label ?: return@mapIndexedNotNull null
                val says = "Nobody can answer in $name. Ask this in a chat or in a scene, or give it a route there"
                Problem(CODE, Severity.ERROR, says, episode.sources.refs[pc])
            }
        }

    /** An answer that names a thing of the feed by a word that no row has could never be given. */
    fun answers(input: SeasonInput): List<Problem> =
        input.tree.episodes.flatMap { tree ->
            val overrides = tree.bindings.overrides
            overrides.choices.values.flatMap { choice ->
                choice.block.children("option").flatMap { row ->
                    val option = choice.item.options.find { it.label.startsWith(row["at"].orEmpty()) }
                    val leaves = overrides.targets[option?.ref].orEmpty().flatMap { it.leaves() }
                    leaves.mapNotNull(::nameless).map { Problem(CODE, Severity.ERROR, it, row.ref) }
                }
            }
        }

    private fun nameless(answer: Target): String? =
        when (answer) {
            is PostTarget -> answer.id.takeIf { it !in hosts }?.let(::noHost)
            is CommentTarget -> answer.id.takeIf { it !in talk }?.let { "No comment is called '$it'${talk.near(it)}" }
            else -> null
        }

    private fun noHost(id: String) = "No post, story or reel is called '$id'${hosts.keys.near(id)}"

    fun fault(row: SocialRow): Fault? =
        misplaced(row.at)?.let { Fault("at", "${lines.number(row.at)} $it") } ?: twice(row) ?: when (row) {
            is Post -> tallies("likes", row.likes, lines.minute(row.at))
            is Story -> watchers(row)
            is Comment -> comment(row)
            is Reel -> null
        }

    fun account(
        row: Account,
        all: List<Account>,
    ): Fault? =
        if (all.first { it.who == row.who } === row) {
            tallies("followers", row.followers)
        } else {
            Fault("who", "'${row.who}' has a page already", ProblemCode.BIND_DUPLICATE_KEY)
        }

    private fun misplaced(line: StoryLine): String? {
        val page = lines.thread(line)
        val feed =
            feeds.values.firstOrNull()?.label ?: return "needs a feed. Add an app with kind = \"social\" to title.toml"
        val messages = lines.messages(line)
        return when {
            lines.op(line) !is Op.Say -> "is not a message. Point at a line that somebody writes on a page"
            page?.host !in feeds -> "stands in ${page?.title}. Point at a line under @ $feed · Name"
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
    private fun tallies(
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
                ?: return Fault("on", noHost(row.on))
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
