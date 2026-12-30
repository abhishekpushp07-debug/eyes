package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lower.IrVerifier
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PageDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Two lines of title one stand after a branch without a minute of their own (decision 86). Its writer knows them; the rest is told. */
internal fun afterKnownClocks(problems: List<Problem>): List<Problem> {
    val (clocks, rest) = problems.partition { it.code == ProblemCode.STORY_ROAD_CLOCK }
    assertEquals(
        listOf("e5.txt:199", "e6.txt:171"),
        clocks.map {
            "${it.ref?.file?.substringAfterLast('/')}:${it.ref?.line}"
        },
    )
    return rest
}

internal fun storySource(name: String = "tareekh"): TitleSource =
    assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/$name")).getOrNull())

internal fun storyTree(source: TitleSource): SeasonTree =
    SeasonAssembler.assemble(source, source.manifest.seasons.single())

internal fun storyPacks(
    source: TitleSource,
    season: SeasonTree,
): List<EpisodePack> =
    season.episodes.map { episode ->
        val lowered = Lowering.lower(source, season, episode)
        assertTrue(lowered.problemsOrEmpty().isEmpty(), lowered.problemsOrEmpty().map { it.code }.toString())
        assertNotNull(lowered.getOrNull()).pack
    }

internal class IrVerifierTest {
    private val enter = Op.Enter(OpContext.InScene)
    private val end = Op.Lock("End", true)
    private val source by lazy { storySource() }
    private val example by lazy { storyPacks(source, storyTree(source)).first() }

    @Test
    fun onlyRetryRequiresACorrectAnswer() {
        val miss = OptionDef("Earlier", result = ChoiceResult.WRONG)
        val right = OptionDef("Later")
        val ref = SourceRef("question.story", QUESTION_LINE)

        fun issue(
            mode: Resolution,
            options: List<OptionDef>,
        ) = IrVerifier.retryProblem(InteractionDef(Presentation.TOOL, "clock", mode, "Choose", null, options), ref)

        assertEquals(ProblemCode.SEMANTIC_CHOICE_NO_RIGHT, issue(Resolution.RETRY, listOf(miss))?.code)
        assertNull(issue(Resolution.RETRY, listOf(miss, right)))
        assertNull(issue(Resolution.COMMIT, listOf(miss)))
        assertNull(issue(Resolution.OPTIONAL, listOf(miss)))
    }

    @Test
    fun compilerAndLoaderAcceptEveryShippedEpisode() {
        for (title in listOf(source, storySource("_fixtures/mini"))) {
            val packs = storyPacks(title, storyTree(title))
            assertEquals(title.scripts.size, packs.size)
            for (pack in packs) {
                val failures = IrVerifier.verify(pack, title.cast)
                assertEquals(emptyList(), failures, "Episode ${pack.header.episode}")
                assertEquals(
                    failures,
                    studio.script.model.ir.IrVerifier
                        .verify(pack, title.cast),
                )
            }
        }
    }

    @Test
    fun rejectsBrokenReferencesAndControlFlow() {
        broken("jump-target", Op.Jump(BAD_INDEX))
        broken("interaction-reference", Op.Ask(FIRST))
        broken("page-reference", Op.Page(FIRST))
        broken("grant", Op.Grant(PinId("P40")))
        broken("say-sender", Op.Say(ContactId("absent"), Body.Text("Hello")))
        assertInvariant("ending-lock", EpisodePack(example.header, listOf(enter)))
        assertInvariant("enter-first", EpisodePack(example.header, listOf(end)))
        assertInvariant("option-pin", withOption(OptionDef("Missing", pins = listOf(PinId("P40")))))
        assertInvariant("outcome-op", withOption(OptionDef("Invalid", outcome = listOf(Op.Jump(FIRST)))))
    }

    @Test
    fun rejectsBackwardJumpsNestedBranchesAndPrematureEndings() {
        broken("jump-target", Op.Jump(FIRST))
        val flag = assertNotNull(FlagExpr.parse("A").getOrNull())
        val nested = listOf(enter, Op.JumpUnless(flag, AFTER_BODY), Op.JumpUnless(flag, AFTER_BODY), enter, end)
        assertInvariant("jump-target", EpisodePack(example.header, nested))
        broken("ending-lock", end)
    }

    @Test
    fun everyInteractionAndPageMustBeUsedExactlyOnce() {
        val ask = Op.Ask(FIRST)
        val questions = withOption(OptionDef("Choose")).interactions
        val twice = EpisodePack(example.header, listOf(enter, ask, ask, end), questions)
        assertInvariant("interaction-reference", twice)
        val show = Op.Page(FIRST)
        val page = PageDef(emptyList(), emptyList())
        val repeated = EpisodePack(example.header, listOf(enter, show, show, end), pages = listOf(page))
        assertInvariant("page-reference", repeated)
    }

