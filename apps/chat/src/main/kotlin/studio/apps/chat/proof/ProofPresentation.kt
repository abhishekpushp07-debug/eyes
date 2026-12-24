package studio.apps.chat.proof

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import studio.engine.query.Pins

/** The installation supplies the evidence UI without a production dependency between apps. */
@Stable
public interface ProofPresentation {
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
