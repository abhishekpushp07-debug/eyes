package studio.script.compiler.bind

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import studio.script.compiler.report.address
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.story.StoryTable
import studio.script.model.story.Words

private val answers = ListSerializer(ListSerializer(Target.serializer()))
private val name = Regex("""(?<episode>[a-z0-9-]+\.e\d+)\.(q(?<question>\d+)|b\d+)""")

internal enum class Said { OPEN, YES, NO, LATER }

/** `book/second-look.toml`. Only checked: the compiler works the answers into the questions, and no player reads them. */
@Serializable
internal data class LookRows(
    val look: List<SecondWord>,
) {
    companion object {
        val TABLE: StoryTable<LookRows> = StoryTable("second-look", serializer())
    }
}

/**
 * One beat the writer was asked about. The tool writes [story] and [earlier] when it asks: which story it had read, and
 * what each option was answered with at that time. The writer adds [answer] and [why].
 */
@Serializable
internal data class SecondWord(
    @property:Words(false)
    val item: String,
    @property:Words(false)
    val answer: String = "",
    @property:Words(false)
    val why: String = "",
    @property:Words(false)
    val story: String,
    @property:Words(false)
    val earlier: String,
) {
    init {
        require(name.matches(item)) { "'$item' is no beat. It is written like s1.e3.q2 or s1.e3.b14" }
        require(answer.isBlank() || said != Said.OPEN) { "Answer yes, no or later, or leave it empty" }
        require(said !in setOf(Said.YES, Said.NO) || why.isNotBlank()) { "A yes and a no need a why" }
        require(runCatching { was }.isSuccess) { "Leave 'earlier' as the tool wrote it" }
    }

    val said: Said get() = Said.entries.firstOrNull { it.name.equals(answer.trim(), ignoreCase = true) } ?: Said.OPEN

    /** The earlier answers of each option. */
    val was: List<List<Target>> get() = Json.decodeFromString(answers, earlier)
    val question: Int? get() = part("question")?.toIntOrNull()?.dec()

    fun isAbout(pack: EpisodePack): Boolean = part("episode") == pack.address

    private fun part(of: String): String? =
        name
            .matchEntire(item)
            ?.groups
            ?.get(of)
            ?.value

    fun toToml(): String {
        val keys = listOf("item" to item, "answer" to "", "why" to "", "story" to story, "earlier" to earlier)
        return keys.joinToString("\n", "[[look]]\n", "\n") { (key, value) -> "$key = ${JsonPrimitive(value)}" }
    }

    companion object {
        fun ask(
            item: String,
            story: String,
            was: List<List<Target>>,
        ): SecondWord = SecondWord(item, story = story, earlier = Json.encodeToString(answers, was))
    }
}
