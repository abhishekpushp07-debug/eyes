package studio.app.walk

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import org.robolectric.RuntimeEnvironment
import studio.app.RootState
import studio.app.SlicePlayer
import studio.engine.save.SaveFile
import studio.engine.session.ViewState
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.World
import studio.sim.walk.WalkPlan
import studio.sim.walk.stand

/**
 * What the disc would give back if the phone went dark now. At every stop it holds each answer so far and the same view, and
 * played again it stands where the engine stands. After the ending it holds what the next evening begins with.
 */
@OptIn(ExperimentalCoroutinesApi::class) // The value is read after the work is done.
internal class WalkSave(
    private val player: SlicePlayer,
) : AtStop {
    override fun stop(
        plan: WalkPlan,
        answer: Int,
    ) {
        val file = still()
        val saved = file.current ?: throw Lost("There is no evening on the disc")
        val count = saved.journal.inputs.size
        if (count != answer) throw Lost("The disc holds $count answers of $answer")
        val again = Replayer.replay(plan.pack, World.start(plan.title, plan.pack, saved.carry), saved.journal)
        val stands = plan.beats.getOrNull(answer.dec())?.after ?: plan.opening
        if (again !is ReplayResult.Finished || again.step.stand() != stands) {
            throw Lost("The journal of the disc leads somewhere else")
        }
    }

    override fun end(plan: WalkPlan) {
        val last =
            read()
                .season.results
                .getOrNull(
                    plan.pack.header.episode
                        .dec(),
                )
        if (last?.carry != plan.after) throw Lost("The next evening would begin with something else")
    }

    /** A list may still move by a pixel while the disc is read. When it stands still, the disc says the same. */
    private fun still(): SaveFile {
        var other = emptyList<String>()
        repeat(PATIENCE) {
            val file = read()
            other = file.view.apart(player.state.viewState)
            if (other.isEmpty()) return file
        }
        throw Lost("The disc remembers another view of the phone: $other")
    }

    /** The names of what is not the same. What stands there could be a word of the story. */
    private fun ViewState.apart(now: ViewState): List<String> {
        val here = parts()
        val there = now.parts()
        return (here.keys + there.keys).filter { here[it] != there[it] }
    }

    private fun ViewState.parts(): Map<String, JsonElement> {
        val all = Json.encodeToJsonElement(ViewState.serializer(), this).jsonObject
        val player = all["player"]?.jsonObject.orEmpty()
        return all - "player" + player.mapKeys { "player.${it.key}" }
    }

    /** Waits until everything lies on the disc, and reads it as a fresh start would. */
    private fun read(): SaveFile {
        val host = player.host
        val session = (host.state.value as? RootState.InTitle)?.session
        val title = (RuntimeEnvironment.getApplication() as WalkApp).title
        val file =
            host.scope.async {
                if (session?.flush() == false) throw Lost("The disc does not take the evening")
                host.graph
                    .store(title)
                    .load()
                    .getOrNull()
            }
        player.advanceUntil("the disc") { file.isCompleted }
        return file.getCompleted() ?: throw Lost("There is no save on the disc")
    }

    private companion object {
        const val PATIENCE = 5
    }
}
