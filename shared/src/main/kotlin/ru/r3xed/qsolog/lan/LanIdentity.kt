package ru.r3xed.qsolog.lan

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.Socket
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509ExtendedTrustManager

/**
 * This device's key for the Wi-Fi sync: an elliptic-curve pair (P-256) and a certificate it signed itself, made once
 * and kept on the device. The other device remembers the certificate's [fingerprint] when the two are paired, so only
 * the holder of the private key is let in. No certificate authority, no internet.
 */
class LanIdentity private constructor(private val key: PrivateKey, private val cert: X509Certificate) {
    val fingerprint: String = fingerprint(cert)

    fun encode(): Map<String, String> = mapOf("key" to b64(key.encoded), "cert" to b64(cert.encoded))

    /**
     * TLS with this device's certificate. Any certificate passes the handshake, which proves that the other side holds
     * its key; whether that key is a paired one is decided right after it, by the fingerprint (see [LanLink]).
     */
    private val context: SSLContext by lazy {
        SSLContext.getInstance("TLS").apply { init(arrayOf(Keys()), arrayOf(AnyCertificate), SecureRandom()) }
    }

    /** Puts TLS over a connected socket and shakes hands. Blocking; the socket's own timeout applies. */
    fun secure(s: Socket, client: Boolean): SSLSocket {
        val t = context.socketFactory.createSocket(s, s.inetAddress.hostAddress, s.port, true) as SSLSocket
        t.useClientMode = client
        if (!client) t.needClientAuth = true
        t.enabledProtocols = t.supportedProtocols.filter { it == "TLSv1.3" || it == "TLSv1.2" }.toTypedArray()
        t.startHandshake()
        return t
    }

    private inner class Keys : X509ExtendedKeyManager() {
        private val alias = "qso-log"
        override fun getClientAliases(t: String?, i: Array<out Principal>?) = arrayOf(alias)
        override fun getServerAliases(t: String?, i: Array<out Principal>?) = arrayOf(alias)
        override fun chooseClientAlias(t: Array<out String>?, i: Array<out Principal>?, s: Socket?) = alias
        override fun chooseEngineClientAlias(t: Array<out String>?, i: Array<out Principal>?, e: SSLEngine?) = alias
        // The key is an EC one: for an RSA cipher there is nothing to offer.
        override fun chooseServerAlias(t: String?, i: Array<out Principal>?, s: Socket?) = alias.takeIf { t == null || t.startsWith("EC") }
        override fun chooseEngineServerAlias(t: String?, i: Array<out Principal>?, e: SSLEngine?) = chooseServerAlias(t, i, null)
        override fun getCertificateChain(a: String?) = arrayOf(cert)
        override fun getPrivateKey(a: String?) = key
    }

    private object AnyCertificate : X509ExtendedTrustManager() {
        private fun check(c: Array<out X509Certificate>?) { if (c.isNullOrEmpty()) throw java.security.cert.CertificateException("no certificate") }
        override fun checkClientTrusted(c: Array<out X509Certificate>?, t: String?) = check(c)
        override fun checkServerTrusted(c: Array<out X509Certificate>?, t: String?) = check(c)
        override fun checkClientTrusted(c: Array<out X509Certificate>?, t: String?, s: Socket?) = check(c)
        override fun checkServerTrusted(c: Array<out X509Certificate>?, t: String?, s: Socket?) = check(c)
        override fun checkClientTrusted(c: Array<out X509Certificate>?, t: String?, e: SSLEngine?) = check(c)
        override fun checkServerTrusted(c: Array<out X509Certificate>?, t: String?, e: SSLEngine?) = check(c)
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    companion object {
        fun create(): LanIdentity {
            val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1"), SecureRandom()) }.generateKeyPair()
            return LanIdentity(pair.private, parse(selfSigned(pair.private, pair.public.encoded)))
        }

        fun decode(m: Map<*, *>?): LanIdentity? = runCatching {
            val key = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(unb64(m!!["key"].toString())))
            LanIdentity(key, parse(unb64(m["cert"].toString())))
        }.getOrNull()

        fun fingerprint(c: java.security.cert.Certificate): String = hex(MessageDigest.getInstance("SHA-256").digest(c.encoded))

        private fun parse(der: ByteArray) = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(der)) as X509Certificate
        private fun b64(b: ByteArray) = Base64.getEncoder().encodeToString(b)
        private fun unb64(s: String) = Base64.getDecoder().decode(s)
        internal fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

        // ---------- the certificate, by hand: neither Java nor Android has a public way to make one ----------

        private fun der(tag: Int, vararg parts: ByteArray): ByteArray {
            val n = parts.sumOf { it.size }
            val out = ByteArrayOutputStream()
            out.write(tag)
            when {
                n < 0x80 -> out.write(n)
                n < 0x100 -> { out.write(0x81); out.write(n) }
                else -> { out.write(0x82); out.write(n shr 8); out.write(n and 0xFF) }
            }
            parts.forEach { out.write(it) }
            return out.toByteArray()
        }

        private fun selfSigned(key: PrivateKey, publicKey: ByteArray): ByteArray {
            val seq = 0x30
            // ecdsa-with-SHA256
            val alg = der(seq, der(0x06, byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x04, 0x03, 0x02)))
            val name = der(seq, der(0x31, der(seq, der(0x06, byteArrayOf(0x55, 0x04, 0x03)), der(0x0C, "QSO-LOG".toByteArray()))))
            val serial = ByteArray(12).also(SecureRandom()::nextBytes).also { it[0] = ((it[0].toInt() and 0x3F) or 0x40).toByte() }
            val validity = der(seq, der(0x17, "200101000000Z".toByteArray()), der(0x17, "491231235959Z".toByteArray()))
            val tbs = der(seq, der(0xA0, der(0x02, byteArrayOf(2))), der(0x02, serial), alg, name, validity, name, publicKey)
            val sign = Signature.getInstance("SHA256withECDSA").apply { initSign(key); update(tbs) }.sign()
            return der(seq, tbs, alg, der(0x03, byteArrayOf(0), sign))
        }
    }
}
