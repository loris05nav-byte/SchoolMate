package com.moneole.hub.data.remote.pronote

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.RSAPublicKeySpec
import java.util.zip.Deflater
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Chiffrement utilisé par le client web Pronote (même principe que pronotepy) :
 * AES-CBC avec clé = MD5(...) et IV = MD5(IV temporaire), RSA PKCS#1 v1.5 pour l'IV en HTTP.
 */
class PronoteCrypto {
    var iv: ByteArray = ByteArray(16)
    val ivTemp: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }
    var key: ByteArray = md5(ByteArray(0))

    fun encrypt(data: ByteArray, key: ByteArray = this.key, iv: ByteArray = this.iv): ByteArray {
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return c.doFinal(data)
    }

    fun decrypt(data: ByteArray, key: ByteArray = this.key, iv: ByteArray = this.iv): ByteArray {
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return c.doFinal(data)
    }

    fun useTempIv() {
        iv = md5(ivTemp)
    }

    companion object {
        fun md5(data: ByteArray): ByteArray = MessageDigest.getInstance("MD5").digest(data)

        fun sha256Hex(data: String): String =
            MessageDigest.getInstance("SHA-256").digest(data.toByteArray(Charsets.UTF_8)).toHex().uppercase()

        fun rsaEncrypt(data: ByteArray, modulusHex: String, exponentHex: String): ByteArray {
            val spec = RSAPublicKeySpec(BigInteger(modulusHex, 16), BigInteger(exponentHex, 16))
            val pub = KeyFactory.getInstance("RSA").generatePublic(spec)
            val c = Cipher.getInstance("RSA/ECB/PKCS1Padding")
            c.init(Cipher.ENCRYPT_MODE, pub)
            return c.doFinal(data)
        }

        fun deflateRaw(data: ByteArray): ByteArray {
            val d = Deflater(6, true)
            d.setInput(data)
            d.finish()
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!d.finished()) out.write(buf, 0, d.deflate(buf))
            d.end()
            return out.toByteArray()
        }

        fun inflateRaw(data: ByteArray): ByteArray {
            val inf = Inflater(true)
            inf.setInput(data)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inf.finished()) {
                val n = inf.inflate(buf)
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
                out.write(buf, 0, n)
            }
            inf.end()
            return out.toByteArray()
        }
    }
}

fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

fun String.hexToBytes(): ByteArray {
    val clean = trim()
    require(clean.length % 2 == 0) { "hex invalide" }
    return ByteArray(clean.length / 2) { i -> clean.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
}
