package studio.script.model

import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals

class PackSerialTest {
    @Test
    @Suppress("MagicNumber", "LongMethod")
    fun roundTripsEveryTargetAndRejectsUnknownPresentation() {
        val target = ThreadId("contact")
        val asset = AssetId("receipt")
        val targets =
            listOf(
                Target.Pick(0),
                Target.Message(target, "hello"),
                Target.Pin(PinId("P01")),
                Target.Hotspot(asset, "edge"),
                Target.Time(StoryClock(9), StoryClock(10)),
                Target.File(asset),
                Target.Thread(target),
                Target.App(AppId("chat")),
                Target.Text("yes"),
                Target.Sequence(listOf(Target.Pick(0))),
            )
        val first =
            InteractionDef(
                Presentation.CARD,
                null,
                Resolution.COMMIT,
                "Choose",
                null,
                listOf(OptionDef("This", targets = targets)),
            )
        val pack =
            EpisodePack(
                PackHeader(TitleId("sample"), SeasonId("s1"), 1, "Opening", StoryDate(2028, 1, 1), "A header"),
                listOf(Op.Ask(0), Op.Ask(1), Op.Page(0)),
                listOf(
                    first,
                    InteractionDef(
                        first.present,
                        first.tool,
                        first.resolve,
                        "Choose again",
                        first.anchor,
                        first.options,
                    ),
                ),
                listOf(PageDef(listOf(listOf(PagePart.Text("It was "), PagePart.Blank("early"))), listOf("early"))),
            )
        val encoded = pack.encode()
        assertEquals(pack, EpisodePack.decode(encoded).getOrNull())
        val unknown = encoded.decodeToString().replace("\"present\":\"CARD\"", "\"present\":\"UNKNOWN\"")
        assertEquals(
            ProblemCode.PACK_UNKNOWN_ENUM,
            EpisodePack
                .decode(unknown.encodeToByteArray())
                .problemsOrEmpty()
                .single()
                .code,
        )
    }
}
