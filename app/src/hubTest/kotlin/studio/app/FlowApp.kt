package studio.app

import kotlinx.coroutines.CompletableDeferred
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack

/** Pause real decoding at the episode boundary so a fast machine cannot skip the boot frame under test. */
internal class FlowApp : FrameApp() {
    val packs by lazy { TestPacks(listOf(MINI_ID, referenceId())) }
    val allowEpisode = CompletableDeferred<Unit>()
    var failAfterSend = false
    var damaged = false
    var rejectedTitle: TitleId? = null

    override fun source(): PackSource =
        object : PackSource by packs {
            override suspend fun title(id: TitleId): Outcome<TitlePack> =
                if (id == rejectedTitle) unavailable() else packs.title(id)

            override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
                allowEpisode.await()
                if (damaged) {
                    val cast = packs.installed(key.title).cast
                    return PackReader.read(byteArrayOf(), PackExpectation(key.title, key.season, key.episode, cast))
                }
                return packs.episode(key).map { if (failAfterSend) broken(it) else it }
            }
        }

    private fun broken(pack: EpisodePack): EpisodePack {
        val cast = packs.installed(MINI_ID).cast
        val context = OpContext.InThread(cast.threads.first().id)
        val player = cast.contacts.first { it.kind == ContactKind.ME }
        val arrival = pack.ops.filterIsInstance<Op.Say>().first { it.from != player.id && it.at != null }
        val line = Op.Say(player.id, Body.Text("Send"))
        return EpisodePack(pack.header, listOf(Op.Enter(context), arrival, line, Op.Ask(FIRST)))
            .withFirstAuthoredTime(checkNotNull(arrival.at).clock)
            .withHashes()
    }
}

private const val FIRST = 0
