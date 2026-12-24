package studio.apps.chat.proof

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import studio.engine.query.Pins
import studio.engine.query.Selectors.ProofChoice
import studio.kernel.ThreadId

/** The installation supplies the evidence UI without a production dependency between apps. */
@Stable
public interface ProofPresentation {
    /** Only the conversation named by a pending evidence transfer receives it. */
    public fun requestedProof(thread: ThreadId): ProofChoice? = null

    public fun onConversationReady(thread: ThreadId): Unit = Unit

    @Composable
    public fun Picker(
        proof: ConversationProof,
        inventory: Pins,
        unrelated: () -> Unit,
        quote: @Composable () -> Unit,
        content: @Composable () -> Unit,
    )

    @Composable
    public fun Pin(
        key: String,
        inventory: Pins,
    )
}
