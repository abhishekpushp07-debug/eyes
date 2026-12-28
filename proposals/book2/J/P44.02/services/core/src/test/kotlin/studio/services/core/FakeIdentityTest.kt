package studio.services.core

import java.io.Serializable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.services.core.fake.FakeIdentity
import studio.services.core.identity.IdentityState.SignedIn
import studio.services.core.identity.IdentityState.SignedOut
import studio.services.core.identity.IdentityState.Unavailable
import studio.services.core.identity.PlayerRef

class FakeIdentityTest {
    private val signedIn = SignedIn(PlayerRef(), "Sample")

    @Test
    fun onlyExplicitRequestsSignIn() = runBlocking {
        val phone = FakeIdentity(Unavailable)
        val view = phone.state
        assertFalse(view is MutableStateFlow<*>)
        assertSame(Unavailable, phone.signIn())
        phone.publish(SignedOut)
        phone.nextSignIn = signedIn
        assertSame(SignedOut, view.value)
        assertEquals(0, phone.requests)
        assertSame(signedIn, phone.signIn())
        assertSame(signedIn, view.value)
        assertSame(signedIn, phone.signIn())
        assertEquals(1, phone.requests)
        phone.publish(SignedOut)
        assertSame(SignedOut, phone.signIn())
        assertEquals(2, phone.requests)
    }

    @Test
    fun aPlatformChangeInvalidatesTheScriptedResponse() = runBlocking {
        val phone = FakeIdentity()
        phone.nextSignIn = signedIn
        phone.publish(Unavailable)
        phone.publish(SignedOut)
        assertSame(SignedOut, phone.signIn())
        assertEquals(1, phone.requests)
    }

    @Test
    fun handlesAreDistinctAndDescriptionsAreConstant() {
        val other = SignedIn(PlayerRef(), "Different")
        assertNotEquals(signedIn.player, other.player)
        assertEquals("PlayerRef", signedIn.player.toString())
        assertEquals(signedIn.player.toString(), other.player.toString())
        assertEquals("SignedIn", signedIn.toString())
        assertEquals(signedIn.toString(), other.toString())
    }

    @Test
    fun noIdentifierFieldOrSerializer() {
        val type = PlayerRef::class.java
        assertTrue(type.declaredFields.isEmpty())
        assertFalse(Serializable::class.java.isAssignableFrom(type))
        assertFalse(type.declaredAnnotations.any { it.annotationClass.java.name == "kotlinx.serialization.Serializable" })
        assertFalse(type.declaredMethods.any { it.name == "serializer" })
        assertFalse(type.declaredClasses.any { it.simpleName.contains("serializer", ignoreCase = true) })
        assertFalse(runCatching { Class.forName(type.name + "\$\$serializer") }.isSuccess)
    }

    @Test
    fun returningToTheSameProfileDoesNotRestoreAPreviousSession() {
        val phone = FakeIdentity(signedIn)
        val first = phone.session
        phone.publish(signedIn.copy(displayName = "New"))
        assertSame(first, phone.session)
        for (state in listOf(SignedOut, Unavailable, SignedIn(PlayerRef(), signedIn.displayName))) {
            val before = phone.session
            phone.publish(state)
            phone.publish(signedIn)
            assertSame(signedIn, phone.state.value)
            assertNotEquals(before, phone.session)
        }
    }
}
