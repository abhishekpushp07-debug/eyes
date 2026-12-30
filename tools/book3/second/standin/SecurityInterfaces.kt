package java.security.interfaces

import java.security.PublicKey
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint

interface ECPublicKey : PublicKey {
    val w: ECPoint
    val params: ECParameterSpec
}
