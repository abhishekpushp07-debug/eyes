package studio.surfaces

import kotlinx.collections.immutable.toPersistentList
import studio.engine.session.FileSpace
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Resolution
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.testkit.Fixtures

/** Any compiled title lends its manifest; nothing of its story is used. */
internal val base: Pair<TitlePack, EpisodePack> by lazy {
    val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/$id/title.pack")).getOrNull())
    title to checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/$id/s1/e01.pack")).getOrNull())
}

private fun InteractionDef.until(pc: Int) =
    InteractionDef(present, tool, Resolution.OPTIONAL, prompt, anchor, options, pc)

internal val ownChat = ThreadId("own")
private val chatApp by lazy {
    base.first.cast.threads
        .first()
        .host
}

internal class HearingPacks(
    talk: List<Op>,
    questions: List<HearingQuestion>,
    texts: String?,
    change: (Sitting) -> Sitting,
) : PackSource {
    private val window =
        texts
            ?.let {
                listOf(Op.Enter(OpContext.InThread(ownChat)), Op.Say(ada, Body.Text(it)), Op.Enter(OpContext.InScene))
            }.orEmpty()
    private val ops =
        talk +
            questions.indices.flatMap { ask ->
                if (ask == FIRST) listOf(Op.Ask(ask)) + window else listOf(spoken(GO_ON, LATER), Op.Ask(ask))
            }
    private val sitting =
        Sitting(
            name = "The van in the yard",
            kind = Sitting.Kind.HEARING,
            from = hearingLine(FIRST),
            until = hearingLine(ops.size),
            seats =
                listOf(
                    Sitting.Seat(kit, "Chair", Sitting.Side.BENCH),
                    Sitting.Seat(theo, "For the yard", Sitting.Side.THEIRS, "T-"),
                    Sitting.Seat(nell, "Keeper of the gate", Sitting.Side.WITNESS),
                    Sitting.Seat(caller, "Witness by telephone", Sitting.Side.WITNESS),
                    Sitting.Seat(ada, "For the driver", Sitting.Side.OURS, "D-"),
                ),
            moves =
                questions.mapIndexedNotNull {
                    ask,
                    question,
                    ->
                    question.move?.let { Sitting.Move(hearingLine(ops.indexOf(Op.Ask(ask))), it, question.voices) }
                },
            degrees = listOf(Sitting.Degree("end", "Put off to Thursday.")),
        )
    val title =
        base.first.copy(
            cast =
                Cast(
                    listOf(
                        Contact(ada, "Ada", kind = ContactKind.ME),
                        Contact(kit, "Kit"),
                        Contact(theo, "Theo"),
                        Contact(nell, "Nell"),
                        Contact(caller, "+44 001", aliases = listOf("Voice"), kind = ContactKind.UNKNOWN_NUMBER),
                    ),
                    base.first.cast.threads +
                        ThreadDef(ownChat, "own", ThreadKind.CHAT, "Nell", chatApp, listOf(ada, nell)),
                ),
            files = hearingFiles(base.second.header),
        )
    private val pack =
        EpisodePack(
            base.second.header,
            ops + Op.Lock("End", true),
            questions.mapIndexed { ask, question ->
                when {
                    ask == FIRST && texts != null -> question.def.until(talk.size + window.size)
                    question.closes == null -> question.def
                    question.closes in questions.indices -> question.def.until(ops.indexOf(Op.Ask(question.closes)))
                    else -> question.def.until(ops.size)
                }
            },
            direction =
                hearingPages +
                    questions.withIndex().associate { (ask, question) ->
                        "choice.${ops.indexOf(Op.Ask(ask))}" to
                            question.note
                    } +
                    (Sittings.TABLE.name to Sittings.TABLE.encode(mapOf("yard" to change(sitting)))),
        )

    override suspend fun titles() = listOf(title.manifest.id)

    override suspend fun title(id: TitleId) = Outcome.Ok(title)

    override suspend fun episode(key: EpisodeKey) = Outcome.Ok(pack)

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Nothing = error("A hearing needs no raw asset")
}

internal class HearingStorage : FileSpace {
    private val bytes = mutableMapOf<String, ByteArray>()

    override fun read(name: String) = bytes[name]?.copyOf()

    override fun writeTemp(
        name: String,
        bytes: ByteArray,
    ) {
        this.bytes[name] = bytes.copyOf()
    }

    override fun sync(name: String) = check(name in bytes)

    override fun rename(
        from: String,
        to: String,
    ): Boolean {
        bytes[to] = bytes.remove(from) ?: return false
        return true
    }

    override fun delete(name: String) {
        bytes.remove(name)
    }

    override fun list() = bytes.keys.sorted().toPersistentList()
}

private const val FIRST = 0
private const val GO_ON = "Kit: \"Go on.\""
private const val LATER = "10:30"
