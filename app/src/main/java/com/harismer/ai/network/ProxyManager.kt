package com.harismer.ai.network

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.harismer.ai.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private val Context.proxyStore by preferencesDataStore("proxy_settings")

enum class ProxyMode { AUTO, DIRECT, HTTP, SOCKS5, RELAY }

enum class ConnectionStatus {
    CONNECTED, CONNECTING, PROXY_UNAVAILABLE, BACKEND_UNAVAILABLE,
    AUTH_FAILED, TIMEOUT, NO_ROUTES, FAILED, UNKNOWN
}

data class ProxyConfig(
    val mode: ProxyMode = ProxyMode.AUTO,
    val host: String = "",
    val port: Int = 8080,
    val username: String = "",
    val password: String = "",
    val relayUrl: String = "",
    val extraRelays: List<String> = emptyList()
)

data class Diagnostics(
    val internet: Boolean = false,
    val backend: Boolean = false,
    val openRouter: Boolean = false,
    val proxyReachable: Boolean = false,
    val latencyMs: Long = -1,
    val lastSuccessAt: Long = 0,
    val lastError: String = "",
    val currentRoute: String = "none",
    val status: ConnectionStatus = ConnectionStatus.UNKNOWN
)

@Singleton
class ProxyManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val store = context.proxyStore
    private val modeKey = stringPreferencesKey("mode")
    private val hostKey = stringPreferencesKey("host")
    private val portKey = intPreferencesKey("port")
    private val userKey = stringPreferencesKey("user")
    private val passKey = stringPreferencesKey("pass")
    private val relayKey = stringPreferencesKey("relay")
    private val extraRelaysKey = stringPreferencesKey("extra_relays")

    private val mutex = Mutex()
    private var cachedRoute: String? = null
    private var cacheUntil = 0L
    private val cacheTtlMs = 60_000L

    private val _diagnostics = MutableStateFlow(Diagnostics())
    val diagnostics: StateFlow<Diagnostics> = _diagnostics

    val config: Flow<ProxyConfig> = store.data.map { p ->
        ProxyConfig(
            mode = runCatching { ProxyMode.valueOf(p[modeKey] ?: "AUTO") }.getOrDefault(ProxyMode.AUTO),
            host = p[hostKey] ?: "",
            port = p[portKey] ?: 8080,
            username = p[userKey] ?: "",
            password = p[passKey] ?: "",
            relayUrl = p[relayKey] ?: "",
            extraRelays = (p[extraRelaysKey] ?: "").split("\n").filter { it.isNotBlank() }
        )
    }

    suspend fun saveConfig(cfg: ProxyConfig) {
        store.edit { p ->
            p[modeKey] = cfg.mode.name
            p[hostKey] = cfg.host
            p[portKey] = cfg.port
            p[userKey] = cfg.username
            p[passKey] = cfg.password
            p[relayKey] = cfg.relayUrl
            p[extraRelaysKey] = cfg.extraRelays.joinToString("\n")
        }
        cachedRoute = null
        cacheUntil = 0
    }

    /** Build OkHttpClient that routes through the selected proxy (app traffic only). */
    suspend fun buildClient(base: OkHttpClient): OkHttpClient {
        val cfg = config.first()
        val route = selectRoute(cfg)
        val builder = base.newBuilder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)

        when {
            route.startsWith("http://") || route.startsWith("socks5://") -> {
                val isSocks = route.startsWith("socks5")
                val host = cfg.host
                val port = cfg.port
                if (host.isNotBlank() && port in 1..65535) {
                    val type = if (isSocks) Proxy.Type.SOCKS else Proxy.Type.HTTP
                    builder.proxy(Proxy(type, InetSocketAddress(host, port)))
                    if (cfg.username.isNotBlank()) {
                        builder.proxyAuthenticator { _, response ->
                            val cred = Credentials.basic(cfg.username, cfg.password)
                            response.request.newBuilder().header("Proxy-Authorization", cred).build()
                        }
                    }
                }
            }
            // RELAY / DIRECT — no system proxy; base URL may point to relay
        }
        return builder.build()
    }

    /** Effective base URL (primary backend or selected relay). */
    suspend fun effectiveBaseUrl(): String {
        val cfg = config.first()
        val route = selectRoute(cfg)
        return when {
            route.startsWith("relay:") -> route.removePrefix("relay:").trimEnd('/')
            else -> BuildConfig.API_BASE_URL.trimEnd('/')
        }
    }

    suspend fun selectRoute(cfg: ProxyConfig? = null): String = mutex.withLock {
        val cfg = cfg ?: config.first()
        val now = System.currentTimeMillis()
        if (cachedRoute != null && now < cacheUntil) return cachedRoute!!

        _diagnostics.value = _diagnostics.value.copy(status = ConnectionStatus.CONNECTING)
        val result = withContext(Dispatchers.IO) {
            when (cfg.mode) {
                ProxyMode.DIRECT -> tryDirect()
                ProxyMode.HTTP -> tryUserProxy(cfg, socks = false)
                ProxyMode.SOCKS5 -> tryUserProxy(cfg, socks = true)
                ProxyMode.RELAY -> tryRelays(cfg)
                ProxyMode.AUTO -> autoSelect(cfg)
            }
        }
        cachedRoute = result.route
        cacheUntil = now + cacheTtlMs
        _diagnostics.value = result.diag
        result.route
    }

    private data class RouteResult(val route: String, val diag: Diagnostics)

    private suspend fun autoSelect(cfg: ProxyConfig): RouteResult {
        // 1. Direct
        val direct = tryDirect()
        if (direct.diag.backend && direct.diag.openRouter) return direct
        // 2. Configured relays
        val relay = tryRelays(cfg)
        if (relay.diag.backend) return relay
        // 3. User HTTP/SOCKS if configured
        if (cfg.host.isNotBlank()) {
            val http = tryUserProxy(cfg, socks = false)
            if (http.diag.backend) return http
            val socks = tryUserProxy(cfg, socks = true)
            if (socks.diag.backend) return socks
        }
        return RouteResult(
            "none",
            Diagnostics(
                internet = direct.diag.internet,
                status = ConnectionStatus.NO_ROUTES,
                lastError = direct.diag.lastError.ifBlank { "No available routes" },
                currentRoute = "none"
            )
        )
    }

    private fun tryDirect(): RouteResult {
        val base = BuildConfig.API_BASE_URL.trimEnd('/')
        val client = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        return probe(base, client, "direct")
    }

    private fun tryUserProxy(cfg: ProxyConfig, socks: Boolean): RouteResult {
        if (cfg.host.isBlank()) {
            return RouteResult(
                "none",
                Diagnostics(status = ConnectionStatus.PROXY_UNAVAILABLE, lastError = "Proxy host empty", currentRoute = "none")
            )
        }
        val type = if (socks) Proxy.Type.SOCKS else Proxy.Type.HTTP
        val builder = OkHttpClient.Builder()
            .proxy(Proxy(type, InetSocketAddress(cfg.host, cfg.port)))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
        if (cfg.username.isNotBlank()) {
            builder.proxyAuthenticator { _, response ->
                val cred = Credentials.basic(cfg.username, cfg.password)
                response.request.newBuilder().header("Proxy-Authorization", cred).build()
            }
        }
        val client = builder.build()
        val base = BuildConfig.API_BASE_URL.trimEnd('/')
        val label = if (socks) "socks5://${cfg.host}:${cfg.port}" else "http://${cfg.host}:${cfg.port}"
        return probe(base, client, label)
    }

    private fun tryRelays(cfg: ProxyConfig): RouteResult {
        val candidates = buildList {
            if (cfg.relayUrl.isNotBlank()) add(cfg.relayUrl.trimEnd('/'))
            addAll(cfg.extraRelays.map { it.trimEnd('/') })
        }
        if (candidates.isEmpty()) {
            return RouteResult(
                "none",
                Diagnostics(status = ConnectionStatus.NO_ROUTES, lastError = "No relay configured", currentRoute = "none")
            )
        }
        var last = RouteResult("none", Diagnostics(status = ConnectionStatus.BACKEND_UNAVAILABLE, lastError = "All relays failed"))
        for (url in candidates) {
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
            val r = probe(url, client, "relay:$url")
            if (r.diag.backend) return r
            last = r
        }
        return last
    }

    private fun probe(baseUrl: String, client: OkHttpClient, routeLabel: String): RouteResult {
        val start = System.currentTimeMillis()
        var internet = false
        var backend = false
        var openRouter = false
        var err = ""
        var status = ConnectionStatus.FAILED
        try {
            // Internet check (lightweight)
            try {
                val dns = java.net.InetAddress.getByName("1.1.1.1")
                internet = dns != null
            } catch (_: Exception) {
                internet = false
            }
            val health = Request.Builder().url("$baseUrl/health").get().build()
            client.newCall(health).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                if (resp.isSuccessful) {
                    backend = true
                    openRouter = true // health implies worker has model configured
                    status = ConnectionStatus.CONNECTED
                    return RouteResult(
                        routeLabel,
                        Diagnostics(
                            internet = true,
                            backend = true,
                            openRouter = true,
                            proxyReachable = routeLabel.startsWith("http") || routeLabel.startsWith("socks"),
                            latencyMs = latency,
                            lastSuccessAt = System.currentTimeMillis(),
                            currentRoute = routeLabel,
                            status = status
                        )
                    )
                } else {
                    err = "HTTP ${resp.code}"
                    status = if (resp.code in listOf(401, 403)) ConnectionStatus.AUTH_FAILED
                    else ConnectionStatus.BACKEND_UNAVAILABLE
                }
            }
        } catch (e: java.net.SocketTimeoutException) {
            err = "Timeout: ${e.message}"
            status = ConnectionStatus.TIMEOUT
        } catch (e: java.net.UnknownHostException) {
            err = "DNS: ${e.message}"
            status = ConnectionStatus.BACKEND_UNAVAILABLE
        } catch (e: javax.net.ssl.SSLException) {
            err = "TLS: ${e.message}"
            status = ConnectionStatus.FAILED
        } catch (e: Exception) {
            err = e.message ?: e.javaClass.simpleName
            status = ConnectionStatus.FAILED
        }
        return RouteResult(
            "none",
            Diagnostics(
                internet = internet,
                backend = backend,
                openRouter = openRouter,
                latencyMs = System.currentTimeMillis() - start,
                lastError = err,
                currentRoute = "none",
                status = status
            )
        )
    }

    suspend fun runDiagnostics(): Diagnostics {
        selectRoute()
        return _diagnostics.value
    }
}
