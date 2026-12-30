package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.ThreadId
import studio.script.compiler.report.Proposal
import studio.script.compiler.report.WhyBetter
import studio.script.compiler.report.secondLook
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Places in the made-up episode.
internal class SecondLookTest {
    private val desk = ContactId("desk")
    private val chat = ThreadId("desk")

    private fun say(text: String) = Op.Say(desk, Body.Text(text))

    private fun touch(vararg regions: String) = regions.map { Target.Hotspot(AssetId("yard"), it) }

    private fun question(
        labels: List<String>,
        targets: List<Target>,
    ) = InteractionDef(
        Presentation.TOOL,
        "touch",
        Resolution.RETRY,
        "Which one?",
        null,
        labels.zip(targets) { label, target -> OptionDef(label, targets = listOf(target)) },
    )

    private fun pack(
        ops: List<Op>,
        questions: List<InteractionDef>,
        refs: List<AssetRef>,
    ) = EpisodePack(
        MediaSample.header(refs = refs),
        listOf(Op.Enter(OpContext.InThread(chat))) + ops + Op.Lock("End", true),
        questions,
    )

    private fun picture(
        id: String,
        op: Int,
        placeholder: Boolean = false,
    ) = AssetRef(id, "image", placeholder, op = op)

    @Test
    fun fivePlantedBeatsAreFoundAndTheMostAskedComesFirst() {
        val ops =
            listOf(
                say("Gate, last night.\n21.04 a cart\n21.19 nobody\n21.32 the cart again"),
                say("The yard."),
                Op.Ask(0),
                say("How far?"),
                Op.Ask(1),
                Op.Say(desk, Body.Media("video.loop", caption = "A door swings")),
                say("Three views."),
            )
        val log = Target.Message(chat, "21.19 nobody")
        val questions =
            listOf(
                question(listOf("A", "B", "C"), touch("door", "well", "wall")),
                question(listOf("4 metres", "7.5 metres"), listOf(Target.Pick(0), Target.Pick(1))),
                question(listOf("Then"), listOf(log)),
            )
        val rooms = listOf("office-door", "office-desk", "office-window").map { picture(it, 7) }
        assertEquals(
            listOf(
                Proposal("s1.e3", 1, WhyBetter.TYPED_LOG, listOf(2)),
                Proposal("s1.e3", 3, WhyBetter.TOUCHED_STILL, listOf(0)),
                Proposal("s1.e3", 5, WhyBetter.HOW_FAR, listOf(1)),
                Proposal("s1.e3", 6, WhyBetter.TOLD_FILM, emptyList()),
                Proposal("s1.e3", 7, WhyBetter.ONE_ROOM, emptyList()),
            ),
            pack(ops, questions, rooms).secondLook(),
        )
        assertEquals(
            listOf("s1.e3.q3", "s1.e3.q1", "s1.e3.q2", "s1.e3.b7", "s1.e3.b8"),
            pack(ops, questions, rooms).secondLook().map {
                it.item
            },
        )
    }

    @Test
    fun pricesDaysAndSeriesAreNoFilmAndNoRoomAndACameraInFrontOfTheTimeIsOne() {
        val prices = say("12.50 tea\n14.00 rice\n09.75 milk")
        val days = say("01.02 paid\n01.03 paid\n01.04 not paid")
        val refs = listOf("card-p01", "card-p02", "card-p03", "face-ash", "face-rae", "face-kit").map { picture(it, 1) }
        val bill = say("12.50 tea\n09.20 milk\n14.30 rice\n08.10 salt")
        assertEquals(emptyList(), pack(listOf(prices, days, bill), emptyList(), refs).secondLook())
        val camera = say("CAM2 21:04 door\nCAM2 23:50 door\nCAM2 00:10 nobody")
        val dotted = say("21.00 a cart\n21.05 nobody\n21.10 the cart again")
        for (log in listOf(camera, dotted)) {
            assertEquals(listOf("s1.e3.b2"), pack(listOf(log), emptyList(), emptyList()).secondLook().map { it.item })
        }
    }

    @Test
    fun aQuestionFindsItsLineAsTheCompilerWritesItDown() {
        val lines = listOf("21.04 Cart in. No load.", "21.19 Nobody.", "21.32 Cart out. One crate.").map(::say)
        val bound = Target.Message(chat, Fold.normalize("21.32 Cart out. One crate."))
        val asked = pack(lines, listOf(question(listOf("Then"), listOf(bound))), emptyList())
        assertEquals(listOf("s1.e3.q1"), asked.secondLook().map { it.item })
    }

    @Test
    fun theSameWordsInAnotherChatAreAnotherMessage() {
        val log = say("21.04 a cart\n21.19 nobody\n21.32 the cart again")
        val lines = listOf("21.04 a cart", "21.19 nobody", "21.32 the cart again").map(::say)
        val elsewhere = question(listOf("Then"), listOf(Target.Message(ThreadId("other"), "21.19 nobody")))
        val here = question(listOf("Then"), listOf(Target.Message(chat, "21.19 nobody")))
        assertEquals(listOf("s1.e3.b2"), pack(listOf(log), listOf(elsewhere), emptyList()).secondLook().map { it.item })
        val inTheMiddle = pack(lines, listOf(elsewhere, here), emptyList()).secondLook()
        assertEquals(listOf("s1.e3.q2"), inTheMiddle.map { it.item })
    }

    @Test
    fun aLogSentLineByLineIsOneBeat() {
        val lines = listOf("21.04 a cart", "21.19 nobody", "21.32 the cart again").map(::say)
        assertEquals(listOf("s1.e3.b2"), pack(lines, emptyList(), emptyList()).secondLook().map { it.item })
    }

    @Test
    fun plainBeatsAreLeftAlone() {
        val ops =
            listOf(
                say("Meet me at 21.04.\nBring 2 lamps."),
                say("21.19 then."),
                Op.Say(desk, Body.Media("photo")),
                Op.Ask(0),
                Op.Ask(1),
            )
        val questions =
            listOf(
                question(listOf("A", "B"), touch("door", "well")),
                question(listOf("4 metres away", "Nobody"), listOf(Target.Pick(0), Target.Pick(1))),
            )
        val refs =
            listOf(
                picture("yard", 3),
                picture("office-door", 3),
                picture("office-desk", 3),
                picture("office-lamp", 3, true),
            )
        assertEquals(emptyList(), pack(ops, questions, refs).secondLook())
    }

    @Test
    fun whatIsARoomOrAnObjectAlreadyIsNotProposedAgain() {
        val room = MediaSample.pack()
        val third =
            question(listOf("A", "B", "C"), listOf("lamp", "crate", "sill").map { Target.Hotspot(AssetId("room"), it) })
        val asked = with(room) { EpisodePack(header, ops + Op.Ask(3), interactions + third, direction = direction) }
        assertTrue(asked.secondLook().isEmpty())
    }
}
