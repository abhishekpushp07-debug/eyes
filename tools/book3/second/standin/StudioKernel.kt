@file:Suppress("unused", "UNUSED_PARAMETER")

package studio.kernel

/** The JVM alone can make an exception without a stack trace. A name in the package wins over Kotlin's own. */
internal open class RuntimeException(
    message: String?,
    cause: Throwable?,
    suppression: Boolean,
    stackTrace: Boolean,
) : kotlin.RuntimeException(message, cause)
