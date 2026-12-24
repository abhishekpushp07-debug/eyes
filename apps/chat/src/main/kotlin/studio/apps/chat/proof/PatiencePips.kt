package studio.apps.chat.proof

import androidx.compose.runtime.Immutable

@Immutable
internal data class PatiencePips(
    val lit: Int,
    val total: Int,
) {
    companion object {
        private const val EMPTY = 0

        fun project(
            total: Int,
            left: Int,
            hidden: Boolean,
            open: Boolean,
        ): PatiencePips? {
            if (hidden || !open || total <= EMPTY || left >= total) return null
            return PatiencePips(left.coerceAtLeast(EMPTY), total)
        }
    }
}
