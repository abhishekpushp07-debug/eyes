package studio.script.compiler

import org.junit.rules.TemporaryFolder
import studio.kernel.EpisodeClock
import studio.kernel.FlagExpr
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.Split
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.script.compiler.read.LexiconReader
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.read.TextInspection
import studio.script.compiler.report.EmojiAudit
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ThreadNames
import studio.script.model.Vocab
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path

private const val FIRST = 1
private const val BAD_BYTE: Byte = -1
private const val VALID = "titles/_fixtures/bad-manifests/valid."

internal fun priorDiagnosticCases(): Map<ProblemCode, DiagnosticFixture> =
    kernelCases() + manifestCases() + titleCases() + encodingCases()

private fun kernelCases() =
    mapOf(
        ProblemCode.PARSE_TIME to DiagnosticFixture(::timeCase, "Invalid time. Use 24-hour HH:mm."),
        ProblemCode.PARSE_FLAG_EXPR to
            DiagnosticFixture(::flagCase, "Incomplete flag expression. Name a flag after every sign."),
        ProblemCode.SEMANTIC_BRANCH_UNSATISFIABLE to
            DiagnosticFixture(::flagCase, "One branch both requires and excludes a flag. Remove one condition."),
        ProblemCode.PARSE_QUOTE_UNBALANCED to
            DiagnosticFixture(::quoteCase, "A quote has no partner. Close the quoted text."),
        ProblemCode.SEMANTIC_CLOCK_BACK to
            DiagnosticFixture(::clockCase, "Time moves backwards. Check the order and day of both messages."),
        ProblemCode.SEMANTIC_THREAD_PREFIX_UNKNOWN to
            DiagnosticFixture(::prefixCase, "Unknown channel prefix. Use a prefix declared by the title."),
    )

private fun manifestCases() =
    mapOf(
        ProblemCode.SEMANTIC_EPISODE_GAP to
            DiagnosticFixture(::gapCase, "The script number and season order disagree. Check both episode numbers."),
        ProblemCode.SEMANTIC_DUPLICATE_ID to
            DiagnosticFixture(::castCase, "An identifier is repeated. Give each entry a distinct ID."),
        ProblemCode.SEMANTIC_DUPLICATE_ALIAS to
            DiagnosticFixture(::castCase, "Two contacts share a speaker name. Choose distinct names and aliases."),
        ProblemCode.SEMANTIC_CONTACT_UNKNOWN to
            DiagnosticFixture(::castCase, "A thread names an absent member. Add the contact or correct the member ID."),
        ProblemCode.SEMANTIC_APP_UNKNOWN to
            DiagnosticFixture(::titleCase, "An app ID is undeclared. Add the app or correct the reference."),
        ProblemCode.SEMANTIC_TOOL_EMPTY to
            DiagnosticFixture(::titleCase, "A tool label is blank. Write a visible label."),
        ProblemCode.SEMANTIC_EPISODE_SEQUENCE to
            DiagnosticFixture(::titleCase, "Episode numbers skip or repeat. Number each season consecutively from 1."),
        ProblemCode.SEMANTIC_SCRIPT_MISSING to
            DiagnosticFixture(::titleCase, "A listed script is absent. Restore it or correct its filename."),
        ProblemCode.SEMANTIC_SCRIPT_UNLISTED to
            DiagnosticFixture(
                ::titleCase,
                "A script has no episode entry. List it in its season or move it outside the title.",
            ),
        ProblemCode.SEMANTIC_CAST_ME to
            DiagnosticFixture(::castCase, "The player is missing or repeated. Mark exactly one contact as ME."),
        ProblemCode.SEMANTIC_CONTACT_NAME to
            DiagnosticFixture(::castCase, "Blank contact name. Give the speaker a visible name."),
        ProblemCode.SEMANTIC_TYPING_RANGE to
            DiagnosticFixture(::castCase, "Invalid typing speed or delay. Use a positive speed and ordered delays."),
    )

private fun titleCases() =
    mapOf(
        ProblemCode.SEMANTIC_PATTERN_INVALID to
            DiagnosticFixture(::titleCase, "Invalid event pattern. Check the regular expression and close its groups."),
        ProblemCode.SEMANTIC_METER_RANGE to
            DiagnosticFixture(
                ::titleCase,
                "The meter starts outside its limits. Put its start between the minimum and maximum.",
            ),
        ProblemCode.SEMANTIC_TOKEN_UNKNOWN to
            DiagnosticFixture(::titleCase, "Unknown phone token. Check the token name against the supported list."),
        ProblemCode.SEMANTIC_BATTERY_RANGE to
            DiagnosticFixture(::titleCase, "Battery is out of range. Use a percentage from 0 to 100."),
        ProblemCode.SEMANTIC_PACING_RANGE to
            DiagnosticFixture(::titleCase, "Pacing multiplier is out of range. Check the title pacing limits."),
        ProblemCode.PARSE_KEY_UNKNOWN to
            DiagnosticFixture(::titleCase, "Unrecognized setting. Check the key spelling and table."),
        ProblemCode.PARSE_TOML to
            DiagnosticFixture(::titleCase, "Malformed TOML. Check brackets, quotes and values at this location."),
        ProblemCode.PARSE_KEY_MISSING to
            DiagnosticFixture(::titleCase, "A required setting is missing. Supply its value in this table."),
        ProblemCode.PARSE_VALUE_INVALID to
            DiagnosticFixture(::titleCase, "Wrong value type. Follow the field format in the title template."),
        ProblemCode.SEMANTIC_LEXICON_KEY_UNKNOWN to
            DiagnosticFixture(::lexiconCase, "Unknown lexicon key. Use an existing interface text key."),
        ProblemCode.SEMANTIC_EMOJI_VERSION to
            DiagnosticFixture(
                ::emojiCase,
                "Newer emoji may appear blank. Choose an older equivalent or include a fallback.",
            ),
    )

