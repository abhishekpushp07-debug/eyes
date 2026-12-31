package studio.script.compiler.bind.story

import studio.script.compiler.CheckedSeason
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** A found phone that lies in front of the player for a quarter of an hour, and one thing wrong with it at a time. */
@Suppress("MagicNumber")
internal data class ExamTitle(
    val script: String = SCRIPT,
    val bind: String = BIND,
    /** The garage lies on the phone from the bag, and on his own in a story without that one. */
    val files: Map<String, String> =
        mapOf("book/phones.toml" to if (BAG in script) "$PHONES$GARAGE" else PHONES, "files.toml" to FILES),
    /** Whole episodes before this one. */
    val before: List<Pair<String, String>> = emptyList(),
) {
    fun compile(): CheckedSeason {
        val episodes = before + (script to bind)
        val beside =
            episodes.withIndex().associate { (index, texts) ->
                "seasons/s1/e${index + 1}.bind.toml" to
                    texts.second
            }
        return smallTitle(episodes.map { it.first }, files + beside)
    }

    fun script(
        old: String,
        new: String,
    ): ExamTitle = copy(script = script.changed(old, new))

    fun bind(
        old: String,
        new: String,
    ): ExamTitle = copy(bind = bind.changed(old, new))

    /** The one thing the writer reads, and the line of his file that it stands at. */
    fun refusal(): Refusal {
        val problem = compile().errors.let { all -> all.singleOrNull() ?: error(all.joinToString("\n") { it.message }) }
        val ref = checkNotNull(problem.ref)
        val text = if (ref.file.endsWith(".toml")) bind else script.told("book/phones.toml" in files)
        val line = if (ref.file == "files.toml") "" else text.trimIndent().lines()[ref.line - 1]
        return Refusal(line, problem.message)
    }

    data class Refusal(
        val line: String,
        val text: String,
    )

    private fun String.changed(
        old: String,
        new: String,
    ): String {
        assertContains(this, old)
        return replace(old, new)
    }

    companion object {
        private const val BAG = "# PHONE: Desk"
        private const val GARAGE = "folders = [\"garage\"]\n"

        fun assertGood(title: ExamTitle): Unit = assertEquals(emptyList(), title.compile().errors.map { it.message })
    }
}

/** The words of a season that come before the examined day. */
internal const val DAY_BEFORE = """
= EP 1 | The Day Before | 8 May 2031 | Nobody has a bag yet.
@ Nell
20:00 Nell: Look at this wall.
! 20:05 · Chats · Good night.
"""

private const val SCRIPT = """
= EP 1 | The Bag | 9 May 2031 | A phone in a bag.
@ Nell
10:00 Nell: She moved in on the fourteenth of July.
10:01 Nell: The bag is yours for a quarter of an hour.
# PHONE: Desk
@ Kit and Nell
10:02 Nell: Where did you leave the car?
? UNLOCK · What opens it?
- [ok] The day she moved in => It opens.
- [x] Four times one => It shakes.
- [x] Give it back => You close the bag.
? Who asks for the car?
- [ok] Nell does => So Nell has no key.
- [x] Leave it => You close the bag.
? What stands in front of the gate?
- [ok] The car => Nobody has moved it.
- [x] Leave it => You close the bag.
# PHONE: Ash
@ Nell
11:00 Nell: Thank you.
11:01 ME: It was not hers.
! 11:05 · Chats · One new message.
"""

private const val BIND = """
[[exam]]
phone = "found"
minutes = 16
note = "Bag 4"
custodian = "nell"

[[lock]]
id = "glass"
pad = { kind = "digits", length = 4, marks = [0, 1, 4, 7] }
minutes = 4
before = { phone = "found" }
at = "UNLOCK"
clues = ['message(mine-nell, 10.00, "She moved")']

[[photo]]
asset = "gate"
phone = "found"
album = "trips"

[[album]]
id = "trips"
name = "Trips"
phone = "found"

[[choice]]
at = "UNLOCK"
[[choice.option]]
at = "The day"
targets = ['text("1407")']
[[choice.option]]
at = "Four times"
targets = ['text("1111")']
[[choice.option]]
at = "Give it"
onTimeout = true

[[choice]]
at = "Who asks"
[[choice.option]]
at = "Nell"
targets = ['message(found-both, 10.02, "Where")']
[[choice.option]]
at = "Leave"
onTimeout = true

[[choice]]
at = "What stands"
[[choice.option]]
at = "The car"
targets = ['file(cars)']
[[choice.option]]
at = "Leave"
onTimeout = true

[[doc]]
id = "cars"
template = "typed"
pages = ["One line"]
"""

private const val FILES = """
[[folder]]
id = "garage"
name = "Garage"
[[file]]
id = "cars"
folder = "garage"
name = "Cars"
kind = "document"
date = "1 May 2031"
doc = "cars"
visibleFrom = "always"
"""
