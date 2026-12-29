package studio.engine.vm

import studio.engine.query.visibleFragment
import studio.engine.save.CurrentEpisode
import studio.engine.session.ReplayCodes
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.ClaimId
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Phrase
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
internal class TargetWorldTest {
    private val room = ThreadId("room")
    private val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val ash = Contact(ContactId("ash"), "Ash")
    private val chat = ThreadDef(room, "Room", ThreadKind.CHAT, "Ash", AppId("messages"), listOf(me.id, ash.id))
    private val seasons = listOf(SeasonDef(SeasonId("s1"), "", emptyList()))
    private val manifest = TitleManifest(TitleId("sample"), "Sample", 1, 1, seasons = seasons)
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(me, ash), listOf(chat)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        )

    private fun said(words: String) = Target.Message(room, words)

    private fun pack(
        target: Target,
        vararg lines: String,
    ): EpisodePack = pack(target, lines.map { Body.Text(it) })

    private fun pack(
        target: Target,
        lines: List<Body>,
    ): EpisodePack {
        val question =
            InteractionDef(
                Presentation.TOOL,
                "cross",
                Resolution.COMMIT,
                "Show",
                null,
                listOf(OptionDef("It", targets = listOf(target))),
            )
        val ops =
            listOf(Op.Enter(OpContext.InThread(room))) + lines.map { Op.Say(ash.id, it) } +
                listOf(Op.Ask(0), Op.Lock("", true))
        val header = PackHeader(manifest.id, SeasonId("s1"), 1, "", StoryDate(2028, 2, 28), "")
        return EpisodePack(header, ops, listOf(question)).withHashes()
    }

    private fun accepts(
        pack: EpisodePack,
        input: Input,
    ): Boolean {
        val waiting = Vm.run(pack, World.start(title, pack)).world
        return assertNotNull(Vm.apply(pack, waiting, input).getOrNull()).world.result != null
    }

    /** "lamp" is found first in the line that the second part names. The set then holds one thing, not two. */
    @Test
    fun aDeclaredSetWithALoosePartAcceptsItselfInAPlayedWorld() {
        val declared = SetOf(linkedSetOf(said("lamp"), said("the lamp was off")))
        assertTrue(declared.matches(declared))
        assertTrue(accepts(pack(declared, "the lamp was off", "a second lamp"), Input.Submit(0, declared)))
    }

    @Test
    fun aSetWhoseLoosePartComesLastAcceptsItself() {
        val declared = SetOf(linkedSetOf(said("the lamp was off"), said("lamp")))
        assertTrue(accepts(pack(declared, "a second lamp", "the lamp was off"), Input.Submit(0, declared)))
    }

    /** The bubble that was marked is seq 2. Its words also stand in seq 1, which is the right one. */
    @Test
    fun aPhraseInOneBubbleIsNotTakenFromAnother() {
        val declared = Phrase(said("was off"), "lamp")
        val pack = pack(declared, "the lamp was off", "the lamp")
        assertTrue(accepts(pack, Input.Submit(0, Phrase(said("the lamp was off"), "lamp"), seq = 1)))
        assertFalse(accepts(pack, Input.Submit(0, Phrase(said("the lamp"), "lamp"), seq = 2)))
    }

    @Test
    fun theDetailsOfOneBubbleAreNotTakenFromAnother() {
        val pack = pack(Details(said("was off")), "the lamp was off", "the lamp")
        assertFalse(accepts(pack, Input.Submit(0, Details(said("the lamp")), seq = 2)))
    }

    /** The boards send no row number. He marked the second bubble whole, so the first one around the same words is not meant. */
    @Test
    fun aWholeBubbleIsNeverTakenForALongerOne() {
        val first = "nine was fine at the platform"
        val second = said("fine at the platform")
        val claim = ClaimId("then")
        val right = said("nine was fine")
        for ((declared, handed) in listOf(
            right to second,
            Target.Against(claim, right) to Target.Against(claim, second),
            Phrase(right, "platform") to Phrase(second, "platform"),
            Target.Against(claim, Phrase(right, "platform")) to Target.Against(claim, Phrase(second, "platform")),
            Details(right) to Details(second),
            Target.Against(claim, Details(right)) to Target.Against(claim, Details(second)),
            Target.Sequence(listOf(right, said("wall"))) to Target.Sequence(listOf(second, said("the wall"))),
        )) {
            val pack = pack(declared, first, second.fragment, "the wall")
            assertFalse(accepts(pack, Input.Submit(0, handed)), "$declared took $handed")
            assertTrue(accepts(pack, Input.Submit(0, declared)), "$declared")
        }
    }

    /** Two loose parts need a bubble each, and a phrase in a set comes out of the bubble that he marked. */
    @Test
    fun aSetIsNoLooserThanItsParts() {
        val loose = SetOf(linkedSetOf(said("lamp"), said("off")))
        assertFalse(accepts(pack(loose, "the lamp was off"), Input.Submit(0, loose)))
        assertTrue(accepts(pack(loose, "the lamp was off", "a lamp"), Input.Submit(0, loose)))
        val marked = SetOf(linkedSetOf(Phrase(said("fine at"), "platform"), said("wall")))
        val declared = SetOf(linkedSetOf(Phrase(said("nine was"), "platform"), said("wall")))
        val lines = arrayOf("nine was fine at the platform", "fine at the platform", "the wall")
        val handed = SetOf(linkedSetOf(Phrase(said("fine at the platform"), "platform"), said("the wall")))
        assertTrue(accepts(pack(marked, *lines), Input.Submit(0, handed)))
        assertFalse(accepts(pack(declared, *lines), Input.Submit(0, handed)))
    }

    /** The board shows how long a voice note is and never what is said in it. He still hands in the one that he took. */
    @Test
    fun aVoiceNoteIsNeverTakenForAnother() {
        val notes = listOf("he left at nine", "nobody left", "he came back").map { voice(it) }
        val lines = listOf(Body.Text("Listen to the voice note 0:10 again")) + notes
        for ((right, words) in listOf("listen to", "left at nine", "nobody", "came back").withIndex()) {
            for (wrap in listOf<(Target) -> Target>({ it }, { Details(it) }, { SetOf(setOf(it)) })) {
                val pack = pack(wrap(said(words)), lines)
                val rows =
                    Vm
                        .run(pack, World.start(title, pack))
                        .world.threads
                        .getValue(room)
                        .items
                val pieces = rows.map { Target.Message(room, (it as Item.Bubble).visibleFragment(), it.seq) }
                assertTrue(pieces.none { "nobody" in it.fragment }, "$pieces")
                val taken = pieces.map { accepts(pack, Input.Submit(0, wrap(it))) }
                assertEquals(lines.indices.map { it == right }, taken, "$words in ${wrap(said(words))}")
            }
        }
    }

    private fun voice(words: String) = Body.Media("voice", seconds = 10, transcript = words)

    /** The player marks what he sees. A vowel sign or a currency sign makes another word of it. */
    @Test
    fun aMarkedWordIsComparedWithItsSigns() {
        val line = said("line")

        fun same(
            declared: String,
            marked: String,
        ) = Phrase(line, declared).matches(Phrase(line, marked))
        for ((one, other) in listOf(
            "पिता" to "पति",
            "मेरा" to "मेरी",
            "₹500" to "$500",
            "50%" to "50",
            "..." to "?!",
        )) {
            assertFalse(same(one, other), "$one is not $other")
            assertFalse(same(other, one), "$other is not $one")
            assertTrue(same(one, one), one)
            val whole = said("$one, he says")
            assertFalse(whole.matches(said("$other, he says")), "the whole message")
            assertFalse(accepts(pack(whole, "$other, he says"), Input.Submit(0, whole)), "found in the chat")
            assertTrue(accepts(pack(whole, "$one,  He says"), Input.Submit(0, whole)))
        }
        assertTrue(same("Near  the Gate", "near the gate"))
        assertTrue(same("caf\u00e9", "cafe\u0301"))
    }

    /** Twenty loose parts fit each other in more ways than could be tried one by one. */
    @Test
    fun aLooseSetIsDecidedWithoutTryingEveryOrder() {
        val words = "abcdefghijklmnopqrst"
        val declared = SetOf(words.indices.mapTo(linkedSetOf()) { said(words.take(it.inc())) })
        val held = words.indices.mapTo(linkedSetOf<Target>()) { said("$words $it") }
        assertTrue(declared.matches(SetOf(held)))
        assertFalse(declared.matches(SetOf(held.drop(1).toSet() + Target.File(AssetId("clip")))))
        assertFalse(declared.matches(SetOf(held + said("$words more"))))
    }

    /** The first row may have to give up what it took, or the last one finds nothing. */
    @Test
    fun aRowMovesOnWhenAnotherNeedsItsChoice() {
        assertEquals(mapOf(0 to 2, 1 to 1, 2 to 0), pairUp(listOf(listOf(0, 1, 2), listOf(0, 1), listOf(0))))
        assertEquals(2, pairUp(listOf(listOf(0, 1), listOf(0), listOf(1))).size)
        assertEquals(emptyMap(), pairUp(emptyList()))
    }

    @Test
    fun twoLooseMembersInAnyOrder() {
        val declared = SetOf(linkedSetOf(said("lamp"), said("a")))
        val one = said("a lamp")
        val two = said("a door")
        assertTrue(declared.matches(SetOf(linkedSetOf(one, two))))
        assertTrue(declared.matches(SetOf(linkedSetOf(two, one))))
        assertFalse(declared.matches(SetOf(linkedSetOf(two, said("a wall")))))
        assertFalse(declared.matches(SetOf(setOf(one))))
        val few = SetOf(linkedSetOf(said("lamp"), said("a")), enough = 1)
        assertTrue(few.matches(few))
        assertTrue(few.matches(SetOf(setOf(two))))
    }

    /** A clock that runs seven minutes fast makes twelve minutes of silence into nineteen. They are not the same silence. */
    @Test
    fun aSilenceIsNamedByBothItsEnds() {
        val at = StoryInstant(10_000)
        val span = SpanTarget(at, at + 12)
        assertTrue(span.matches(span))
        assertTrue(span.matches(SpanTarget(at, at + 12, "ash")), "in whose lane is not asked")
        val near = listOf(at to at + 19, at + 1 to at + 12, at to at, at + -7 to at + 12)
        for ((from, to) in near) assertFalse(span.matches(SpanTarget(from, to)), "$from to $to")
        val point = SpanTarget(at, at)
        assertTrue(point.matches(point))
        assertFalse(point.matches(SpanTarget(at, at + 1)))
    }

    @Test
    fun allOfTimeIsNotInsideAnHour() {
        assertFailsWith<IllegalArgumentException> {
            SpanTarget(
                StoryInstant(Long.MIN_VALUE),
                StoryInstant(Long.MAX_VALUE),
            )
        }
    }

    @Test
    fun aPhraseWithoutAnyWordIsNotAnyOtherPhrase() {
        val declared = Phrase(said("lamp"), "…")
        assertFalse(declared.matches(Phrase(said("lamp"), "?!")))
    }

    /** A clause id is whatever the writer types, and a finished episode gives it back letter by letter. */
    @Test
    fun oddClauseIdsAreReadBack() {
        val odd = listOf("~~x", "a\nb", "\u0000", "नमस्ते", "😀", "x".repeat(300), "-12", " a ", "~ a", "saw")
        val declared = ClauseTarget(listOf("saw"), ClauseTerms(listOf(listOf("saw"))))
        val pack = pack(declared, "write")
        val start = Vm.run(pack, World.start(title, pack)).world
        val input = Input.Submit(0, ClauseTarget(odd))
        val step = assertNotNull(Vm.apply(pack, start, input).getOrNull())
        val journal = Journal().append(input, start, step)
        val result = assertNotNull(step.world.result)
        val codes = ReplayCodes(title, pack, result).record(CurrentEpisode(start.episode, "", "", journal = journal))
        assertEquals(journal, ReplayCodes(title, pack, result.copy(replay = codes)).journal())
    }
}
