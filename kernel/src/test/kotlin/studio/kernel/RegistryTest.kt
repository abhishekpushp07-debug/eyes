package studio.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RegistryTest {
    @Test
    fun orderedSnapshotWithNullableMiss() {
        var add: (() -> Unit)? = null
        val result =
            Registry.build<String, String> {
                register("b", "bravo")
                register("a", "alpha")
                add = { register("c", "charlie") }
            }
        val registry = assertIs<Outcome.Ok<Registry<String, String>>>(result).value
        checkNotNull(add).invoke()
        assertEquals(listOf("b", "a"), registry.keys)
        assertEquals("bravo", registry["b"])
        assertNull(registry["c"])
        assertNull(registry["unknown"])
    }

    @Test
    fun refusesToOverwriteAnExistingEntry() {
        val result =
            Registry.build<String, String> {
                register("key-name", "one")
                register("key-name", "two")
            }
        val problem = assertIs<Outcome.Err>(result).problems.single()
        assertEquals(ProblemCode.BIND_DUPLICATE_KEY, problem.code)
        assertTrue(problem.message.contains("key-name"))
    }
}
