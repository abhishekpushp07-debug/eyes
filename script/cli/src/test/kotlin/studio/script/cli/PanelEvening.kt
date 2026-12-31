package studio.script.cli

import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.Away
import studio.panel.BrokenHow
import studio.panel.LostWhy
import studio.panel.MissKind
import studio.panel.PanelDay
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelRecord
import studio.panel.PanelWords
import studio.panel.PanelYes
import studio.script.model.seal.BuildMark
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.assertEquals

/** A private folder, the practice title beside it, and made-up players who hand in their files. */
internal class PanelEvening(
    val folder: Path,
    val title: Path,
) {
    init {
        Fixtures
            .repoRoot()
            .resolve("titles/_fixtures/mini")
            .toFile()
            .copyRecursively(title.toFile(), overwrite = true)
    }

    val sheet by lazy { ScriptSheet.all(title).first() }
    val page: String get() = Files.readString(folder.resolve(PanelFolder.PAGE))
    val today = LocalDate.now().toEpochDay().toInt()
    private var players = NOBODY

    fun panel(vararg words: String): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val code = runCli(arrayOf("panel", *words), folder, PrintStream(bytes, true, Charsets.UTF_8))
        return code to bytes.toString(Charsets.UTF_8)
    }

    fun write(): String {
        val (code, said) = panel("page", "$folder", "$title")
        assertEquals(SUCCESS, code, said)
        return page
    }

    /** The last step of the line with these [words], or with `^` its first. */
    private fun place(words: String): PanelLine {
        val steps = sheet.rows.first { words.removePrefix(BEGIN) in it.text }.steps
        return sheet.at.copy(line = if (words.startsWith(BEGIN)) steps.first() else steps.last())
    }

    /** `days ago, what, words of the line, more`. */
    fun record(text: String): PanelRecord {
        val (ago, kind, words, more) = "$text,,".split(",").map(String::trim)
        val day = PanelDay(today - ago.toInt())
        val at = place(words)
        return when (kind) {
            "left" -> PanelRecord.Left(at, day)
            "stop" -> PanelRecord.Stop(at, day, Away.valueOf(more))
            "broken" -> PanelRecord.Broken(at, day, BrokenHow.valueOf(more))
            "lost" -> PanelRecord.Lost(at, day, LostWhy.entries.find { it.name == more })
            "tool" -> PanelRecord.Miss(at, day, MissKind.TOOL, more.toInt())
            "option" -> PanelRecord.Miss(at, day, MissKind.OPTION, FIRST, more.toInt())
            "solved" -> PanelRecord.Solved(at, day, more.toInt())
            "tonight" -> PanelRecord.Answer(at, day, AfterQuestion.NEXT_TONIGHT, AfterAnswer.valueOf(more))
            else -> PanelRecord.Finished(at, day)
        }
    }

    /** His file is [handed] in so many days ago, or does not say when. */
    fun player(
        vararg records: String,
        yes: PanelYes = PanelYes(FIRST, FIRST),
        mark: BuildMark = BuildMark.create(ByteArray(BuildMark.LENGTH) { players.toByte() }),
        remark: String? = null,
        handed: Int? = NOBODY,
    ) {
        val all = records.map(::record)
        val words = listOfNotNull(remark?.let { PanelWords(all.last().at, all.last().day, it, true) })
        val file = PanelFile(mark, yes, all, words)
        Files.writeString(
            folder.resolve("from player ${players++}.txt"),
            file.text(handed?.let { PanelDay(today - it) }),
        )
    }

    /**
     * Six stop on the same day at the same line, two say that it lost them, and one never comes back. All of them began
     * three weeks ago, and all are through: seven at the end, two because nothing has come from them for two weeks.
     */
    fun nine() {
        for (number in FIRST..SIX) {
            player(
                "20, solved, What do you do with, 0",
                "3, tool, CLOCK, 1",
                "2, stop, Someone just, DAY",
                "1, end, inside.",
            )
        }
        player(
            "4, lost, Someone just returned, WHO",
            "4, solved, CLOCK, 1",
            "3, end, inside.",
            "3, tonight, inside., YES",
        )
        player(
            "24, lost, Someone just returned",
            "23, stop, Someone just returned, LONGER",
            "23, option, Which number, 1",
            "22, left, Which number",
            handed = TWENTY,
        )
        player("30, option, Which number, 1", "30, left, Search the old")
    }

    private companion object {
        const val BEGIN = "^"
        const val NOBODY = 0
        const val FIRST = 1
        const val SIX = 6
        const val TWENTY = 20
    }
}

private const val MINUTE_NS = 60_000_000_000L
private const val PAUSE_MS = 20L

internal fun until(done: () -> Boolean) {
    val end = System.nanoTime() + MINUTE_NS
    while (!done()) {
        check(System.nanoTime() < end) { "It took more than a minute" }
        Thread.sleep(PAUSE_MS)
    }
}
