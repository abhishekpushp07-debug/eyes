package studio.script.model.ir

/** One episode-local completion address, shared by lowering and playback. */
public data class OutcomePoint(val interaction: Int, val option: Int, val lastIndex: Int, val resumePc: Int)
