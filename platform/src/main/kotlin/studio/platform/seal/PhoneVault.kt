package studio.platform.seal

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.Key
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/** Closes a few bytes so that only this phone can open them again. Both give nothing when the phone cannot do it. */
internal interface Vault {
    fun close(
        plain: ByteArray,
        name: String,
    ): ByteArray?

    fun open(
        closed: ByteArray,
        name: String,
    ): ByteArray?
}

/** One key in the key store of the phone. It is made there and cannot be read out, not even by this app. */
internal object PhoneVault : Vault {
    private const val STORE = "AndroidKeyStore"
    private const val ALIAS = "studio.doors"
    private const val CIPHER = "AES/GCM/NoPadding"
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val NONCE = 12

    override fun close(
        plain: ByteArray,
        name: String,
    ): ByteArray? =
        guarded {
            val cipher = Cipher.getInstance(CIPHER)
            cipher.init(Cipher.ENCRYPT_MODE, key() ?: create())
            cipher.updateAAD(name.encodeToByteArray())
            cipher.iv + cipher.doFinal(plain)
        }

    override fun open(
        closed: ByteArray,
        name: String,
    ): ByteArray? =
        guarded {
            val cipher = Cipher.getInstance(CIPHER)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, closed.copyOf(NONCE)))
            cipher.updateAAD(name.encodeToByteArray())
            cipher.doFinal(closed, NONCE, closed.size - NONCE)
        }

    private fun key(): Key? = KeyStore.getInstance(STORE).apply { load(null) }.getKey(ALIAS, null)

    private fun create(): Key {
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        val shape =
            KeyGenParameterSpec
                .Builder(ALIAS, purposes)
                .setKeySize(KEY_BITS)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).run {
            init(shape)
            generateKey()
        }
    }

    /** The key store of a phone can fail in many ways, some of them unchecked. None of them is the player's fault. */
    private fun guarded(work: () -> ByteArray): ByteArray? =
        try {
            work()
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IOException) {
            null
        } catch (_: ProviderException) {
            null
        } catch (_: IllegalStateException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
}
