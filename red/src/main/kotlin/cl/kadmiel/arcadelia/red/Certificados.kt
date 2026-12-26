package cl.kadmiel.arcadelia.red

import java.security.KeyStore
import java.security.cert.CertificateFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Conexiones seguras que confían en los certificados raíz de `pem`.
 *
 * Los Android antiguos ya no reciben certificados nuevos y no reconocen a sitios
 * como GitHub. La comprobación es la misma de siempre; solo cambia la lista.
 */
@OptIn(ExperimentalEncodingApi::class)
fun conexionSegura(pem: String): SSLSocketFactory {
    val lector = CertificateFactory.getInstance("X.509")
    val almacen = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null, null) }
    pem.split("-----BEGIN CERTIFICATE-----").drop(1).forEachIndexed { i, bloque ->
        val datos = Base64.Mime.decode(bloque.substringBefore("-----END"))
        // Uno que este equipo no entienda no impide usar los demás.
        runCatching { almacen.setCertificateEntry("raiz$i", lector.generateCertificate(datos.inputStream())) }
    }
    val confianza = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(almacen) }
    return SSLContext.getInstance("TLS").apply { init(null, confianza.trustManagers, null) }.socketFactory
}
