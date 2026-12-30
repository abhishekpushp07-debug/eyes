package studio.panel.round

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import studio.kernel.TitleId
import studio.panel.PanelDay
import studio.panel.PanelLanguage
import studio.script.model.seal.Invitation

/** The owner's yes to one asset, a stand-in or the real one. It holds for the file he looked at and for no other. */
@Serializable
public data class PlaceholderYes(
    val asset: String,
    /** SHA-256 of the file, 64 hexadecimal signs. */
    val digest: String,
)

@Serializable
public data class RoundStory(
    val title: String,
    val season: Int,
    /** The last episode that is in the build. */
    val through: Int,
    val placeholders: List<PlaceholderYes> = emptyList(),
    /** Real ones he has said yes to. He is asked again when such a file was exchanged. It may be left out. */
    val accepted: List<PlaceholderYes>? = null,
) {
    /** Whether this episode is in the build. An earlier season is there to its end, and of a later one nothing is. */
    public fun holds(
        season: Int,
        episode: Int,
    ): Boolean = season < this.season || (season == this.season && episode <= through)
}

@Serializable
public data class RoundDays(
    val first: PanelDay,
    val last: PanelDay,
)

/** For how many people the round is made, and how many of them should finish its first and its last episode. */
@Serializable
public data class RoundPeople(
    val most: Int,
    val languages: List<PanelLanguage>,
    val finishFirst: Int,
    val finishLast: Int,
)

/** What the owner decides about a round of testers: `round.json`, one small file in his private folder. */
@Serializable
public data class Round(
    val round: Int,
    /** The round before this one. Only the first has none. */
    val after: Int? = null,
    val story: RoundStory,
    val days: RoundDays,
    val people: RoundPeople,
) {
    public fun text(): String = json.encodeToString(serializer(), this)

    public companion object {
        public const val FILE: String = "round.json"
        private val json =
            Json {
                prettyPrint = true
                encodeDefaults = true
                explicitNulls = false
            }

        /**
         * Read strictly, because a slip here becomes a build in the hands of strangers. [earlier] is the round that this
         * one names in `after`.
         */
        public fun read(
            text: String,
            earlier: Round? = null,
        ): RoundReading =
            try {
                RoundReading.Whole(RoundReader(text).round().also { it.follow(earlier) })
            } catch (fault: RoundFault) {
                RoundReading.Refused(fault.field, fault.why)
            }

        private fun Round.follow(earlier: Round?) {
            if (after == null) return
            if (earlier?.round != after) wrong("after", "there is no round $after beside this one")
            val old = earlier.story
            if (old.title != story.title) wrong("title", "round $after was of ${old.title}")
            if (old.season != story.season) wrong("season", "round $after was of another season")
            if (old.through > story.through) wrong("through", "round $after went through episode ${old.through}")
            if (days.first < earlier.days.first) wrong("first", "round $after began on ${earlier.days.first}")
        }
    }
}

public sealed interface RoundReading {
    public data class Whole(
        val round: Round,
    ) : RoundReading

    /** One [field] is wrong, by the name it has in the file. */
    public data class Refused(
        val field: String,
        val why: String,
    ) : RoundReading
}

private class RoundFault(
    val field: String,
    val why: String,
) : IllegalArgumentException("$field: $why")

private fun wrong(
    field: String,
    why: String,
): Nothing = throw RoundFault(field, why)

