package studio.engine.vm

import studio.engine.save.CurrentEpisode
import studio.engine.session.ReplayCodes
import studio.engine.world.EpisodeResult
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Control
import studio.script.model.ir.ControlTarget
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Moment
import studio.script.model.ir.Nothing
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Phrase
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Presentation
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class TargetFormsTest {
    private val clip = AssetId("clip")
    private val line = Target.Message(ThreadId("room"), "the lamp was off")
    private val whole = Target.Message(ThreadId("room"), "At nine the lamp was off already")
    private val noon = StoryInstant(StoryDate(YEAR, MONTH, DAY), StoryClock(NOON))

    @Test
    fun everyDeclarationAcceptsItselfBecauseTheRobotSubmitsIt() {
        val all =
            listOf(
                Phrase(line, "lamp was"),
                SetOf(setOf(line, Target.File(clip))),
                Nothing,
                Details(line),
                ControlTarget(Control.RecorderStop),
                ControlTarget(Control.RecorderStop, line),
                Moment(clip, FRAME, SLACK),
                Stretch(clip, FRAME, LATER, SLACK),
                RegionAt(clip, FRAME, "hand", LATER),
                ContactTarget(ContactId("ash")),
                SpanTarget(noon, noon + SLACK.toLong(), "ash"),
                DetailTarget(clip, "device"),
                ClauseTarget(listOf("late", "~early"), ClauseTerms(listOf(listOf("late")), listOf("none"), most = B)),
                PostTarget("post-1"),
                CommentTarget("c-1"),
            )
        for (target in all) assertTrue(target.matches(target), "$target")
        for (target in all) assertEquals(listOf(target), all.filter { it.matches(target) })
    }

    @Test
    fun aPhraseIsExactlyItsWords() {
        val declared = Phrase(line, "Lamp  WAS")
        assertTrue(declared.matches(Phrase(whole, "lamp was")))
        assertFalse(declared.matches(Phrase(whole, "the lamp was")))
        assertFalse(declared.matches(Phrase(whole, "lamp")))
        assertFalse(declared.matches(Phrase(Target.Message(ThreadId("hall"), whole.fragment), "lamp was")))
        assertFalse(Details(line).matches(line))
        assertTrue(Details(line).matches(Details(whole)))
    }

    @Test
    fun aSetHasNoOrderAndEachThingNeedsItsOwnPartner() {
        val loose = Target.Message(ThreadId("room"), "lamp")
        val other = Target.Message(ThreadId("room"), "a second lamp")
        val declared = SetOf(linkedSetOf(loose, line))
        assertTrue(declared.matches(SetOf(linkedSetOf(whole, other))))
        assertTrue(declared.matches(SetOf(linkedSetOf(other, whole))))
        assertFalse(declared.matches(SetOf(setOf(whole))))
        assertFalse(declared.matches(SetOf(setOf(whole, Target.File(clip)))))
        assertEquals(SetOf(linkedSetOf(whole, other)), SetOf(linkedSetOf(other, whole)))
    }

    @Test
    fun aMomentAndAStretchEndExactlyAtTheirSlack() {
        val moment = Moment(clip, FRAME, SLACK)
        assertTrue(moment.matches(Moment(clip, FRAME - SLACK)))
        assertTrue(moment.matches(Moment(clip, FRAME + SLACK)))
        assertFalse(moment.matches(Moment(clip, FRAME - SLACK - B)))
        assertFalse(moment.matches(Moment(clip, FRAME + SLACK + B, within = LATER)))
        assertFalse(moment.matches(Moment(AssetId("other"), FRAME)))
        assertFalse(moment.matches(Stretch(clip, FRAME, FRAME)))
        val stretch = Stretch(clip, FRAME, LATER, SLACK)
        assertTrue(stretch.matches(Stretch(clip, FRAME - SLACK, LATER + SLACK)))
        assertFalse(stretch.matches(Stretch(clip, FRAME - SLACK - B, LATER)))
        assertFalse(stretch.matches(Stretch(clip, FRAME, LATER + SLACK + B)))
        assertFalse(stretch.matches(Stretch(clip, FRAME - TWO_SECONDS, LATER + TWO_SECONDS)))
        val region = RegionAt(clip, FRAME, "hand", LATER)
        assertTrue(region.matches(RegionAt(clip, FRAME, "hand")))
        assertTrue(region.matches(RegionAt(clip, LATER, "hand")))
        assertFalse(region.matches(RegionAt(clip, FRAME - B, "hand")))
        assertFalse(region.matches(RegionAt(clip, LATER + B, "hand")))
        assertFalse(region.matches(RegionAt(clip, FRAME, "face")))
    }

    @Test
    fun aSetMayAskForFewerThanItNamesButNothingForeign() {
        val letters = List(FIVE) { Target.File(AssetId("letter-$it")) }
        val declared = SetOf(letters.toSet(), enough = D)
        assertTrue(declared.matches(declared))
        assertTrue(declared.matches(SetOf(letters.drop(C).toSet())))
        assertFalse(declared.matches(SetOf(letters.take(C).toSet())))
        assertFalse(declared.matches(SetOf(letters.take(D).toSet() + Target.File(clip))))
    }

    @Test
    fun aSpanCrossesMidnightAndHalfOfWhatWasMarkedLiesInside() {
        val span = SpanTarget(noon, noon + HALF_DAY, "ash")
        assertTrue(span.matches(SpanTarget(noon - SLACK, noon + SLACK.toLong(), "ash")))
        assertFalse(span.matches(SpanTarget(noon - SLACK - B, noon + SLACK.toLong(), "ash")))
        assertTrue(span.matches(SpanTarget(noon + HALF_DAY, noon + HALF_DAY, "ash")))
        assertFalse(span.matches(SpanTarget(noon - B, noon - B, "ash")))
        assertFalse(span.matches(SpanTarget(noon, noon + HALF_DAY)))
        assertFalse(span.matches(SpanTarget(noon, noon + HALF_DAY, "kit")))
    }

    @Test
    fun termsTakeEveryPaperThatMeetsThemAndAnExactPaperOnlyItself() {
        val terms = ClauseTerms(listOf(listOf("saw", "heard"), listOf("nine")), listOf("sure"), least = C, most = D)
        val declared = ClauseTarget(listOf("saw", "nine"), terms)
        assertTrue(declared.matches(ClauseTarget(listOf("nine", "heard", "rain"))))
        assertFalse(declared.matches(ClauseTarget(listOf("saw", "rain"))))
        assertFalse(declared.matches(ClauseTarget(listOf("saw", "nine", "sure"))))
        assertFalse(declared.matches(ClauseTarget(listOf("saw", "nine", "rain", "wind"))))
        assertTrue(declared.matches(ClauseTarget(listOf("saw", "nine", "rain", "~wind"))))
        assertFalse(declared.matches(ClauseTarget(listOf("~saw", "nine", "rain"))))
        assertFalse(ClauseTarget(listOf("saw", "nine")).matches(ClauseTarget(listOf("nine", "saw"))))
        assertFailsWith<IllegalArgumentException> { ClauseTarget(listOf("saw"), terms) }
    }

    /** The words of a paper that the player made are quoted later, so a finished episode must still know its clauses. */
    @Test
    fun aFinishedEpisodeKeepsTheClausesThatWerePicked() {
        val question =
            InteractionDef(
                Presentation.TOOL,
                "paper",
                Resolution.COMMIT,
                "Write it",
                null,
                listOf(
                    OptionDef(
                        "Anything true",
                        targets = listOf(ClauseTarget(listOf("saw"), ClauseTerms(listOf(listOf("saw"))))),
                    ),
                ),
            )
        val pack =
            EpisodePack(
                PackHeader(TitleId("sample"), SeasonId("s1"), B, "", StoryDate(YEAR, MONTH, DAY), ""),
                listOf(Op.Ask(A), Op.Lock("", true)),
                listOf(question),
            ).withHashes()
        val seasons = listOf(SeasonDef(SeasonId("s1"), "", emptyList()))
        val manifest = TitleManifest(TitleId("sample"), "Sample", B, B, seasons = seasons)
        val cast = Cast(listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME)))
        val title = TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
        val wrong = Input.Submit(A, ClauseTarget(listOf("heard")))
        val right = Input.Submit(A, ClauseTarget(listOf("~nine", "saw", "rain")))
        val start = Vm.run(pack, World.start(title, pack)).world
        var world = start
        var journal = Journal()
        for (input in listOf(wrong, right)) {
            val step = assertNotNull(Vm.apply(pack, world, input).getOrNull())
            journal = journal.append(input, world, step)
            world = step.world
        }
        assertEquals(listOf<Input>(wrong, right), journal.inputs)
        val result = assertNotNull(world.result)
        assertReadBack(title, pack, result, CurrentEpisode(world.episode, "", "", journal = journal))
    }

    private fun assertReadBack(
        title: TitlePack,
        pack: EpisodePack,
        result: EpisodeResult,
        finished: CurrentEpisode,
    ) {
        val codes = ReplayCodes(title, pack, result).record(finished)
        assertEquals(finished.journal, ReplayCodes(title, pack, result.copy(replay = codes)).journal())
    }

    private operator fun StoryInstant.minus(minutes: Int): StoryInstant = this + -minutes.toLong()

    private companion object {
        const val YEAR = 2028
        const val MONTH = 2
        const val DAY = 28
        const val NOON = 720
        const val HALF_DAY = 800L
        const val FRAME = 100
        const val LATER = 160
        const val SLACK = 5
        const val FIVE = 5
        const val TWO_SECONDS = 60

        const val A = 0
        const val B = 1
        const val C = 2
        const val D = 3
    }
}
