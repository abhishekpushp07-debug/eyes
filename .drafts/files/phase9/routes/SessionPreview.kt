package studio.engine.session
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.kernel.ThreadId
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.StateFlow
internal typealias Foo = Int
public enum class SessionStatus { PLAYING }
public data class SessionState(
val view:RevealedWorld,
val director:DirectorState,
val status:SessionStatus,
val readThrough:PersistentMap<ThreadId,Int> = persistentMapOf(),
) {
public val interaction:studio.engine.query.InteractionView? get()=view.interaction
}
public class TitleSession(public val state:StateFlow<SessionState>)
