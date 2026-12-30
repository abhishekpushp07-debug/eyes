package studio.ui.phone.guide

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Properties
import java.util.UUID
import studio.script.model.Skill

enum class SkillEvent { Demonstrated, DoneUnaided, DoneAssisted, Missed }

data class SkillProgress(val shown: Boolean, val doneUnaided: Boolean, val misses: Int)

data class ReturningSkills<S>(val known: Set<S>, val demonstrated: Set<S>) {
    init { require(known.containsAll(demonstrated)) }

    /** Guidance level, timing and urgency still apply before showing a mark. */
    fun considerCoach(skill: S, stuckLevel: Int): Boolean {
        require(stuckLevel in 0..3)
        return skill !in demonstrated && (skill !in known || stuckLevel >= 2)
    }
}

/** One private directory per player and studio. Call on the storage thread. */
class SkillBook(playerDirectory: File, title: String) {
    private val file = File(playerDirectory, "guidance.properties")
    private val prefix = "title.$title."
    init { require(title.isNotBlank()) }

    // Older books stored the studio-wide opening and replay flags outside the title namespace.
    private fun Properties.keysFor(skill: Skill, field: String) = stringPropertyNames().filter {
        (it.startsWith("title.") && it.endsWith(".$skill.$field")) ||
            ((field == "opened" || field == "again") && it == "$field.$skill")
    }

    /** A miss or assisted answer alone never consumes the first demonstration. */
    fun firstTime(skill: Skill): Boolean = read {
        !containsKey("learnt.$skill") || keysFor(skill, "again").isNotEmpty()
    }

    fun progress(skill: Skill): SkillProgress = read {
        val key = "$prefix$skill"
        SkillProgress(containsKey("$key.shown"), containsKey("$key.done"), misses(key))
    }

    private fun Properties.misses(key: String) = getProperty("$key.misses")?.toIntOrNull()?.coerceAtLeast(0) ?: 0

    fun known(): Set<Skill> = read { knownSkills() }

    /** A completed episode attests familiarity only. Never invent local attempts or demonstrations. */
    internal fun rememberFinished(skills: Set<Skill>) {
        if (skills.isEmpty()) return
        update {
            for (skill in skills) setProperty("learnt.$skill", "1")
        }
    }

    private fun Properties.knownSkills() = Skill.entries.filterTo(linkedSetOf()) {
        containsKey("learnt.$it") || containsKey("$prefix$it.misses") || containsKey("$prefix$it.assisted")
    }

    private fun Properties.history(): ReturningSkills<Skill> {
        val shown = stringPropertyNames().filter { it.startsWith("title.") && it.endsWith(".shown") }
        return ReturningSkills(knownSkills(), Skill.entries.filterTo(linkedSetOf()) { skill ->
            shown.any { it.endsWith(".$skill.shown") }
        })
    }

    /** Spend the allowance once when the prompt opens, even if no mark appears. */
    internal fun begin(skill: Skill): Pair<ReturningSkills<Skill>, Boolean> = update {
        val snapshot = history()
        val firstUse = skill !in snapshot.known && keysFor(skill, "opened").isEmpty()
        setProperty("$prefix$skill.opened", "1")
        snapshot to firstUse
    }

    /** Recheck against the latest book before committing a visible mark. */
    internal fun claim(skill: Skill, stuck: Int): Boolean = synchronized(lock) {
        val permitted = read { history().considerCoach(skill, stuck) }
        if (permitted) record(skill, SkillEvent.Demonstrated)
        permitted
    }

    /** Retain one instance per accepted outcome when the caller can lose the store reply. */
    internal inner class Outcome(private val skill: Skill, private val event: SkillEvent) {
        val receipt: UUID = UUID.randomUUID()
        private val generation = read { getProperty("forgetGeneration") }
        private var started = false

        fun submit(selected: SkillBook): Boolean = synchronized(lock) {
            if (selected !== this@SkillBook || started) return@synchronized false
            started = true
            read {
                if (generation != getProperty("forgetGeneration")) return@read false
                applyEvent(skill, event)
                setProperty("${prefix}lastOutcome", receipt.toString())
                persist()
                true
            }
        }

        /** A missing or superseded receipt gives no permission to repeat the write. */
        fun confirmed(selected: SkillBook): Boolean = selected.file == file && selected.prefix == prefix &&
            selected.confirmed(receipt)
    }

    /** Only a matching receipt proves a write. A restored identifier has no submission path. */
    internal fun confirmed(receipt: UUID): Boolean = read {
        getProperty("${prefix}lastOutcome") == receipt.toString()
    }

    fun record(skill: Skill, event: SkillEvent) = update { applyEvent(skill, event) }

    private fun Properties.applyEvent(skill: Skill, event: SkillEvent) {
        val key = "$prefix$skill"
        setProperty("$key.opened", "1")
        when (event) {
            SkillEvent.Missed -> {
                val count = misses(key)
                if (count < Int.MAX_VALUE) setProperty("$key.misses", (count + 1).toString())
            }
            SkillEvent.DoneAssisted -> setProperty("$key.assisted", "1")
            SkillEvent.Demonstrated, SkillEvent.DoneUnaided -> {
                val field = if (event == SkillEvent.Demonstrated) "shown" else "done"
                setProperty("$key.$field", "1")
                setProperty("learnt.$skill", "1")
                keysFor(skill, "again").forEach { remove(it) }
            }
        }
    }

    /** An explicit replay never grants another first-use allowance. */
    fun showAgain() = update {
        for (skill in Skill.entries) {
            keysFor(skill, "shown").forEach { remove(it) }
            if (containsKey("learnt.$skill")) setProperty("$prefix$skill.again", "1")
        }
    }

    /** Forget across the player's titles. A story-only reset leaves this sidecar untouched. */
    fun forgetAll() = update {
        clear()
        // Invalidate even unsubmitted outcomes kept on another handle for this player.
        this["forgetGeneration"] = UUID.randomUUID().toString()
    }

    private fun <T> read(block: Properties.() -> T): T = synchronized(lock) {
        val state = Properties()
        if (file.exists()) file.inputStream().use { state.load(it) }
        state.block()
    }

    private fun <T> update(block: Properties.() -> T) = read {
        val result = block()
        persist()
        result
    }

    private fun Properties.persist() {
        val folder = Files.createDirectories(file.toPath().parent)
        val temp = Files.createTempFile(folder, "guide-", ".tmp")
        try {
            Files.newOutputStream(temp).use { store(it, null) }
            Files.move(temp, file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    private companion object {
        val lock = Any() // Serialize all handles in this process.
    }
}
