package studio.engine

import studio.engine.vm.Execution
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.WorldHash
import studio.engine.vm.accept
import studio.engine.vm.execute
import studio.engine.vm.expire
import studio.engine.vm.finish
import studio.engine.vm.waitsForSend
import studio.engine.world.World
import studio.engine.world.current
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

/** Private instruction observation. There is no equivalent extra committed input. */
internal fun exchangeBoundary(
    pack: EpisodePack,
    before: World,
    input: Input,
    expected: Step,
    pc: Int,
): String {
    check(pack.ops[pc] is Op.Enter)
    val cursor = Execution(pack, before)
    check(cursor.accept(input) == null)
    repeat(pack.ops.size) {
        check(cursor.block == null)
        val main = cursor.world.cursor.frame == null
        if (main) {
            cursor.expire()
            check(cursor.world.pending.interaction == null && cursor.world.pending.page == null)
        }
        val op = checkNotNull(cursor.world.cursor.current(pack))
        val address = cursor.world.cursor.pc.takeIf { main }
        if (address != null) {
            check(!cursor.waitsForSend(op))
            cursor.visited.add(address)
        }
        cursor.origin = address
        cursor.execute(op)
        if (address != pc) return@repeat
        val exact = cursor.world
        val terminal = cursor.finish()
        check(terminal == expected)
        check(exact.seq == terminal.world.seq)
        check(exact.cursor.pc == pc + 1)
        return WorldHash.of(exact)
    }
    error("Missing exchange instruction")
}
