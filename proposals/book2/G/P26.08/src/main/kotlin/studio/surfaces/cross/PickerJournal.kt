package studio.surfaces.cross

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FileOutputStream
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import studio.surfaces.cross.GatherBoard.Checkpoint
import studio.surfaces.cross.GatherBoard.Identity
import studio.surfaces.cross.GatherBoard.Removal

/** JVM proposal. The host supplies a private path and stable opaque evidence keys, never labels. */
internal class PickerJournal(
    private val path: Path,
    private val attempt: String,
    sizes: Set<Int>,
) : AutoCloseable {
    // Ordinals are on disk. The first four entries retain the gather-1 encoding.
    private enum class Stage {
        IDLE, EDIT, EDIT_REFUSED, EDIT_ACCEPTED, SEND, SEND_REFUSED, SEND_ACCEPTED, COMPLETE
    }

    private data class State(
        val id: Identity,
        val chips: List<String>,
        val item: String? = null,
        val removal: Boolean = false,
        val stage: Stage = Stage.IDLE,
    )

    private val lock = FileChannel.open(path.resolveSibling("${path.fileName}.lock"), CREATE, WRITE)
    private var state = State(Identity(attempt, 0), emptyList())
    private var child: Any? = null
    private var dispatching = false
    val outstanding get() = child
    val submission: Identity? get() = when (state.stage) {
        Stage.SEND, Stage.SEND_REFUSED, Stage.SEND_ACCEPTED -> state.id.takeIf { lock.isOpen }
        else -> null
    }
    val board: GatherBoard<String>

    private inner class Writer : GatherBoard.StoredJournal {
        override val ready get() = lock.isOpen && child == null && state.stage == Stage.IDLE &&
            state.id.number < Long.MAX_VALUE
        override fun reserve(removal: Removal) = ready
        override fun identity(child: Any) = state.id.takeIf { child === outstanding }
        override fun terminal(child: Any): Boolean? = when {
            child !== outstanding -> null
            state.stage == Stage.EDIT_ACCEPTED -> true
            state.stage == Stage.EDIT_REFUSED -> false
            else -> null
        }

        override fun activate(child: Any) {
            check(ready)
            this@PickerJournal.child = child
            try {
                val saved = checkNotNull(board.checkpoint(child))
                val id = Identity(attempt, state.id.number + 1)
                save(State(id, saved.chips, saved.item, saved.removal, Stage.EDIT))
            } catch (failure: Throwable) {
                close()
                throw failure
            }
        }

        override fun record(child: Any, committed: Boolean) = receipt(child, committed)

        override fun acknowledge(child: Any): Boolean {
            val accepted = terminal(child) ?: return false
            val item = checkNotNull(state.item)
            val after = when {
                !accepted -> state.chips
                state.removal -> state.chips - item
                else -> state.chips + item
            }
            save(State(state.id, after))
            this@PickerJournal.child = null
            return true
        }

        override fun submit(dispatch: () -> Boolean): Boolean {
            check(ready)
            val id = Identity(attempt, state.id.number + 1)
            try {
                save(State(id, state.chips, stage = Stage.SEND))
            } catch (failure: Throwable) {
                close()
                throw failure
            }
            dispatching = true
            val accepted = try {
                val result = dispatch()
                if (!dispatching) return true // The actor owns the outcome, including any inline reply.
                result
            } finally {
                dispatching = false
            }
            check(submissionReceipt(id, accepted) && acknowledgeSubmission(id))
            return accepted
        }
    }

    init {
        try {
            require(attempt.isNotBlank())
            checkNotNull(lock.tryLock())
            val capacity = sizes.maxOrNull() ?: 0
            val input = try {
                Files.newInputStream(path)
            } catch (_: NoSuchFileException) {
                null
            }
            if (input != null) state = DataInputStream(input).use { read(it, capacity) }
            val saved = state
            if (saved.stage == Stage.COMPLETE) require(saved.chips.isEmpty())
            if (submission != null) require(saved.chips.isNotEmpty() || 0 in sizes)
            board = GatherBoard(sizes, Writer(), if (saved.item == null) saved.chips else emptyList())
            if (saved.stage == Stage.COMPLETE) board.depart()
            if (saved.item != null) {
                val rebound = if (saved.removal) Removal() else Any()
                child = rebound
                require(board.restore(Checkpoint(saved.id, saved.chips, saved.item, saved.removal), rebound))
            }
        } catch (failure: Throwable) {
            lock.close()
            throw failure
        }
    }

    /** A terminal receipt may arrive before the board callback. Only the board can acknowledge it. */
    fun receipt(child: Any, committed: Boolean): Boolean {
        if (child !== outstanding || state.stage != Stage.EDIT) return false
        save(state.copy(stage = if (committed) Stage.EDIT_ACCEPTED else Stage.EDIT_REFUSED))
        return true
    }

    /** Only inside a reserved Send. True means handed off. The actor alone can report the outcome. */
    fun handoff(dispatch: (Identity) -> Unit): Boolean {
        if (!dispatching) return false
        val id = submission ?: return false
        dispatching = false
        dispatch(id)
        return true
    }

    /** The reserved answer survives UI departure until this exact Send is acknowledged. */
    fun submissionKeys(id: Identity): List<String>? =
        if (id == submission) java.util.Collections.unmodifiableList(state.chips) else null

    /** For a lost Send result the host must match the external writer's exact submission identity. */
    fun submissionReceipt(id: Identity, accepted: Boolean): Boolean {
        if (dispatching || id != submission || state.stage != Stage.SEND) return false
        save(state.copy(stage = if (accepted) Stage.SEND_ACCEPTED else Stage.SEND_REFUSED))
        return true
    }

    fun acknowledgeSubmission(id: Identity): Boolean {
        if (dispatching || id != submission) return false
        when (state.stage) {
            Stage.SEND_REFUSED -> save(State(id, state.chips))
            Stage.SEND_ACCEPTED -> {
                save(State(id, emptyList(), stage = Stage.COMPLETE))
                board.depart()
            }
            else -> return false
        }
        return true
    }

    private fun read(input: DataInputStream, capacity: Int): State = with(input) {
        val format = readUTF()
        require((format == "gather-1" || format == "gather-2") && readUTF() == attempt)
        val number = readLong()
        val count = readInt()
        require(number > 0 && count in 0..capacity)
        val id = Identity(attempt, number)
        val chips = List(count) { readUTF() }
        val stage = requireNotNull(Stage.entries.getOrNull(readUnsignedByte()))
        require(format == "gather-2" || stage <= Stage.EDIT_ACCEPTED)
        val image = when (stage) {
            Stage.EDIT, Stage.EDIT_REFUSED, Stage.EDIT_ACCEPTED -> {
                val removal = readUnsignedByte()
                require(removal in 0..1)
                State(id, chips, readUTF(), removal == 1, stage)
            }
            else -> State(id, chips, stage = stage)
        }
        require(read() == -1)
        image
    }

    private fun save(next: State) {
        val temp = Files.createTempFile(path.toAbsolutePath().parent, "gather", ".tmp")
        try {
            FileOutputStream(temp.toFile()).use { file ->
                with(DataOutputStream(file)) {
                    writeUTF("gather-2")
                    writeUTF(attempt)
                    writeLong(next.id.number)
                    writeInt(next.chips.size)
                    next.chips.forEach(::writeUTF)
                    writeByte(next.stage.ordinal)
                    if (next.item != null) {
                        writeBoolean(next.removal)
                        writeUTF(next.item)
                    }
                    flush()
                    file.fd.sync()
                }
            }
            Files.move(temp, path, ATOMIC_MOVE, REPLACE_EXISTING)
            state = next
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    override fun close() {
        board.depart()
        child = null
        lock.close()
    }
}
