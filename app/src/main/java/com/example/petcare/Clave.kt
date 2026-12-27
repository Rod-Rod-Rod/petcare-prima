package com.example.petcare

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** La contraseña nunca se guarda: solo un resumen con sal, como "vueltas:sal:resumen". */
object Clave {
    private const val VUELTAS = 120_000

    fun resumir(clave: String): String {
        val sal = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val b64 = Base64.getEncoder()
        return "$VUELTAS:${b64.encodeToString(sal)}:${b64.encodeToString(calcular(clave, sal, VUELTAS))}"
    }

    fun coincide(clave: String, guardada: String): Boolean {
        val partes = guardada.split(":")
        if (partes.size != 3) return false
        val b64 = Base64.getDecoder()
        return MessageDigest.isEqual(calcular(clave, b64.decode(partes[1]), partes[0].toInt()), b64.decode(partes[2]))
    }

    private fun calcular(clave: String, sal: ByteArray, vueltas: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(clave.toCharArray(), sal, vueltas, 256)).encoded
}
