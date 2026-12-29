package studio.apps.recorder.live

/** One writer-owned attempt. Only the VM may offer a retry, reply or tool. */
internal class SpokenChoice(
    private val take: LiveRecording,
    options: List<Option>,
    private val current: () -> SpokenChoice?,
    private val choose: (LiveRecording.Frame, Option) -> Unit,
) {
    data class Option(val id: String, val words: String)

    private val bound = options.toList()
    private val labels = buildList { for (option in bound) add(option.words) }
    private var spent = false

    init {
        require(bound.isNotEmpty() && bound.all { it.id.isNotBlank() && it.words.isNotBlank() })
        require(bound.distinctBy { it.id }.size == bound.size)
    }

    private fun available(frame: LiveRecording.Frame): Boolean =
        frame.hand == StopControl.Hand.INERT && frame.state.speaking == null &&
            frame === take.frame() && current() === this && !spent

    /** Render in order as full-width body buttons below the captions. */
    fun rows(frame: LiveRecording.Frame): List<String> = if (available(frame)) labels else emptyList()

    fun select(frame: LiveRecording.Frame, index: Int): Boolean {
        val option = bound.getOrNull(index) ?: return false
        if (!available(frame)) return false
        spent = true
        choose(frame, option)
        return true
    }
}
