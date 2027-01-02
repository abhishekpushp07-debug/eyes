package studio.script.compiler.check

import java.util.Locale
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target

/** Synthetic repeated photo with one independently editable translation. */
public class StatusFixture {
    public var translated: Boolean = true
    public var crossed: Boolean = false
    public var calls: Int = 0
        private set

    private val roster = mapOf(1 to listOf("sample", "sample"), 2 to emptyList())
    private val policies = mapOf(
        "en" to AltText(Locale.ENGLISH, "image of", "picture of"),
        "fr" to AltText(Locale.FRENCH, "image de", "photo de"),
    )

    public val current: VisibleArt = VisibleArt(policies.keys, roster, policies) { _, id, ordinal, language ->
        calls++
        val target = ordinal == 1 && language == "fr"
        if (crossed && target) AltText.Image(id, AltText.Kind.AVATAR, null, decorative = true)
        else AltText.Image(id, AltText.Kind.CHAT_PHOTOGRAPH, null, if (!translated && target) null else "X")
    }

    public var omitTarget: Boolean = false

    /** A synthetic Ask binds the second use only. The first use always has the same region. */
    public fun withQuestion(): VisibleArt {
        fun header(n: Int) = PackHeader(TitleId("t"), SeasonId("s"), n, "Test", StoryDate(2026, 1, n), "")
        val option = OptionDef("A", targets = listOf(Target.Hotspot(AssetId("sample"), "r")))
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Q", null, listOf(option))
        val packs = mapOf(
            1 to EpisodePack(header(1), listOf(Op.Ask(0)), listOf(ask)),
            2 to EpisodePack(header(2), emptyList()),
        )
        val links = listOf(AltText.Question(1, 0, "sample", 1))
        return VisibleArt(policies.keys, roster, policies, packs, links) { _, id, ordinal, _ ->
            val regions = if (ordinal == 1 && omitTarget) emptyList() else listOf(AltText.Region("r", "L", "A"))
            AltText.Image(id, AltText.Kind.OTHER, null, "X", regions = regions)
        }
    }
}
