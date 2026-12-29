package studio.engine.paper

import kotlinx.collections.immutable.PersistentList

/**
 * The card in his hand. [ask] is the breath that is his now, and null while the room has the floor. A silence stands among
 * the [said] as null. [breaths] is how often he can speak, so he knows that something will stay unsaid.
 */
@Suppress("LongParameterList")
public class SpeechView internal constructor(
    public val name: String,
    public val ask: Int?,
    public val said: PersistentList<String?>,
    public val points: PersistentList<Point>,
    /** The option that says nothing in this breath. */
    public val silence: Int?,
    public val breaths: Int,
) {
    /** What he has not said yet. Without an [option] he cannot say it in this breath. */
    public class Point internal constructor(
        public val words: String,
        public val option: Int?,
    )
}
