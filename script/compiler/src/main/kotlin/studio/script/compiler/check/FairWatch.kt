package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.lower.player
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.WatchBook
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchWay
import studio.script.model.story.comesOnTheLine

/** Nobody is punished for a reader he could not have noticed: before the choice of the way there is a sign or a hint. */
internal object FairWatch : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val book = input.books.of(WatchBook.TABLE)?.value ?: return emptyList()
        val questions = Channels.questions(input)
        // A file with faults has no windows, and then nothing is known about them.
        if (questions.isEmpty() || WatchBooks.check(input).isNotEmpty()) return emptyList()
        val signs = Signs(input, book)
        return questions.flatMap(signs::unseen).distinctBy { it.first }.map { it.second }
    }
}

/** What gives a window away on the player's own phone. */
private class Signs(
    private val input: SeasonInput,
    book: WatchBook,
) {
    private val talk = WatchBooks.readable(input).talk
    private val cast = input.source.cast
    private val people = cast.contacts.filter { it.kind == ContactKind.PERSON }.map { it.id }
    private val told = book.watch.associate { it.id to it.told }

    /** What comes on the line of a chat beside messages, such as a missed call. */
    private val calls: List<Speech> =
        input.episodes.flatMap { episode ->
            val first =
                talk.chapters
                    .first { it.number == episode.pack.header.episode }
                    .ops.first
            var thread: ThreadId? = null
            episode.pack.ops.mapIndexedNotNull { pc, op ->
                if (op is Op.Enter) thread = (op.context as? OpContext.InThread)?.id
                val comes = (op as? Op.Sys)?.event?.comesOnTheLine() == true
                if (comes) silence(first + pc, episode.sources.refs[pc], thread) else null
            }
        }

    /** The windows that read one of these messages and gave no sign before the question, each with its problem. */
    fun unseen(question: ChannelQuestion): List<Pair<String, Problem>> {
        val chapter = talk.chapters.first { it.number == question.episode }
        val asked = chapter.ops.first + question.pc
        return question.sent.flatMap { message ->
            val at = message.at.copy(op = chapter.ops.first + message.at.op)
            val rules = chapter.rules.values.filter { message.thread in it.threads && !sits(it, message.thread) }
            rules.mapNotNull { rule ->
                val lines = chats(rule, asked, question.ref) + listOfNotNull(hint(rule, asked, question.ref))
                val signs =
                    lines.associateWith { line ->
                        devices(rule).filter { shows(it, line) }.map { it.id }.toSet()
                    }
                val reach = Worlds(talk, lines, rule.reader, Judged(at), Watched(rule.id, signs)).verdict().reach
                val world = (reach as? Reach.Unless)?.flags?.let { " in the world $it" }.orEmpty()
                when (reach) {
                    Reach.Yes -> null
                    Reach.Unknown -> rule.id to uncounted(question, message, rule)
                    else -> rule.id to problem(question, message, rule, world)
                }
            }
        }
    }

    /** Whoever sits there himself needs no window. */
    private fun sits(
        rule: WatchRule,
        thread: ThreadId,
    ): Boolean = Door.Seat(thread, rule.reader) in talk.seats

    /** The same account open on another screen is one thing to notice, however often it was shut and opened again. */
    private fun devices(rule: WatchRule): List<WatchRule> =
        listOf(rule) +
            talk.chapters
                .flatMap { it.rules.values }
                .filter { rule.way == WatchWay.LINKED && it.way == rule.way && it.through == rule.through }

    /** Everything in the chats that can show this window. While the question waits, the last sign of each still stands. */
    private fun chats(
        rule: WatchRule,
        before: Int,
        ref: SourceRef,
    ): List<Speech> {
        val threads = devices(rule).flatMap { it.threads }.toSet()
        val lines = (talk.speeches + calls).filter { it.at != null && it.at.op < before && it.thread in threads }
        val chats =
            lines
                .filter { line ->
                    devices(rule).any { shows(it, line) }
                }.mapNotNullTo(mutableSetOf()) { it.thread }
        return lines.filter { it.thread in chats } + chats.map { silence(before, ref, it) }
    }

    private fun silence(
        op: Int,
        ref: SourceRef,
        thread: ThreadId?,
    ) = Speech(ref, Moment(op), null, thread, null, emptyList())

    /** The line that tells it, as words that anybody hears. What an earlier season told is known from the beginning. */
    private fun hint(
        rule: WatchRule,
        before: Int,
        ref: SourceRef,
    ): Speech? {
        val line = told[rule.id] ?: return null
        val seasons =
            input.source.manifest.seasons
                .map { it.id }
        val op =
            when {
                line.season == input.tree.season.id -> {
                    talk.chapters
                        .find { it.number == line.episode }
                        ?.ops
                        ?.first
                        ?.plus(
                            line.pc,
                        )
                }

                seasons.indexOf(line.season) < seasons.indexOf(input.tree.season.id) -> {
                    talk.chapters
                        .first()
                        .ops.first
                }

                else -> {
                    null
                }
            }
        return op?.takeIf { it < before }?.let { silence(it, ref, null) }
    }

    /**
     * An app that may read and a phone in another hand show nothing. Her second device turns the tick of the player's
     * message, but only a chat between two has a line for it. His own marks what has come in.
     */
    private fun shows(
        rule: WatchRule,
        line: Speech,
    ): Boolean {
        val thread = cast.threads.find { it.id == line.thread }
        if (rule.way != WatchWay.LINKED || thread == null || thread.id !in rule.threads ||
            sits(rule, thread.id)
        ) {
            return false
        }
        if (line.from == null) return false
        val mine = line.from == input.source.player
        return if (rule.through == input.source.player) {
            !mine && thread.kind != ThreadKind.ARCHIVE
        } else {
            mine && thread.kind == ThreadKind.CHAT && thread.members.filter { it in people } == listOf(rule.through)
        }
    }

    private fun uncounted(
        question: ChannelQuestion,
        message: ChannelQuestion.Sent,
        rule: WatchRule,
    ): Problem {
        val reads = "'${rule.reader}' reads '${message.thread}' through '${rule.id}'"
        return notChecked(question.ref, "Has he always seen a sign by then that $reads?")
    }

    private fun problem(
        question: ChannelQuestion,
        message: ChannelQuestion.Sent,
        rule: WatchRule,
        world: String,
    ): Problem {
        val who = "'${rule.reader}' reads '${message.thread}' through '${rule.id}'"
        val cure = "Let a chat show it before this question, or name the line that gives it away with 'told'"
        val words = "$who, and the player cannot know it$world. $cure"
        return Problem(WatchCodes.UNFAIR, Severity.WARNING, words, question.ref)
    }
}