private fun encodingCases() =
    mapOf(
        ProblemCode.PARSE_TEXT_BOM to
            DiagnosticFixture(
                ::textCase,
                "An invisible mark stands before the first line. Save the file as UTF-8, not as UTF-8 with BOM.",
            ),
        ProblemCode.PARSE_TEXT_CRLF to
            DiagnosticFixture(::textCase, "Windows line endings detected. Save with LF line endings."),
        ProblemCode.PARSE_TEXT_NFC to
            DiagnosticFixture(
                ::textCase,
                "A letter and its accent are stored as two characters here. Delete the letter and type it again.",
            ),
        ProblemCode.PARSE_TEXT_TAB to DiagnosticFixture(::textCase, "Tab in script. Replace it with spaces."),
        ProblemCode.PARSE_TEXT_ZERO_WIDTH to
            DiagnosticFixture(::textCase, "Invisible formatting character. Delete the stray zero-width character."),
        ProblemCode.PARSE_TEXT_UTF8 to
            DiagnosticFixture(::textCase, "Invalid UTF-8. Re-export from the original text using UTF-8."),
        ProblemCode.PARSE_TEXT_LINE_LENGTH to
            DiagnosticFixture(::textCase, "Line is too long. Split it into lines of at most 4,000 characters."),
        ProblemCode.PARSE_TEXT_CONTROL to
            DiagnosticFixture(
                ::textCase,
                "Control character in text. Remove it from the source.",
            ),
    )

// Kernel parsers accept single tokens. The fixture's only source line supplies their file location.
private fun token(
    file: Path,
    parse: (String) -> List<Problem>,
): List<Problem> {
    val text = diagnosticSource(file).trimEnd('\n')
    require('\n' !in text)
    val ref = SourceRef(file.fileName.toString(), FIRST)
    return parse(text).map { if (it.ref == null) it.copy(ref = ref) else it }
}

private fun timeCase(file: Path) = token(file) { StoryClock.parse(it).problemsOrEmpty() }

private fun flagCase(file: Path) = token(file) { FlagExpr.parse(it).problemsOrEmpty() }

private fun quoteCase(file: Path) = token(file) { Split.outsideQuotes(it).warnings }

private fun prefixCase(file: Path) = token(file) { ThreadNames.classify(it, Vocab()).warnings }

private fun clockCase(file: Path) =
    token(file) { text ->
        val clocks = text.split(" ").map { requireNotNull(StoryClock.parse(it).getOrNull()) }
        EpisodeClock.assign(requireNotNull(StoryDate.parse("1 Jan 2028").getOrNull()), clocks).warnings
    }

private fun titleCase(file: Path) = manifestCase(file, "title")

private fun castCase(file: Path) = manifestCase(file, "cast")

private fun manifestCase(
    file: Path,
    kind: String,
) = inTitle { dir ->
    Files.writeString(dir.resolve("$kind.toml"), diagnosticSource(file))
    ManifestReader.read(dir).flatMap(ManifestRules::validate).problemsOrEmpty()
}

private fun lexiconCase(file: Path) =
    inTitle { dir ->
        Files.writeString(dir.resolve("lexicon.toml"), diagnosticSource(file))
        LexiconReader.read(dir).problemsOrEmpty()
    }

private fun emojiCase(file: Path) =
    inTitle { dir ->
        Files.writeString(dir.resolve("seasons/s1/e1.story"), diagnosticSource(file))
        EmojiAudit.write(dir, dir.resolve("reports")).problemsOrEmpty()
    }

private fun inTitle(check: (Path) -> List<Problem>): List<Problem> {
    val temp = TemporaryFolder()
    temp.create()
    return try {
        val dir = temp.root.toPath()
        for (kind in listOf("title", "cast")) {
            Files.writeString(dir.resolve("$kind.toml"), Fixtures.read("$VALID$kind.toml"))
        }
        Files.createFile(Files.createDirectories(dir.resolve("seasons/s1")).resolve("e1.story"))
        check(dir)
    } finally {
        temp.delete()
    }
}

private fun textCase(file: Path): List<Problem> {
    val text = diagnosticSource(file).trimEnd('\n')
    val bytes =
        if (text == "\\xFF") {
            byteArrayOf(BAD_BYTE)
        } else {
            text
                .replace("\\r", "\r")
                .replace("\\n", "\n")
                .replace("\\t", "\t")
                .replace("\\uFEFF", "\uFEFF")
                .replace("\\u0301", "\u0301")
                .replace("\\u200B", "\u200B")
                .replace("\\u0001", "\u0001")
                .encodeToByteArray()
        }
    return TextInspection(file.fileName.toString()) { _, _ -> }.inspect(bytes)
}

private fun gapCase(file: Path) =
    inTitle { dir ->
        Files.writeString(dir.resolve("seasons/s1/e1.story"), diagnosticSource(file))
        val source = requireNotNull(ManifestReader.read(dir).getOrNull())
        SeasonAssembler.assemble(source, source.manifest.seasons.single()).problems
    }
