package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.BranchBlocks
import studio.script.compiler.resolve.ContextResolver
import studio.script.compiler.resolve.FlagRegistry
import studio.script.compiler.resolve.MediaTags
import studio.script.compiler.resolve.NoteBinder
import studio.script.compiler.resolve.PinRegistry
import studio.script.compiler.resolve.SpeakerResolver
import studio.script.compiler.resolve.ThreadResolver
import studio.script.compiler.resolve.VoicePairing
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.test.assertNotNull

private val miniSource by lazy {
    assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/mini")).getOrNull())
}

internal fun phaseFourDiagnosticCases(): Map<ProblemCode, DiagnosticFixture> =
    parsingCases() + branchParsingCases() + resolutionCases() + mediaCases() + registryCases()

private fun parsingCases() =
    mapOf(
        ProblemCode.PARSE_HEADER to
            DiagnosticFixture(
                ::rawCase,
                "The episode header is incomplete or invalid. Supply its number, title, date and logline.",
            ),
        ProblemCode.PARSE_HEADER_POSITION to
            DiagnosticFixture(
                ::rawCase,
                "An episode has a missing or misplaced header. Put exactly one header on its first nonempty line.",
            ),
        ProblemCode.PARSE_LINE to
            DiagnosticFixture(
                ::rawCase,
                "The line has no recognized form. Check its prefix or message time and speaker. If it looks right, type its spaces again.",
            ),
        ProblemCode.PARSE_OPTION to
            DiagnosticFixture(::rawCase, "The option has an invalid tag. Use ok, x or a valid pin tag."),
        ProblemCode.PARSE_CHOICE_EMPTY to
            DiagnosticFixture(::rawCase, "The question has no answers. Add at least one option directly below it."),
        ProblemCode.PARSE_OPTION_LABEL_EMPTY to
            DiagnosticFixture(::rawCase, "The answer has no label. Add visible words before the arrow."),
        ProblemCode.PARSE_OPTION_ORPHAN to
            DiagnosticFixture(
                ::rawCase,
                "The option has no prompt. Put it directly after a prompt or its options.",
            ),
        ProblemCode.PARSE_PIN to
            DiagnosticFixture(::rawCase, "The pin is incomplete. Supply its ID, title and description."),
        ProblemCode.PARSE_FLAG_LOOKALIKE to
            DiagnosticFixture(
                ::astCase,
                "Braced text resembles a flag. Use an uppercase flag or write the text without braces.",
            ),
    )

private fun branchParsingCases() =
    mapOf(
        ProblemCode.PARSE_BRANCH_NESTED to
            DiagnosticFixture(
                ::rawCase,
                "A branch opens inside another branch. Close the first branch before opening the next.",
            ),
        ProblemCode.PARSE_BRANCH_STRAY to
            DiagnosticFixture(
                ::rawCase,
                "The branch ending has no opening. Remove it or supply the corresponding branch.",
            ),
        ProblemCode.PARSE_BRANCH_UNCLOSED to
            DiagnosticFixture(
                ::rawCase,
                "The branch reaches the end of the episode. Add a matching % END.",
            ),
    )

private fun resolutionCases() =
    mapOf(
        ProblemCode.SEMANTIC_CONTEXT_LEAK to
            DiagnosticFixture(
                ::contextCase,
                "A thread heading inside a branch also affects later lines. Repeat the intended thread heading " +
                    "outside the branch.",
            ),
        ProblemCode.SEMANTIC_THREAD_UNDECLARED to
            DiagnosticFixture(
                ::threadCase,
                "The heading names an undeclared thread. Add a matching thread to the cast.",
            ),
        ProblemCode.SEMANTIC_THREAD_COLLISION to
            DiagnosticFixture(
                ::threadCase,
                "Two headings produce the same thread ID. Rename one heading or use distinct declared IDs.",
            ),
        ProblemCode.SEMANTIC_SPEAKER_UNDECLARED to
            DiagnosticFixture(
                ::speakerCase,
                "The message speaker is absent from the cast. Add the contact or correct the name or alias.",
            ),
        ProblemCode.SEMANTIC_SPEAKER_NOT_IN_THREAD to
            DiagnosticFixture(
                ::speakerCase,
                "The speaker is outside this one-to-one chat. Check the preceding thread heading.",
            ),
    )

