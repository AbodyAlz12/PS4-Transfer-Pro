package com.abody.ps4transfer

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URL
import java.net.UnknownHostException
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.HostnameVerifier
import java.net.Socket

/**
 * Opens HTTP(S) resources with normal Android DNS first, then retries unresolved
 * HTTPS hosts through DNS-over-HTTPS while preserving the original TLS SNI/host.
 * Redirects are followed manually so every redirected host gets the same fallback.
 */
object DnsFallbackHttp {
    private data class Resolver(val ip: String, val host: String, val path: String)

    private val resolvers = listOf(
        Resolver("1.1.1.1", "cloudflare-dns.com", "/dns-query"),
        Resolver("8.8.8.8", "dns.google", "/resolve")
    )
    private val addressCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<String>>>()

    fun open(
        url: URL,
        method: String,
        headers: Map<String, String>,
        connectTimeoutMs: Int = 15000,
        readTimeoutMs: Int = 60000
    ): HttpURLConnection {
        var current = url
        var currentMethod = method.uppercase()
        for (redirect in 0..5) {
            val connection = openSingle(current, currentMethod, headers, connectTimeoutMs, readTimeoutMs)
            val code = connection.responseCode
            if (code in REDIRECT_CODES) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) throw IOException("خادم التنزيل أعاد تحويلاً بلا عنوان.")
                current = URL(current, location)
                if (code == HttpURLConnection.HTTP_SEE_OTHER && currentMethod != "HEAD") currentMethod = "GET"
                continue
            }
            return connection
        }
        throw IOException("تجاوز رابط التنزيل عدد التحويلات المسموح به.")
    }

    private fun openSingle(
        url: URL,
        method: String,
        headers: Map<String, String>,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpURLConnection {
        val normal = url.openConnection() as HttpURLConnection
        configure(normal, method, headers, connectTimeoutMs, readTimeoutMs)
        try {
            normal.responseCode
            return normal
        } catch (error: Exception) {
            normal.disconnect()
            if (!hasUnknownHost(error)) throw error
            return openPinned(url, method, headers, connectTimeoutMs, readTimeoutMs, error)
        }
    }

    private fun openPinned(
        url: URL,
        method: String,
        headers: Map<String, String>,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        originalError: Throwable
    ): HttpURLConnection {
        val addresses = resolveARecords(url.host)
        var lastError: Throwable = originalError
        for (address in addresses) {
            val port = if (url.port >= 0) url.port else url.defaultPort
            val pinnedUrl = URL(url.protocol, address, port, url.file)
            val connection = pinnedUrl.openConnection() as HttpURLConnection
            if (connection is HttpsURLConnection) {
                val factory = PinnedSniSocketFactory(address, url.host, port)
                connection.sslSocketFactory = factory
                connection.hostnameVerifier = HostnameVerifier { _, session ->
                    HttpsURLConnection.getDefaultHostnameVerifier().verify(url.host, session)
                }
            }
            val hostHeader = if (url.port >= 0 && url.port != url.defaultPort) "${url.host}:${url.port}" else url.host
            configure(connection, method, headers + ("Host" to hostHeader), connectTimeoutMs, readTimeoutMs)
            try {
                connection.responseCode
                return connection
            } catch (error: Exception) {
                connection.disconnect()
                lastError = error
            }
        }
        throw UnknownHostException(
            "تعذر حل اسم الخادم ${url.host} عبر DNS الهاتف أو DNS الاحتياطي."
        ).apply { initCause(lastError) }
    }

    private fun resolveARecords(host: String): List<String> {
        val cached = addressCache[host]
        if (cached != null && cached.first > System.currentTimeMillis()) return cached.second
        var lastError: Throwable? = null
        for (resolver in resolvers) {
            var connection: HttpsURLConnection? = null
            try {
                val query = resolver.path + "?name=" + URLEncoder.encode(host, "UTF-8") + "&type=A"
                val url = URL("https://${resolver.ip}$query")
                connection = url.openConnection() as HttpsURLConnection
                connection.sslSocketFactory = PinnedSniSocketFactory(resolver.ip, resolver.host, 443)
                connection.hostnameVerifier = HostnameVerifier { _, session ->
                    HttpsURLConnection.getDefaultHostnameVerifier().verify(resolver.host, session)
                }
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("Host", resolver.host)
                connection.setRequestProperty("Accept", "application/dns-json")
                val code = connection.responseCode
                if (code !in 200..299) throw IOException("DNS-over-HTTPS returned HTTP $code")
                val json = connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
                val answers = json.optJSONArray("Answer") ?: continue
                val result = mutableListOf<String>()
                for (index in 0 until answers.length()) {
                    val answer = answers.optJSONObject(index) ?: continue
                    if (answer.optInt("type") != 1) continue
                    val ip = answer.optString("data").trim()
                    if (ip.matches(Regex("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}")) && ip !in result) result.add(ip)
                }
                if (result.isNotEmpty()) {
                    addressCache[host] = System.currentTimeMillis() + 5L * 60L * 1000L to result
                    return result
                }
            } catch (error: Exception) {
                lastError = error
            } finally {
                connection?.disconnect()
            }
        }
        throw UnknownHostException("تعذر الحصول على عنوان IP لخادم التنزيل عبر DNS الاحتياطي.")
            .apply { lastError?.let(::initCause) }
    }

    private fun configure(
        connection: HttpURLConnection,
        method: String,
        headers: Map<String, String>,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ) {
        connection.connectTimeout = connectTimeoutMs
        connection.readTimeout = readTimeoutMs
        connection.instanceFollowRedirects = false
        connection.requestMethod = method
        connection.useCaches = false
        headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
    }

    private fun hasUnknownHost(error: Throwable): Boolean {
        var current: Throwable? = error
        repeat(12) {
            if (current is UnknownHostException) return true
            current = current?.cause
        }
        return false
    }

    private class PinnedSniSocketFactory(
        private val connectIp: String,
        private val tlsHost: String,
        private val tlsPort: Int
    ) : SSLSocketFactory() {
        private val delegate = HttpsURLConnection.getDefaultSSLSocketFactory()

        override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
        override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

        override fun createSocket(): Socket {
            val ssl = delegate.createSocket() as SSLSocket
            val parameters = ssl.sslParameters
            parameters.serverNames = listOf(SNIHostName(tlsHost))
            ssl.sslParameters = parameters
            return ssl
        }

        override fun createSocket(s: Socket, host: String, port: Int, autoClose: Boolean): Socket =
            secure(delegate.createSocket(s, tlsHost, port, autoClose))

        override fun createSocket(host: String, port: Int): Socket = connectPinned(port)
        override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
            connectPinned(port, localHost, localPort)
        override fun createSocket(host: InetAddress, port: Int): Socket = connectPinned(port)
        override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
            connectPinned(port, localAddress, localPort)

        private fun connectPinned(port: Int, localAddress: InetAddress? = null, localPort: Int = 0): Socket {
            val raw = Socket()
            try {
                if (localAddress != null) raw.bind(InetSocketAddress(localAddress, localPort))
                raw.connect(InetSocketAddress(InetAddress.getByName(connectIp), port), 15000)
                return secure(delegate.createSocket(raw, tlsHost, port, true))
            } catch (error: Exception) {
                try { raw.close() } catch (_: Exception) {}
                throw error
            }
        }

        private fun secure(socket: Socket): Socket {
            val ssl = socket as SSLSocket
            val parameters: SSLParameters = ssl.sslParameters
            parameters.serverNames = listOf(SNIHostName(tlsHost))
            parameters.endpointIdentificationAlgorithm = "HTTPS"
            ssl.sslParameters = parameters
            return ssl
        }
    }

    private val REDIRECT_CODES = setOf(
        HttpURLConnection.HTTP_MOVED_PERM,
        HttpURLConnection.HTTP_MOVED_TEMP,
        HttpURLConnection.HTTP_SEE_OTHER,
        307,
        308
    )
}
