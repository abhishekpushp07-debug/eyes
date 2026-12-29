@file:Suppress("unused", "UNUSED_PARAMETER")

package java.text

object Normalizer {
    enum class Form { NFKD }

    fun normalize(text: String, form: Form): String = standIn()
}