private fun mediaCases() =
    mapOf(
        ProblemCode.SEMANTIC_MEDIA_TAG_UNKNOWN to
            DiagnosticFixture(
                ::mediaCase,
                "The bracketed media tag has no supported form. Use photo, screenshot, scan, video loop, location " +
                    "pin, voice note or forwarded.",
            ),
        ProblemCode.SEMANTIC_ART_UNBOUND to
            DiagnosticFixture(
                ::artCase,
                "The art note has no nearby target. Put it within three items after a media message or pin in the " +
                    "same context.",
            ),
        ProblemCode.SEMANTIC_VOICE_NO_TRANSCRIPT to
            DiagnosticFixture(
                ::voiceCase,
                "The voice note is missing an accessible transcript. Add a fully quoted message from the same " +
                    "speaker at the same time.",
            ),
    )

private fun registryCases() =
    mapOf(
        ProblemCode.SEMANTIC_PIN_DUPLICATE to
            DiagnosticFixture(
                ::pinCase,
                "The season defines this pin ID twice. Give each pin a distinct ID.",
            ),
        ProblemCode.SEMANTIC_PIN_UNDEFINED to
            DiagnosticFixture(
                ::pinCase,
                "The choice refers to a pin the player has not seen. Define the pin earlier or correct its ID.",
            ),
        ProblemCode.SEMANTIC_FLAG_NEVER_SET to
            DiagnosticFixture(
                ::flagRegistryCase,
                "No option sets this flag by the current episode. Set it in an earlier choice or correct its " +
                    "spelling.",
            ),
        ProblemCode.SEMANTIC_BRANCH_FUTURE_FLAG to
            DiagnosticFixture(
                ::branchCase,
                "The condition depends on a flag set later. Move the choice that sets it ahead of this branch.",
            ),
        ProblemCode.SEMANTIC_BRANCH_SPLIT_CHOICE to
            DiagnosticFixture(
                ::splitChoiceCase,
                "A choice spans a branch boundary. Keep the prompt and every option in the same branch or move " +
                    "them all outside it.",
            ),
    )

private fun rawCase(file: Path) =
    EpisodeParser
        .parse(
            Lexer.lines(diagnosticSource(file)),
            file.fileName.toString(),
            miniSource.manifest.vocab,
        ).problemsOrEmpty()

private fun astCase(file: Path) =
    AstFixture.parse(diagnosticSource(file), file.fileName.toString(), miniSource.manifest.vocab).problemsOrEmpty()

private fun episode(file: Path): EpisodeAst =
    assertNotNull(
        AstFixture.parse(diagnosticSource(file), file.fileName.toString(), miniSource.manifest.vocab).getOrNull(),
    )

private fun context(episode: EpisodeAst) = ContextResolver.resolve(episode, miniSource.manifest, miniSource.cast)

private fun contextCase(file: Path) = context(episode(file)).warnings

private fun threadCase(file: Path) =
    ThreadResolver.resolve(listOf(episode(file)), miniSource.manifest, miniSource.cast).problems

private fun speakerCase(file: Path) =
    episode(file).let { ast ->
        val threads = ThreadResolver.resolve(listOf(ast), miniSource.manifest, miniSource.cast)
        SpeakerResolver.resolve(listOf(ast), miniSource.manifest, miniSource.cast, context(ast).value, threads).problems
    }

private fun mediaCase(file: Path) = MediaTags.extract(episode(file)).warnings

private fun artCase(file: Path) =
    episode(file).let { ast ->
        NoteBinder.bind(ast, context(ast).value, MediaTags.extract(ast).value).warnings
    }

private fun voiceCase(file: Path) =
    episode(file).let { ast ->
        VoicePairing.pair(ast, MediaTags.extract(ast).value).warnings
    }

private fun pinCase(file: Path) =
    episode(file).let { ast -> PinRegistry.build(listOf(ast), context(ast).value).problems }

private fun flagRegistryCase(file: Path) = flags(episode(file)).problems

private fun flags(episode: EpisodeAst) = FlagRegistry.build(listOf(episode), miniSource.manifest.meters)

private fun branchCase(file: Path) = episode(file).let { BranchBlocks.build(it, flags(it)).problems }

private fun splitChoiceCase(file: Path) =
    episode(file).let { original ->
        val outside =
            original.items
                .filterIsInstance<Item.Event>()
                .single()
                .ref
        val choices = original.items.filterIsInstance<Item.Choice>()
        val insideChoice = choices.last()
        // The parser prevents detached options. Exercise the assembler's check on an invalid AST.
        val relocated = insideChoice.copy(options = insideChoice.options.map { it.copy(ref = outside) })
        val episode = original.copy(items = original.items.map { if (it == insideChoice) relocated else it })
        BranchBlocks.build(episode, flags(episode)).problems
    }