    @Test
    fun checksSpeakersInsideOutcomes() {
        val unknown = Op.Say(ContactId("absent"), Body.Text("Hello"))
        assertInvariant("say-sender", withOption(OptionDef("Choose", outcome = listOf(unknown))))
    }

    @Test
    fun aSecondGrantRequiresMutuallyExclusivePaths() {
        val pin = example.pins.first()
        val grant = Op.Grant(pin.id)
        val repeated = EpisodePack(example.header, listOf(enter, grant, grant, end), pins = listOf(pin))
        assertInvariant("grant", repeated)
        val yes = Op.JumpUnless(assertNotNull(FlagExpr.parse("A").getOrNull()), SECOND_BRANCH)
        val no = Op.JumpUnless(assertNotNull(FlagExpr.parse("-A").getOrNull()), END_INDEX)
        val ops = listOf(enter, yes, grant, no, grant, end)
        val exclusive = EpisodePack(example.header, ops, pins = listOf(pin))
        assertEquals(emptyList(), IrVerifier.verify(exclusive, source.cast))
    }

    @Test
    fun rejectsJumpIntoLaterBlock() {
        val flag = assertNotNull(FlagExpr.parse("A").getOrNull())
        val ops = listOf(enter, Op.Jump(SECOND_BRANCH), Op.JumpUnless(flag, AFTER_BODY), enter, end)
        assertInvariant("jump-target", EpisodePack(example.header, ops))
    }

    @Test
    fun aJumpInsideTheBlockOnlySkipsTheTruePath() {
        val flag = assertNotNull(FlagExpr.parse("A").getOrNull())
        val pin = example.pins.first()
        val grant = Op.Grant(pin.id)
        val guard = Op.JumpUnless(flag, AFTER_BODY)
        val repeated = listOf(enter, grant, guard, Op.Jump(END_INDEX), grant, end)
        assertInvariant("grant", EpisodePack(example.header, repeated, pins = listOf(pin)))
        val separate = listOf(enter, guard, grant, Op.Jump(END_INDEX), grant, end)
        val valid = EpisodePack(example.header, separate, pins = listOf(pin))
        assertEquals(emptyList(), IrVerifier.verify(valid, source.cast))
    }

    @Test
    fun validatesPinsInNestedTargets() {
        val target = Target.Sequence(listOf(Target.Sequence(listOf(Target.Pin(PinId("P40"))))))
        assertInvariant("option-pin", withOption(OptionDef("Missing", targets = listOf(target))))
    }

    @Test
    fun aChoiceCanMakeBothGrantConditionsTrueInSequence() {
        val pin = example.pins.first()
        val grant = Op.Grant(pin.id)
        val absent = Op.JumpUnless(assertNotNull(FlagExpr.parse("-A").getOrNull()), SECOND_BRANCH)
        val present = Op.JumpUnless(assertNotNull(FlagExpr.parse("A").getOrNull()), AFTER_CHOICE)
        val ops = listOf(enter, absent, grant, Op.Ask(FIRST), present, grant, end)

        fun choosing(flag: String): EpisodePack {
            val choice = withOption(OptionDef("Set flag", flags = listOf(FlagId(flag))))
            return EpisodePack(example.header, ops, choice.interactions, pins = listOf(pin))
        }
        assertInvariant("grant", choosing("A"))
        assertEquals(emptyList(), IrVerifier.verify(choosing("B"), source.cast))
    }

    private fun broken(
        name: String,
        op: Op,
    ) {
        assertInvariant(name, EpisodePack(example.header, listOf(enter, op, end)))
    }

    private fun withOption(option: OptionDef): EpisodePack {
        val interaction = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Choose", null, listOf(option))
        return EpisodePack(example.header, listOf(enter, Op.Ask(FIRST), end), interactions = listOf(interaction))
    }

    private fun assertInvariant(
        name: String,
        pack: EpisodePack,
    ) {
        val failure = IrVerifier.verify(pack, source.cast).single()
        assertEquals(ProblemCode.PACK_INVARIANT, failure.code)
        assertEquals(name, failure.message)
    }

    private companion object {
        const val QUESTION_LINE = 2
        const val FIRST = 0
        const val BAD_INDEX = 19
        const val SECOND_BRANCH = 3
        const val AFTER_BODY = 4
        const val END_INDEX = 5
        const val AFTER_CHOICE = 6
    }
}
