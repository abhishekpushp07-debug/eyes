package studio.script.cli

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.Compiler
import studio.script.compiler.bind.Binder
import studio.script.compiler.checkSeason
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.ArtBrief
import studio.script.compiler.report.Clues
import studio.script.compiler.report.EndingReport
import studio.script.compiler.report.MissingPage
import studio.script.compiler.report.NeedsTable
import studio.script.compiler.report.OpenThreads
import studio.script.compiler.report.ReviewSheet
import studio.script.compiler.report.Stats
import studio.script.compiler.report.VoiceBrief
import studio.script.compiler.report.WritingBrief
import studio.script.compiler.resolve.SeasonAssembler
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString

internal class Commands(
    private val root: Path,
    private val output: PrintStream,
) {
    private val guidance by lazy {
        val path = root.resolve("docs/dsl-diagnostics.md")
        if (Files.isRegularFile(path)) {
            Files
                .readAllLines(path)
                .mapNotNull { row ->
                    guideRow.matchEntire(row)?.destructured?.let { (code, text) -> code to text }
                }.toMap()
        } else {
            emptyMap()
        }
    }

    fun run(args: Args): Int {
        if (args.command == "diff") {
            val (old, new) = args.operands
            return Diff.write(root.resolve(old), root.resolve(new), output)
        }
        if (args.command == "save") return SaveDump(output).write(args.operands.map(root::resolve))
        val operand = args.operands.single()
        if (args.command == "explain") return explain(operand)
        val path = titlePath(operand) ?: return CONTENT_ERROR
        val loaded = ManifestReader.read(path).flatMap(ManifestRules::validate)
        val source = loaded.getOrNull()
        if (source == null) {
            val problems = loaded.problemsOrEmpty()
            return if (args.command ==
                "doctor"
            ) {
                Doctor(output, ::diagnostic).explainFailure(problems)
            } else {
                diagnostics(problems)
            }
        }
        if (args.command ==
            "doctor"
        ) {
            return Doctor(output, ::diagnostic).run(source, reports(source), loaded.problemsOrEmpty())
        }
        if (args.command == "media") return media(source, "--ask" in args.flags)
        if (args.command == MISSING_REPORT) return SeasonReports(root, output, ::diagnostics).missing(source)
        return diagnostics((loaded.problemsOrEmpty() + execute(source, args)).distinct())
    }

    private fun media(
        source: TitleSource,
        ask: Boolean,
    ): Int {
        val fits = PrivatePages(source, reports(source), output).media(ask)
        return if (fits.getOrNull() ==
            true
        ) {
            SUCCESS
        } else {
            diagnostics(fits.problemsOrEmpty()).coerceAtLeast(CONTENT_ERROR)
        }
    }

    private fun execute(
        source: TitleSource,
        args: Args,
    ): List<Problem> {
        val options = CompileOptions(strict = "--strict" in args.flags, release = "--release" in args.flags)
        return when (args.command) {
            "check" -> {
                val checked = Compiler.compile(source, options)
                checked.reports["film"]?.let(output::appendLine)
                checked.problems
            }

            "compile" -> {
                val emitted = Emitter.emit(source, root.resolve(args.out ?: "build/titles"), options)
                emitted.getOrNull()?.let { output.appendLine("Compiled $it") }
                emitted.problemsOrEmpty()
            }

            else -> {
                page(source, args)
            }
        }
    }

    /** What only tells the writer something and makes no pack. */
    private fun page(
        source: TitleSource,
        args: Args,
    ): List<Problem> =
        when (args.command) {
            "stats" -> {
                stats(source)
            }

            "branches" -> {
                writeBranches(source, reports(source), "--words" in args.flags, output)
            }

            "missing" -> {
                missing(source)
            }

            "ledger" -> {
                PrivatePages(source, reports(source), output).ledger()
            }

            "threads" -> {
                threads(source)
            }

            "endings" -> {
                endings(source)
            }

            else -> {
                brief(source, args)
            }
        }

    private fun titlePath(operand: String): Path? {
        val input = Path.of(operand)
        val named = root.resolve("titles").resolve(input)
        val fixture = root.resolve("titles/_fixtures").resolve(input)
        val path =
            when {
                input.isAbsolute || input.nameCount != SINGLE_COMPONENT || operand == "." -> {
                    root
                        .resolve(
                            input,
                        ).normalize()
                }

                Files.isDirectory(named) -> {
                    named
                }

                Files.isDirectory(fixture) -> {
                    fixture
                }

                else -> {
                    named
                }
            }
        val real = if (Files.exists(path)) path.toRealPath() else path
        if (privatePath(real.toString())) {
            output.appendLine("Protected title path")
            return null
        }
        return real
    }

    private fun explain(code: String): Int {
        val text = guidance[code] ?: if (code == "PARSE_LINE") "Check the prefix or message time and speaker." else null
        if (text == null) {
            output.appendLine("Unknown diagnostic code")
            return USAGE
        }
        output.appendLine(text)
        return SUCCESS
    }

    private fun missing(source: TitleSource): List<Problem> {
        val found = Emitter.look(source)
        val needs = found.getOrNull()?.needs ?: return found.problemsOrEmpty()
        val page = Files.createDirectories(reports(source)).resolve("missing.html")
        Files.writeString(page, MissingPage.of(needs))
        needs.filter { it.lacks.isNotEmpty() }.forEach { output.appendLine("$it") }
        output.appendLine("${needs.count { it.lacks.isEmpty() }} of ${needs.size} are ready · $page")
        return emptyList()
    }

    private fun threads(source: TitleSource): List<Problem> {
        val seasons = source.manifest.seasons.map { checkSeason(source, it) }
        val page = root.resolve("build/reports/threads/${source.manifest.id}.md")
        val text = OpenThreads.page(source, seasons)
        if (text == null) {
            output.appendLine("This title has no book/threads.toml")
        } else {
            Files.createDirectories(page.parent)
            Files.writeString(page, text)
            output.appendLine("$page")
        }
        return seasons.flatMap { it.problems }.distinct()
    }

    private fun endings(source: TitleSource): List<Problem> {
        val seasons = source.manifest.seasons.map { checkSeason(source, it) }
        val report = EndingReport(source, seasons)
        output.append(report.page())
        val index = root.resolve("build/titles/${source.manifest.id}/index.json")
        if (Files.isRegularFile(index)) {
            val page = root.resolve("build/reports/season/endings.json")
            Files.createDirectories(page.parent)
            Files.writeString(page, report.json(Files.readAllBytes(index)))
            output.appendLine("$page")
        } else {
            output.appendLine("Compile the title first, the report for the season belongs to one build")
        }
        return seasons.flatMap { it.problems }.distinct()
    }

    private fun stats(source: TitleSource): List<Problem> {
        val keywords = Stats.proofKeywords(source.titleDir.resolve("rules.toml"))
        val parsed =
            source.scripts.associate { path ->
                val file = source.titleDir.relativize(path).invariantSeparatorsPathString
                path to EpisodeParser.parse(Lexer.lines(Files.readString(path)), file, source.manifest.vocab)
            }
        output.appendLine("Episode\tWords\tMessages\tPins\tProof\tOther choices")
        for (season in source.manifest.seasons) {
            val directory = source.titleDir.resolve("seasons/${season.id}")
            val episodes = parsed.filterKeys { it.parent == directory }.values.mapNotNull { it.getOrNull() }
            for (row in Stats.season(episodes, keywords.getOrNull().orEmpty())) {
                output.appendLine(
                    listOf(
                        row.episode,
                        row.words,
                        row.messages,
                        row.pins,
                        row.proof,
                        row.otherChoices,
                    ).joinToString("\t"),
                )
            }
        }
        return keywords.problemsOrEmpty() + parsed.values.flatMap { it.problemsOrEmpty() }
    }

    private fun brief(
        source: TitleSource,
        args: Args,
    ): List<Problem> {
        val seasons = source.manifest.seasons.map { Binder.bind(source, SeasonAssembler.assemble(source, it)) }
        val directory = reports(source)
        val count =
            when (args.command) {
                "art-brief" -> {
                    for (tree in seasons) {
                        val overrides = tree.episodes.flatMap { it.bindings.overrides.choices.keys }.toSet()
                        val reports =
                            if (seasons.size ==
                                SINGLE_COMPONENT
                            ) {
                                directory
                            } else {
                                directory.resolve(tree.season.id.value)
                            }
                        ReviewSheet.write(source, tree, reports, overrides)
                    }
                    ArtBrief.write(source, seasons, directory).size
                }

                "voice-brief" -> {
                    VoiceBrief.write(seasons, directory).size
                }

                "needs" -> {
                    NeedsTable.write(source, seasons, directory).size
                }

                "clues" -> {
                    Clues.write(source, seasons, directory, "--words" in args.flags).size
                }

                else -> {
                    WritingBrief.write(source, seasons, directory).size
                }
            }
        output.appendLine("$count rows in $directory")
        return seasons.flatMap { it.problems }
    }

    fun reports(source: TitleSource): Path = root.resolve("build/reports/titles").resolve(source.manifest.id.value)

    fun diagnostics(problems: List<Problem>): Int {
        problems.forEach { output.appendLine(diagnostic(it)) }
        return if (problems.any { it.severity == Severity.ERROR }) CONTENT_ERROR else SUCCESS
    }

    fun diagnostic(problem: Problem): String {
        val ref = problem.ref
        val file = ref?.file?.takeUnless { privatePath(it) } ?: "title"
        val location = ref?.let { "$file:${it.line}: " } ?: "$file: "
        val code = problem.code.name
        val detail = problem.message.substringBefore('\n').replace('\r', ' ')
        // A missing direct chat and a heading inherited from a branch need different advice.
        val message = if (problem.code == ProblemCode.SEMANTIC_CONTEXT_LEAK) detail else guidance[code] ?: detail
        return "$location${problem.severity.name.lowercase()} $code $message"
    }

    private fun privatePath(path: String): Boolean =
        path.split('/', '\\').any { it.equals("builders", ignoreCase = true) }

    private companion object {
        const val SINGLE_COMPONENT = 1
        val guideRow = Regex("""\| `([A-Z_0-9]+)` \| (.*?) \|""")
    }
}
