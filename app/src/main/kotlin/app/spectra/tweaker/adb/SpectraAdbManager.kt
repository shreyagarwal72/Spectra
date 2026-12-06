// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.adb

import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import java.io.ByteArrayInputStream
import java.io.File
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.Random
import sun.security.x509.AlgorithmId
import sun.security.x509.CertificateAlgorithmId
import sun.security.x509.CertificateExtensions
import sun.security.x509.CertificateIssuerName
import sun.security.x509.CertificateSerialNumber
import sun.security.x509.CertificateSubjectName
import sun.security.x509.CertificateValidity
import sun.security.x509.CertificateVersion
import sun.security.x509.CertificateX509Key
import sun.security.x509.KeyIdentifier
import sun.security.x509.PrivateKeyUsageExtension
import sun.security.x509.SubjectKeyIdentifierExtension
import sun.security.x509.X500Name
import sun.security.x509.X509CertImpl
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

        val algorithm = "SHA512withRSA"
        val notBefore = Date()
        val notAfter = Date(System.currentTimeMillis() + TEN_YEARS_MS)
        val extensions = CertificateExtensions()
        extensions.set(
            "SubjectKeyIdentifier",
            SubjectKeyIdentifierExtension(KeyIdentifier(publicKey).identifier),
        )
        val name = X500Name("CN=Spectra")
        extensions.set("PrivateKeyUsage", PrivateKeyUsageExtension(notBefore, notAfter))
        val info = X509CertInfo()
        info.set("version", CertificateVersion(2))
        info.set("serialNumber", CertificateSerialNumber(Random().nextInt() and Int.MAX_VALUE))
        info.set("algorithmID", CertificateAlgorithmId(AlgorithmId.get(algorithm)))
        info.set("subject", CertificateSubjectName(name))
        info.set("key", CertificateX509Key(publicKey))
        info.set("validity", CertificateValidity(notBefore, notAfter))
        info.set("issuer", CertificateIssuerName(name))
        info.set("extensions", extensions)
        val cert = X509CertImpl(info)
        cert.sign(privateKey, algorithm)
        return privateKey to cert
    }

    private companion object {
        const val TEN_YEARS_MS = 10L * 365 * 24 * 60 * 60 * 1000
    }
}