private class RoundReader(
    private val text: String,
) {
    /** Every name that is written in the file, in its order. */
    private val written = names.findAll(text).map { it.groupValues.last() }.toList()

    fun round(): Round {
        val file = Fields(whole(), "round", "after", "story", "days", "people")
        val number = file.number("round", FIRST..Int.MAX_VALUE)
        val after = if (number == FIRST) null else file.number("after", FIRST until number)
        if (number == FIRST && "after" in file) wrong("after", "nothing comes before round 1")
        return Round(number, after, story(file), days(file), people(file))
    }

    /** JSON takes the last of two answers in silence. Every name but those of a placeholder stands once in the file, and those once in each. */
    private fun whole(): JsonObject {
        val all =
            try {
                Json.parseToJsonElement(text) as? JsonObject
            } catch (_: IllegalArgumentException) {
                null
            } ?: wrong(Round.FILE, "this is no JSON object")
        (written - ofPlaceholder).firstOrNull { it.times() > FIRST }?.let { wrong(it, TWICE) }
        return all
    }

    private fun story(file: Fields): RoundStory {
        val story = file.part("story", "title", "season", "through", "placeholders", ACCEPTED)
        val title = story.text("title")
        TitleId.of(title).getOrNull() ?: wrong("title", "this is no name of a title")
        val season = story.number("season", FIRST..MOST)
        val through = story.number("through", FIRST..MOST)
        val placeholders = yeses(story, "placeholders")
        val accepted = if (ACCEPTED in story) yeses(story, ACCEPTED) else null
        val rows = placeholders.size + accepted.orEmpty().size
        ofPlaceholder.firstOrNull { it.times() > rows }?.let { wrong(it, TWICE) }
        return RoundStory(title, season, through, placeholders, accepted)
    }

    private fun String.times(): Int = written.count { it == this }

    private fun yeses(
        story: Fields,
        name: String,
    ): List<PlaceholderYes> =
        story.list(name).map { row ->
            if (row !is JsonObject) wrong(name, "one is no asset with a digest")
            val yes = Fields(row, *ofPlaceholder.toTypedArray())
            val digest = yes.text("digest")
            if (!digests.matches(digest)) wrong("digest", "expected 64 signs of 0 to 9 and a to f")
            PlaceholderYes(yes.text("asset"), digest)
        }

    private fun days(file: Fields): RoundDays {
        val days = file.part("days", "first", "last")
        val (first, last) = days.day("first") to days.day("last")
        if (last < first) wrong("last", "the last day is before the first")
        return RoundDays(first, last)
    }

    private fun people(file: Fields): RoundPeople {
        val people = file.part("people", "most", "languages", "finishFirst", "finishLast")
        val most = people.number("most", FIRST..Invitation.DOORS)
        val spoken = people.list("languages").map(::language)
        if (spoken.isEmpty() || spoken.distinct() != spoken) wrong("languages", "name each once, and at least one")
        val first = people.number("finishFirst", NOBODY..most)
        return RoundPeople(most, spoken, first, people.number("finishLast", NOBODY..first))
    }

    private fun language(row: JsonElement): PanelLanguage {
        val name = (row as? JsonPrimitive)?.contentOrNull
        return PanelLanguage.entries.find { it.name.lowercase() == name }
            ?: wrong("languages", "$name is not one of them")
    }

    private companion object {
        const val NOBODY = 0
        const val FIRST = 1
        const val MOST = 99
        const val TWICE = "it stands there twice"
        const val ACCEPTED = "accepted"
        val ofPlaceholder = setOf("asset", "digest")
        val names = Regex(""""(\w+)"\s*:""")
        val digests = Regex("[0-9a-f]{64}")
    }
}

/** One object of the file, with all the [names] it may have. */
private class Fields(
    private val row: JsonObject,
    vararg names: String,
) {
    init {
        (row.keys - names.toSet()).firstOrNull()?.let { wrong(it, "this name is not known here") }
    }

    operator fun contains(name: String): Boolean = name in row

    private fun value(name: String): JsonElement = row[name] ?: wrong(name, "it is missing")

    fun part(
        name: String,
        vararg names: String,
    ): Fields = Fields(value(name) as? JsonObject ?: wrong(name, "expected { ... }"), *names)

    fun list(name: String): List<JsonElement> = value(name) as? JsonArray ?: wrong(name, "expected [ ... ]")

    fun text(name: String): String =
        (value(name) as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content
            ?: wrong(name, "expected words in quotation marks")

    fun number(
        name: String,
        within: IntRange,
    ): Int =
        (value(name) as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it in within }
            ?: wrong(name, "expected a number from ${within.first} to ${within.last}")

    fun day(name: String): PanelDay =
        try {
            Json.decodeFromJsonElement(PanelDay.serializer(), value(name))
        } catch (_: SerializationException) {
            wrong(name, "expected a day like 2027-01-31")
        }
}
