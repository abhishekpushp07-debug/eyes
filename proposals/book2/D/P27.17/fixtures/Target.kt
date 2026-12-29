package studio.script.model.ir

import studio.kernel.ThreadId

// Standalone JVM fixture for the P05.12 message payload. Omit in the engine module.
sealed interface Target {
    data class Message(val thread: ThreadId, val fragment: String) : Target
}
