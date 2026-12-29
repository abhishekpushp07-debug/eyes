package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.ContactId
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
                Proposal(3, 1, WhyBetter.TYPED_LOG, listOf(2)),
                Proposal(3, 3, WhyBetter.TOUCHED_STILL, listOf(0)),
                Proposal(3, 5, WhyBetter.HOW_FAR, listOf(1)),
                Proposal(3, 6, WhyBetter.TOLD_FILM, emptyList()),
                Proposal(3, 7, WhyBetter.ONE_ROOM, emptyList()),
            ),
            pack(ops, questions, rooms).secondLook(),
        )
        assertEquals(
            listOf("e3.q3", "e3.q1", "e3.q2", "e3.b7", "e3.b8"),
            pack(ops, questions, rooms).secondLook().map {
                it.item
            },
        )
    }

    @Test
    fun aLogSentLineByLineIsOneBeat() {
        val lines = listOf("21.04 a cart", "21.19 nobody", "21.32 the cart again").map(::say)
        assertEquals(listOf("e3.b2"), pack(lines, emptyList(), emptyList()).secondLook().map { it.item })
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
