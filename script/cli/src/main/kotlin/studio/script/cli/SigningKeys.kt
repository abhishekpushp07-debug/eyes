package studio.script.cli

import studio.script.model.seal.TrustedKeys
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.GeneralSecurityException
import java.security.KeyPair
import java.security.KeyStore
import java.security.PrivateKey

/**
 * The signing key of the sealed builds: one key in one PKCS12 store that the JDK's own `keytool` has made, outside every
 * repository, opened by a pass phrase from the environment. Nothing here makes a key, asks for one or prints one.
 * `docs/book3/keys.md` tells its owner how it is made, kept and changed.
 */
internal object SigningKeys {
    const val STORE = "STUDIO_SEAL_STORE"
    const val PASS = "STUDIO_SEAL_PASS"

    fun signer(call: PanelCall): KeyPair {
        val store = call.environment(STORE) ?: refuse("Set $STORE to the key store. docs/book3/keys.md tells how")
        return open(call, store)
    }

    fun open(
        call: PanelCall,
        store: String,
    ): KeyPair {
        val phrase = call.environment(PASS)?.toCharArray() ?: refuse("Set $PASS to the pass phrase of the key store")
        val keys = read(call.privateFile(store), phrase)
        if (TrustedKeys.line(keys.public) ==
            null
        ) {
            refuse("This is not a P-256 key. Make it with -keyalg EC -groupname secp256r1")
        }
        return keys
    }

    private fun read(
        file: Path,
        phrase: CharArray,
    ): KeyPair =
        try {
            val store = KeyStore.getInstance("PKCS12")
            Files.newInputStream(file).use { store.load(it, phrase) }
            val name = store.aliases().toList().singleOrNull() ?: refuse("Keep exactly one key in one store")
            val key = store.getKey(name, phrase) as? PrivateKey ?: refuse("The store holds no private key")
            KeyPair(store.getCertificate(name).publicKey, key)
        } catch (_: IOException) {
            refuse("The key store does not open. The pass phrase is wrong, or this is not a PKCS12 store")
        } catch (_: GeneralSecurityException) {
            refuse("The key store does not open. The pass phrase is wrong, or this is not a PKCS12 store")
        }
}

/**
 * `studioc keys trust <store>...` prints the list of public keys the app is built with, one line a store, all or nothing.
 * Stores with pass phrases of their own are asked for one at a time, and their lines put into one list.
 */
internal fun keysCommand(call: PanelCall): Int {
    val stores = call.words - TRUST
    if (call.words.firstOrNull() != TRUST || stores.isEmpty()) {
        call.output.appendLine("Usage: studioc keys $TRUST <store>...")
        return USAGE
    }
    stores.map { TrustedKeys.line(SigningKeys.open(call, it).public) }.forEach(call.output::appendLine)
    return SUCCESS
}

private const val TRUST = "trust"
