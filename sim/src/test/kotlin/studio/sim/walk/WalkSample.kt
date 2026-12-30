package studio.sim.walk

import kotlinx.serialization.json.JsonObject
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.sim.CompiledInputs
import studio.testkit.Fixtures

/** One chat between two people. The first instruction that a test gives to an evening is number 2, behind the greeting. */
@Suppress("MagicNumber") // An invented May.
internal object WalkSample {
    private val caller = Contact(ContactId("caller"), "Caller")
    private val player = Contact(ContactId("self"), "ME", kind = ContactKind.ME)
    val thread = ThreadId("caller")
    private val manifest = TitleManifest(TitleId("demo"), "Demo", 1, 1, seasons = emptyList())
    private val chat =
        ThreadDef(thread, "Caller", ThreadKind.CHAT, "Caller", AppId("messages"), listOf(player.id, caller.id))

    fun title(vararg tables: Pair<String, JsonObject>): TitlePack =
        TitlePack(
            manifest = manifest,
            cast = Cast(listOf(player, caller), listOf(chat)),
            lexicon = emptyMap(),
            catalog = CatalogEntry.from(manifest),
            places = emptyMap(),
            assets = emptyMap(),
            release = false,
            tables = tables.toMap(),
        )

    fun evening(
        number: Int,
        questions: List<InteractionDef>,
        vararg ops: Op,
        pins: List<PinDef> = emptyList(),
    ): EpisodePack =
        EpisodePack(
            PackHeader(manifest.id, SeasonId("s1"), number, "Evening", StoryDate(2024, 5, number), "Evening"),
            listOf(Op.Enter(OpContext.InThread(thread)), says("Hello")) + ops + Op.Lock("End", true),
            questions,
            pins = pins,
        )

    fun says(text: String): Op = Op.Say(caller.id, Body.Text(text))

    fun reply(vararg options: OptionDef): InteractionDef =
        InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "And now?", null, options.toList())

    fun only(flags: String): FlagExpr = checkNotNull(FlagExpr.parse(flags).getOrNull())

    /**
     * Every practice title: a new one joins by itself, and one that was not compiled is a fault and is never left out.
     * To be walked a title needs an end that a player can reach. One that has none says so itself, with the reason, in a
     * file `not-walked.md` beside its title.toml.
     */
    fun practice(): List<CompiledInputs> {
        val sources = Fixtures.repoRoot().resolve("titles/_fixtures").toFile()
        val built = Fixtures.repoRoot().resolve("build/titles")
        return sources
            .list { folder, name -> folder.resolve(name).resolve("title.toml").exists() }
            .orEmpty()
            .filterNot { sources.resolve(it).resolve("not-walked.md").exists() }
            .sorted()
            .map { checkNotNull(CompiledInputs.read(built.resolve(it)).getOrNull()) { "$it is not compiled" } }
    }
}
