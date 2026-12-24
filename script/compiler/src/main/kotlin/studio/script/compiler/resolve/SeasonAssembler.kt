package studio.script.compiler.resolve

import studio.kernel.AppId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.Compiler
import studio.script.compiler.ast.AstBuilder
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.bind.Overrides
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.parse.SourceIndex
import studio.script.compiler.read.TitleSource
import studio.script.compiler.readLines
import studio.script.model.EpisodeRef
import studio.script.model.PacingProfile
import studio.script.model.SeasonDef
import studio.script.model.Vocab
import kotlin.io.path.invariantSeparatorsPathString

/** A failed file occupies its manifest slot and owns its parse errors. */
public data class SeasonEpisode(
    val entry: EpisodeRef,
    val ast: EpisodeAst?,
    val problems: List<Problem>,
    val bindings: EpisodeBindings = EpisodeBindings(),
    val branches: List<BranchBlock> = emptyList(),
) {
    public val number: Int get() = ast?.number ?: entry.number
    public val media: Map<SourceRef, MediaMessage> get() = bindings.media
    public val notes: NoteBindings get() = bindings.notes
}

public data class EpisodeBindings(
    val media: Map<SourceRef, MediaMessage> = emptyMap(),
    val notes: NoteBindings = NoteBindings(emptyList(), emptyList()),
    val overrides: Overrides = Overrides(),
)

public data class SeasonRegistries(
    val pins: PinRegistry,
    val flags: FlagRegistry,
)

@Suppress("LongParameterList")
public data class SeasonTree(
    val season: SeasonDef,
    val episodes: List<SeasonEpisode>,
    val resolved: ResolvedEpisodes,
    val registries: SeasonRegistries,
    val problems: List<Problem>,
    val apps: Set<AppId> = emptySet(),
    val pacing: PacingProfile = PacingProfile(),
    val vocab: Vocab = Vocab(),
) {
    public val pins: PinRegistry get() = registries.pins
    public val flags: FlagRegistry get() = registries.flags
}

public object SeasonAssembler {
    private const val FIRST = 1

    /** Frame text is for the author only. Neither the tree nor the compiled reports retain the index. */
    public fun assemble(
        source: TitleSource,
        season: SeasonDef,
        strict: Boolean = false,
        render: ((String) -> Unit)? = null,
    ): SeasonTree {
        val scripts = if (render == null) null else mutableMapOf<String, String>()
        val files =
            season.episodes
                .map { entry ->
                    val file = "seasons/${season.id}/${entry.file}"
                    val result = parse(source, file, scripts)
                    SeasonEpisode(entry, result.getOrNull(), result.problemsOrEmpty())
                }.sortedBy { it.number }
        val tree = resolve(source, season, files, strict)
        if (render != null && scripts != null) render(SourceIndex(scripts).render(tree.problems))
        return tree
    }

    private fun parse(
        source: TitleSource,
        file: String,
        scripts: MutableMap<String, String>?,
    ): Outcome<EpisodeAst> {
        // Compare the manifest spelling with approved files before invoking any platform path parser.
        val path = source.scripts.firstOrNull { source.titleDir.relativize(it).invariantSeparatorsPathString == file }
        if (path == null) {
            val problem =
                Problem(
                    ProblemCode.SEMANTIC_SCRIPT_MISSING,
                    Severity.ERROR,
                    "The listed episode file is missing or has an invalid name.",
                    SourceRef(file, FIRST),
                )
            return Outcome.Err(listOf(problem))
        }
        return Compiler
            .load(source, path)
            .flatMap(::readLines)
            .flatMap { input ->
                scripts?.put(input.file, input.lines.joinToString("\n"))
                val tokens = input.lines.mapIndexedNotNull { index, line -> Lexer.lex(line, index.inc()) }
                EpisodeParser.parse(tokens, input.file, source.manifest.vocab)
            }.flatMap(AstBuilder::build)
    }

    internal fun resolve(
        source: TitleSource,
        season: SeasonDef,
        files: List<SeasonEpisode>,
        strict: Boolean,
        pattern: Outcome<Regex>? = PinRegistry.pattern(source.titleDir.resolve("rules.toml")),
    ): SeasonTree {
        val asts = files.mapNotNull { it.ast }
        val resolved = ResolveEpisodes.resolve(asts, source.manifest, source.cast, strict)
        val pins =
            pattern?.getOrNull()?.let { PinRegistry.build(asts, resolved.contexts, it) }
                ?: PinRegistry.build(asts, resolved.contexts)
        val flags = FlagRegistry.build(asts, source.manifest.meters)
        val entries = files.map { bind(it, resolved, flags) }
        val problems =
            buildList {
                addAll(numbering(season, entries))
                entries.forEach { addAll(it.problems) }
                addAll(resolved.problems)
                addAll(pattern?.problemsOrEmpty().orEmpty())
                addAll(pins.problems)
                addAll(flags.problems)
            }
        return SeasonTree(
            season,
            entries,
            resolved,
            SeasonRegistries(pins, flags),
            problems,
            source.manifest.apps
                .map {
                    it.id
                }.toSet(),
            source.manifest.pacing,
            source.manifest.vocab,
        )
    }

    private fun numbering(
        season: SeasonDef,
        files: List<SeasonEpisode>,
    ): List<Problem> =
        files.mapIndexedNotNull { index, file ->
            val expected = index.inc()
            if (file.number == expected && file.entry.number == expected) return@mapIndexedNotNull null
            Problem(
                ProblemCode.SEMANTIC_EPISODE_GAP,
                Severity.ERROR,
                "Expected episode $expected, manifest lists ${file.entry.number} and script has ${file.number}",
                SourceRef("seasons/${season.id}/${file.entry.file}", FIRST),
            )
        }

    private fun bind(
        file: SeasonEpisode,
        resolved: ResolvedEpisodes,
        flags: FlagRegistry,
    ): SeasonEpisode {
        val ast = file.ast ?: return file
        val media = MediaTags.extract(ast)
        val notes = NoteBinder.bind(ast, resolved.contexts, media.value)
        val paired = VoicePairing.pair(ast, media.value)
        // Branch offsets must address the final timeline after transcript bubbles have been consumed.
        val blocks = BranchBlocks.build(paired.value.episode, flags)
        return file.copy(
            ast = paired.value.episode,
            bindings = EpisodeBindings(paired.value.media, notes.value),
            branches = blocks.blocks,
            problems = file.problems + media.warnings + notes.warnings + paired.warnings + blocks.problems,
        )
    }
}
