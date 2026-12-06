// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.adb

import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import sun.security.x509.X509CertInfo

/**
 * libadb connection manager with a key pair that survives app restarts, so a device is paired once and
 * stays trusted. The key lives in the app's private storage (filesDir/adb).
 * Creating the first key takes about a second: construct this off the main thread.
 */
internal class SpectraAdbManager(dir: File) : AbsAdbConnectionManager() {

    private val pk: PrivateKey
    private val crt: Certificate

    init {
        setApi(Build.VERSION.SDK_INT)
        setHostAddress("127.0.0.1")

        val keyFile = File(dir, "key.pk8")
        val certFile = File(dir, "cert.der")
        var loadedKey: PrivateKey? = null
        var loadedCert: Certificate? = null
        runCatching {
            if (keyFile.exists() && certFile.exists()) {
                loadedKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
                loadedCert = CertificateFactory.getInstance("X.509")
                    .generateCertificate(ByteArrayInputStream(certFile.readBytes()))
            }
        }
        if (loadedKey == null || loadedCert == null) {
            val generated = generate()
            loadedKey = generated.first
            loadedCert = generated.second
            runCatching {
                keyFile.writeBytes(generated.first.encoded)
                certFile.writeBytes(generated.second.encoded)
            }
        }
        pk = loadedKey!!
        crt = loadedCert!!
    }

    override fun getPrivateKey(): PrivateKey = pk

    override fun getCertificate(): Certificate = crt

    override fun getDeviceName(): String = "Spectra"

    private fun generate(): Pair<PrivateKey, Certificate> {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048, SecureRandom.getInstance("SHA1PRNG"))
        val pair = generator.generateKeyPair()
        val publicKey = pair.public
        val privateKey = pair.private

        val now = System.currentTimeMillis()
        val notBefore = Date(now)
        val notAfter = Date(now + TEN_YEARS_MS)

        // Build X.509 v3 TBSCertificate in DER without sun.security.x509 (blocked by JDK module encapsulation).
        // OID 1.2.840.113549.1.1.13 = sha512WithRSAEncryption
        val sigAlgId = derSeq(
            byteArrayOf(0x06, 0x09, 0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0D) +
                byteArrayOf(0x05, 0x00),
        )
        // CN=Spectra
        val cnBytes = "Spectra".toByteArray(Charsets.UTF_8)
        val name = derSeq(
            derSet(
                derSeq(
                    byteArrayOf(0x06, 0x03, 0x55, 0x04, 0x03) +
                        derTag(0x0C, cnBytes),
                ),
            ),
        )
        val serial = BigInteger(63, SecureRandom()).abs().let { if (it == BigInteger.ZERO) BigInteger.ONE else it }
        val tbs = derSeq(
            derTag(0xA0, byteArrayOf(0x02, 0x01, 0x02)) + // version v3
                derTag(0x02, serial.toByteArray()) +
                sigAlgId +
                name + // issuer
                derSeq(derUtcTime(notBefore) + derUtcTime(notAfter)) +
                name + // subject
                publicKey.encoded, // subjectPublicKeyInfo
        )
        val sig = Signature.getInstance("SHA512withRSA").apply {
            initSign(privateKey)
            update(tbs)
        }.sign()
        val certDer = derSeq(tbs + sigAlgId + derTag(0x03, byteArrayOf(0x00) + sig))
        val cert = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(certDer))
        return privateKey to cert
    }

    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val len = content.size
        when {
            len < 128 -> out.write(len)
            len < 256 -> {
                out.write(0x81)
                out.write(len)
            }
            else -> {
                out.write(0x82)
                out.write(len shr 8)
                out.write(len and 0xFF)
            }
        }
        out.write(content)
        return out.toByteArray()
    }

    private fun derSeq(content: ByteArray): ByteArray = derTag(0x30, content)

    private fun derSet(content: ByteArray): ByteArray = derTag(0x31, content)

    private fun derUtcTime(date: Date): ByteArray {
        val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return derTag(0x17, fmt.format(date).toByteArray(Charsets.US_ASCII))
    }

    private companion object {
        const val TEN_YEARS_MS = 10L * 365 * 24 * 60 * 60 * 1000
    }
}
