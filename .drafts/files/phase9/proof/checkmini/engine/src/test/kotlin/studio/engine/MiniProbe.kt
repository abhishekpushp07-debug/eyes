package studio.engine
import kotlin.test.Test
import studio.engine.vm.*
import studio.engine.world.World
import studio.engine.director.*
import studio.testkit.VirtualDirector
internal class MiniProbe {
@Test fun run() {
val fixture = sample()
val (title,pack) = fixture
var step = CheckedVm.run(pack,World.start(title,pack))
VirtualDirector({scope,clock -> RevealLoop(scope,title,pack,clock)}, { it.state }).use { v ->
val loop = v.director
loop.onStep(step)
v.advance(0L)
repeat(1000) {
    val state=loop.state.value
    if (state.mode==DirectorMode.ENDED) return@repeat
    when {
        state.locked && state.ending == null -> loop.unlock(state.notices.lastOrNull())
        state.mode == DirectorMode.WAITING_FOCUS -> loop.focus(state.notices.last().context)
        state.mode == DirectorMode.IDLE || state.ready != null -> {
            val input=FirstRight(fixture,step)
            if(input!=null && (input!=Input.Send || state.ready!=null)) {
                step=validStep(pack,step.world,input)
                loop.onStep(step)
            }
        }
    }
    v.advance(250L)
}
for ((at,s) in v.timeline()) {
    if ((s.composing?.typedGraphemes?:0)>0) continue
    println(listOf(at,s.revealed,s.mode,s.locked,s.focus,s.notices.size,s.typing.size,s.composing!=null,s.ready!=null,s.receipts,s.ending!=null,s.silence!=null).joinToString(" "))
}
}
}
}
