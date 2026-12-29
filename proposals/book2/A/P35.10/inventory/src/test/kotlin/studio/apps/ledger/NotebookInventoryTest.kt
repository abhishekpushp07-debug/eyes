package studio.apps.ledger

import org.junit.Assert.*
import org.junit.Test
import studio.apps.ledger.book.NotebookHost
import studio.apps.ledger.book.NotebookInventory
import studio.apps.ledger.book.NotebookInventory.Child
import studio.apps.ledger.book.NotebookInventory.Selection

internal class NotebookInventoryTest {
    private val writer = NotebookInventory()
    private fun fresh() = checkNotNull(writer.select { true })

    @Test fun nestedInventoryChangeWinsEvenWhenOuterVerificationSucceeds() {
        lateinit var newer: Selection
        assertNull(writer.select {
            newer = fresh()
            true
        })
        assertTrue(writer.current(newer))
        assertNull(writer.select { false })
        assertNull(writer.reserve(newer))
        assertNull(writer.visit(newer))
        assertNull(writer.select {
            writer.withdraw()
            true
        })
    }

    @Test fun ownerCannotBeReplacedDuringFailedOrReentrantAcknowledgement() {
        val child = checkNotNull(writer.reserve(fresh()))
        assertFalse(writer.acknowledge(child) { error("early scan") })
        assertTrue(writer.terminal(child))
        assertFalse(writer.terminal(child))
        assertThrows(IllegalStateException::class.java) {
            writer.acknowledge(child) { error("busy") }
        }
        assertFalse(writer.acknowledge(child) {
            writer.withdraw()
            assertNull(writer.select { error("pending selection") })
            assertFalse(writer.acknowledge(child) { error("nested scan") })
            false
        })
        assertTrue(writer.acknowledge(child) { true })
        val other = checkNotNull(writer.reserve(fresh()))
        assertFalse(writer.terminal(child))
        assertTrue(writer.terminal(other))
        assertFalse(writer.acknowledge(child) { error("old scan") })
        assertNull(writer.select { error("new child still owns removal") })
        assertTrue(writer.acknowledge(other) { true })
    }

    @Test fun noCallbackPackChildPayloadOrResultIsReachable() {
        val types = setOf(NotebookInventory::class.java, Selection::class.java, Child::class.java)
        val allowed = types + NotebookHost::class.java + NotebookHost.Visit::class.java
        for (type in types) {
            val refs = type.declaredFields.map { it.type } + type.declaredMethods.map { it.returnType }
            for (ref in refs) assertTrue(ref.name, ref.isPrimitive || ref in allowed)
        }
    }
}
