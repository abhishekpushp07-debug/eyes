import os
R=os.getcwd()+'/ui/phone/src/main/kotlin/studio/ui/phone/paper/'
s=open(R+'LampView.kt').read()
for a,b in [
('''            val zoom =
                remember(stage, ratio) { ZoomState(IntSize((stage.height * ratio).toInt(), stage.height), stage) }
''','''            val zoom = remember(near, stage, ratio) { near.on(stage, ratio) }
'''),
('''    val lex = Studio.lexicon
    LaunchedEffect(lamp, free) {
''','''    val lex = Studio.lexicon
    val near = rememberSaveable(lamp, saver = Nearness.Saver) { Nearness() }
    LaunchedEffect(lamp, free) {
'''),
('''import androidx.compose.runtime.rememberCoroutineScope
''','''import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
'''),
]:
    assert s.count(a)==1,a
    s=s.replace(a,b)
open(R+'LampView.kt','w').write(s)
open(R+'Nearness.kt','w').write('''package studio.ui.phone.paper

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import studio.ui.phone.media.ZoomState
import studio.ui.phone.shell.writtenList

/** How close a sheet was brought, and how far it was pushed in parts of its room. It outlives Back, and a room of another size. */
internal class Nearness(
    private var scale: Float = WHOLE,
    private var pushed: Offset = Offset.Zero,
) {
    private var zoom: ZoomState? = null

    /** The same sheet in a room of this size, as wide as [ratio] of its height. */
    fun on(
        room: IntSize,
        ratio: Float,
    ): ZoomState {
        look()
        return ZoomState(IntSize((room.height * ratio).toInt(), room.height), room).also {
            val middle = room.toSize().toRect().center
            it.onGesture(middle, Offset(pushed.x * room.width, pushed.y * room.height), scale)
            zoom = it
        }
    }

    /** A room without any height shows no sheet, and nobody has moved it there. */
    private fun look() {
        val now = zoom?.geometry?.takeIf { it.viewport.x > NONE && it.viewport.y > NONE } ?: return
        scale = now.scale
        pushed = Offset(now.offset.x / now.viewport.x, now.offset.y / now.viewport.y)
    }

    companion object {
        private const val NONE = 0f
        private const val WHOLE = 1f
        private const val PARTS = 3

        val Saver =
            writtenList<Nearness>({ near ->
                near.look()
                near.run { listOf(scale, pushed.x, pushed.y) }
            }) { kept ->
                val parts = kept.filterIsInstance<Float>().filter(Float::isFinite)
                if (parts.size == kept.size && parts.size == PARTS) {
                    parts.let { (scale, x, y) -> Nearness(scale.coerceAtLeast(WHOLE), Offset(x, y)) }
                } else {
                    null
                }
            }
    }
}
''')
