package studio.benchmark

/** In-memory plan for one enrolled physical Floor phone and build. No Android collection. */
internal object BaselineProfileBook2 {
    enum class Journey {
        HUB_WITH_SERVICES,
        TITLE_BOOT, COLD_OPEN, RECEIVE, REPLY, SEND, DAY, LONG_CHAT_SCROLL, PICKER, SEARCH_TYPE, COMPARE,
        LOUPE, PHOTO_ROWS, PHOTO_PANELS, CLOCK_LANES, LINKER, FINAL_ANSWER,
        RECORDER, CALL, SCENE, STREAM, PAPER, CASE_BOARD, SETTINGS, LANGUAGE_SWITCH,
    }

    enum class Mode { WITHOUT, WITH }

    data class Trial(val journey: Journey, val mode: Mode, val attempt: Int)
    class Enrollment
    data class Reading(val source: Enrollment, val trial: Trial, val compiled: Boolean, val elapsedNs: Long)

    val startup = Journey.HUB_WITH_SERVICES
    val trials = buildList {
        for (mode in Mode.entries) {
            for (journey in Journey.entries) {
                val count = if (journey == startup) 10 else 1
                for (attempt in 1..count) add(Trial(journey, mode, attempt))
            }
        }
    }

    fun checkPair(enrollment: Enrollment, readings: List<Reading>) {
        val missing = trials.toMutableSet()
        for ((source, trial, compiled, ns) in readings) {
            require(source === enrollment)
            require(missing.remove(trial))
            require(compiled == (trial.mode == Mode.WITH) && ns > 0)
        }
        require(missing.isEmpty())
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.contentEquals(arrayOf("--dry-run")))
        println("DRY RUN ONLY on synthetic journey names")
        println("Startup $startup")
        for (journey in Journey.entries) println("Baseline $journey")
        println("Rebuild and reinstall. Verify compilation mode on the same physical Floor phone.")
        for ((journey, mode, attempt) in trials) {
            val metric = if (journey == startup) "profileColdMs" else "profileFirstOpenMs"
            println("$mode $metric $journey $attempt")
        }
    }
}
