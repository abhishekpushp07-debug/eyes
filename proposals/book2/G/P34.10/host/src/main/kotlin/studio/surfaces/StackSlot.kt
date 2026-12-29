package studio.surfaces

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import studio.engine.vm.Input
import studio.surfaces.SessionStack.Send

/** One private slot for the session lifetime. Views and their journals may come and go. */
internal class StackSlot(private val path: Path, private val decode: (ByteArray) -> List<Input>?) {
    private var active: Operation? = null

    @Synchronized fun reserve(run: Int, send: Send): Operation? {
        if (active != null) return null
        return Operation(run, send).also { active = it }
    }

    fun interface Ticket {
        fun install(): Boolean
    }

    inner class Operation(private val run: Int, private val send: Send) {
        private var proof: StackSave.Writer? = null
        private var prefix: List<Input> = emptyList()
        private var offered = 0L
        private var installed = 0L

        /** On the actor, request a snapshot even when a refusal did not publish a frame. */
        fun record(
            owner: Int,
            input: Input,
            accepted: Boolean,
            before: List<Input>,
            after: List<Input>,
            checkpoint: () -> Unit,
        ): Boolean {
            synchronized(this@StackSlot) {
                if (active !== this || owner != run || proof != null) return false
                proof = StackSave.Writer.capture(owner, 0, send, input, accepted, before, after) ?: return false
                prefix = after.toList()
            }
            checkpoint()
            return true
        }

        /** Bypass snapshot deduplication until the first ticket exists. The worker retries that same ticket. */
        fun needsCheckpoint(owner: Int, inputs: List<Input>): Boolean = synchronized(this@StackSlot) {
            active === this && owner == run && proof != null && offered == 0L && inputs == prefix
        }

        /** Attach this ticket to the exact revision offered to Autosave, including view-only changes. */
        fun capture(owner: Int, replacement: Boolean, inputs: List<Input>, encode: () -> ByteArray): Ticket? =
            synchronized(this@StackSlot) {
                val captured = proof ?: return null
                if (active !== this || owner != run || replacement || offered == Long.MAX_VALUE) return null
                if (inputs.size < prefix.size || inputs.subList(0, prefix.size) != prefix) return null
                val expected = inputs.toList()
                prefix = expected
                val revision = ++offered
                fun live() = active === this && revision == offered && revision > installed
                Ticket {
                    synchronized(this@StackSlot) { if (!live()) return@Ticket false }
                    val image = captured.encode(expected, encode(), decode) ?: return@Ticket false
                    StackSave.stage(path, image) { temp ->
                        synchronized(this@StackSlot) {
                            if (!live()) return@stage false
                            Files.move(temp, path, ATOMIC_MOVE, REPLACE_EXISTING)
                            installed = revision
                            true
                        }
                    }
                }
            }

        /** Only the matching journal's own durable acknowledgement releases this reservation. */
        fun reconcile(host: SessionStack): Boolean {
            fun ready() = active === this && installed > 0 && installed == offered && host.pending == send
            val revision = synchronized(this@StackSlot) {
                if (!ready()) return false
                installed
            }
            val saved = StackSave.read(send, path, decode) ?: return false
            return synchronized(this@StackSlot) {
                if (!ready() || installed != revision) return false
                if (!host.acknowledge(send) && !(host.receipt(saved) && host.acknowledge(send))) return false
                active = null
                true
            }
        }
    }
}
