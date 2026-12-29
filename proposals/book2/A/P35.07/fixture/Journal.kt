// Test compilation only. The production engine provides the immutable journal.
package studio.engine.vm

internal data class Journal(val events: Int = 0)
