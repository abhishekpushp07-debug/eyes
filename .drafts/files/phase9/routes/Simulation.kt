package studio.engine.session
import studio.engine.director.*
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.engine.vm.*
import studio.engine.world.*
import studio.script.model.pack.TitlePack
import studio.script.model.ir.EpisodePack
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

public sealed interface Intent {
public data class StartEpisode(val n:Int):Intent
public data class Unlock(val notice:Notice):Intent
public data class Focus(val ctx:Ctx?):Intent
public data class Play(val input:Input):Intent
public data class SetPace(val pace:Pace):Intent
public data object Close:Intent
}
public enum class SessionStatus { BOOTING, PLAYING, EPISODE_ENDED, CLOSED }
public data class SessionState(
val view:RevealedWorld,
val director:DirectorState,
val status:SessionStatus,
val readThrough:PersistentMap<ThreadId,Int> = persistentMapOf(),
val lastRejection:String?=null
) {
public val interaction:studio.engine.query.InteractionView? get()=view.interaction
}
public class TitleSession(scope:CoroutineScope,title:TitlePack,private val pack:EpisodePack,clock:WallClock,dispatcher:CoroutineDispatcher) {
internal var world:World=World.start(title,pack)
private val loop = RevealLoop(scope,title,pack,clock)
private val output=MutableStateFlow(SessionState(RevealedWorld(world,0,pack),loop.state.value,SessionStatus.BOOTING))
public val state:StateFlow<SessionState> = output.asStateFlow()
private var started=false
init {scope.launch(dispatcher) {loop.state.collect {if(started) update(it)}};intent(Intent.StartEpisode(1))}
private fun update(screen:DirectorState) {
val status=if(screen.mode==DirectorMode.ENDED)SessionStatus.EPISODE_ENDED else SessionStatus.PLAYING
output.value=SessionState(RevealedWorld(world,screen.revealed,pack),screen,status)
}
private fun submit(step:Step) {
world=step.world
loop.onStep(step)
update(loop.state.value)
}
public fun intent(intent:Intent) {
when(intent){
is Intent.StartEpisode -> {started=true;submit(Vm.run(pack,world))}
is Intent.Unlock ->loop.unlock(intent.notice)
is Intent.Focus ->loop.focus(intent.ctx)
is Intent.Play->submit(checkNotNull(Vm.apply(pack,world,intent.input).getOrNull()))
is Intent.SetPace ->loop.setPace(intent.pace)
Intent.Close -> loop.close()
}
}
}
