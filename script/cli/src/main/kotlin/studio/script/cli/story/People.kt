package studio.script.cli.story

import studio.kernel.Fold
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.sem.StoryNote
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.ThreadKind
import studio.script.model.ThreadName
import studio.script.model.ThreadNames
import studio.script.model.Vocab
import studio.script.model.lettersApart

/** A name of the chapters, and the line where it stands first. */
internal data class Named(
    val name: String,
    val ref: SourceRef,
)

/** From here on the player holds the phone of [who]. */
internal data class PhoneTurn(
    val who: String,
    val ref: SourceRef,
)

/** One conversation as it is written, and who writes in it. */
internal class Heading(
    val written: String,
    val form: ThreadName,
    val ref: SourceRef,
    val senders: Set<String>,
) {
    val direct: Boolean get() = form.kind in setOf(ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER)
}

/** Who writes, on whose phone and in which conversation, as the chapters say it. What a [cast] knows already is no question. */
internal class People(
    chapters: List<SeasonEpisode>,
    private val vocab: Vocab,
    private val cast: Cast = Cast(emptyList()),
) {
    private val items = chapters.sortedBy { it.number }.flatMap { it.ast?.items.orEmpty() }

    val turns: List<PhoneTurn> =
        chapters
            .sortedBy { it.number }
            .flatMap { it.story.notes<StoryNote.Phone>() }
            .map { PhoneTurn(it.note.who, it.note.ref) }

    /** Everybody who holds a phone, in the order in which the player meets the phones. */
    val owners: List<String> = turns.map { it.who }.distinct()

    val headings: List<Heading> = conversations()

    private val senders: List<Named> =
        items
            .filterIsInstance<Item.Message>()
            .filter {
                it.who != vocab.me
            }.map { Named(it.who, it.ref) }
            .distinctBy { it.name }

    /** With somebody nobody has heard yet: whose chat it is, and whose phone. */
    val all: List<Named> =
        (senders + silent() + turns.map { Named(it.who, it.ref) }).distinctBy { it.name }

    val fresh: List<Named> get() = all.filter { cast.resolve(it.name) == null }

    fun doubts(): List<Doubt> = alike() + ownerless()

    /** Two names of one person look alike. Two people can look alike too, so only the writer knows. */
    private fun alike(): List<Doubt> {
        val known = cast.contacts.map { Named(it.name, SourceRef("cast.toml", FIRST)) }
        return fresh.mapNotNull { new ->
            val other = (known + all.takeWhile { it != new }).firstOrNull { it.name.isLike(new.name) }
            other?.let { Doubt(ProblemCode.STORY_NAME_ALIKE.name, new.ref, it.ref) }
        }
    }

    /** The phone of somebody who never writes and to whom nobody writes is most likely a slip of the pen. */
    private fun ownerless(): List<Doubt> {
        val there =
            senders.map { it.name } + headings.filter { it.direct }.map { it.form.title } +
                cast.contacts.map { it.name }
        return turns
            .distinctBy { it.who }
            .filter { turn -> cast.resolve(turn.who) == null && there.none { it == turn.who || it.isLike(turn.who) } }
            .map { Doubt(ProblemCode.STORY_PHONE_OWNER.name, it.ref) }
    }

    /** Somebody has a chat of their own and never answers in it. */
    private fun silent(): List<Named> =
        headings
            .filter { it.direct && it.senders.isEmpty() && it.written !in apps }
            .map { Named(it.form.title, it.ref) }

    private fun conversations(): List<Heading> {
        val writes = linkedMapOf<String, Pair<SourceRef, MutableSet<String>>>()
        var here: MutableSet<String>? = null
        for (item in items) {
            if (item is Item.ThreadSwitch) here = writes.getOrPut(item.name.trim()) { item.ref to linkedSetOf() }.second
            if (item is Item.Message && item.who != vocab.me) here?.add(item.who)
        }
        return writes.map { (written, found) ->
            Heading(written, ThreadNames.classify(written, vocab).value, found.first, found.second)
        }
    }

    companion object {
        private const val FIRST = 1
        private const val SHORT = 4

        /** The labels of the phone's own apps are no people. */
        val apps: Set<String> = AppDef.defaults.map { it.label }.toSet()

        /** The same word written otherwise, a letter or two off, or the first of two names. Guard 1 and Guard 2 are two people. */
        fun String.isLike(other: String): Boolean {
            val (one, two) = listOf(Fold.normalize(this), Fold.normalize(other)).sortedBy { it.length }
            if (one.filter(Char::isDigit) != two.filter(Char::isDigit)) return false
            val slips = one.length / SHORT
            return one == two || two.startsWith("$one ") || lettersApart(one, two) <= slips
        }
    }
}
