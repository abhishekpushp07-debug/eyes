import studio.script.model.Skill
import studio.services.core.telemetry.*

// Derive keys, canonical order, enum names and integer intervals from the app codec.
fun main() {
    val title = TitleId.entries.first()
    val samples = listOf<Event>(
        EpisodeBegan(title, 1),
        EpisodeEnded(title, 1, 0),
        QuestionAnswered(title, 1, 1, Skill.entries.first(), 0, 0, false, 0),
        DecisionMade(title, 1, 1, 0),
        ComfortOn(title, 1, Comfort.entries.first())
    )
    fun names(values: Array<*>) = values.joinToString(", ", "[", "]") {
        val name = (it as Enum<*>).name
        require(name.matches(Regex("[A-Za-z0-9_]{1,48}")))
        "\"$name\""
    }
    println("// Generated from P46.04 and P46.05 by test/GenerateSchema.kt. Synthetic registry only.")
    println("export const languages = ${names(ReportLanguage.values())}")
    println("export const shapes: Record<string, boolean | string[] | [number, number]>[] = [")
    for (sample in samples) {
        // A new sealed subtype must be represented here and in the samples.
        when (sample) {
            is EpisodeBegan, is EpisodeEnded, is QuestionAnswered, is DecisionMade, is ComfortOn -> Unit
        }
        val json = EventJson.encode(sample)
        check(EventJson.decode(json) == sample)
        println("  {")
        for (part in json.drop(1).dropLast(1).split(',')) {
            val key = part.substringBefore(':').trim('"')
            val value = part.substringAfter(':')
            val rule = when {
                key == "kind" -> "[$value]"
                value.startsWith('"') -> names(sample.javaClass.getDeclaredField(key).type.enumConstants)
                value == "false" -> "true"
                else -> {
                    fun accepts(n: Int) = EventJson.decode(json.replace(part, "\"$key\":$n")) != null
                    val low = value.toInt()
                    check(!accepts(low - 1))
                    var high = low
                    while (accepts(high + 1)) check(++high < 65536)
                    "[$low, $high]"
                }
            }
            println("    $key: $rule,")
        }
        println("  },")
    }
    println("]")
}
