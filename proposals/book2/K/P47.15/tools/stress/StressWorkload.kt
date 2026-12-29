package studio.stress

/** One synthetic episode in memory. All references are zero-based ordinals. */
internal class StressWorkload(formIds: List<Int>) {
    enum class Paper { TYPED, SCAN, CAPTURE }
    data class Message(val thread: Int, val row: Int, val picture: Int?) {
        val text: String get() = "T$thread R$row t$thread EXTRA${thread}N$row"
    }

    // Preserve duplicates through validation. The real form inventory must come from the compiler.
    val questions = buildList<Int> {
        addAll(formIds)
        require(isNotEmpty() && all { it >= 0 } && distinct().size == size)
        sort()
    }

    val pictureSlots = 0 until 200
    val threads = buildList<List<Message>> {
        repeat(40) { thread ->
            add(buildList {
                repeat(if (thread == 0) 3050 else 50) { row ->
                    add(Message(thread, row, row.takeIf { thread == 0 && it in pictureSlots }))
                }
            })
        }
    }
    val pins = buildList { addAll(threads.first().take(300)) }
    val papers = buildList { repeat(60) { add(Paper.entries[it % Paper.entries.size]) } }
    val recordingLines = 0 until 800
    val calls = 0 until 50
    val scenes = 0 until 30

    fun search(token: String) = threads.asSequence().flatten().filter { message ->
        message.text.split(' ').any { it.equals(token, ignoreCase = true) }
    }
}
