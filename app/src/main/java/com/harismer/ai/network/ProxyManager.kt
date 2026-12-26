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

enum class ProxyMode { AUTO, DIRECT, HTTP, SOCKS5, RELAY, OPENROUTER_DIRECT }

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
    val extraRelays: List<String> = emptyList(),
    /** OpenRouter API key stored only on device (never in APK source). */
    val openRouterApiKey: String = "",
    val openRouterModel: String = "openrouter/free",
    val backendUrl: String = BuildConfig.API_BASE_URL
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
    private val orKeyKey = stringPreferencesKey("or_key")
    private val orModelKey = stringPreferencesKey("or_model")
    private val backendUrlKey = stringPreferencesKey("backend_url")

    private val mutex = Mutex()
    private var cachedRoute: String? = null
    private var cacheUntil = 0L
    private val cacheTtlMs = 45_000L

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
            extraRelays = (p[extraRelaysKey] ?: "").split("\n").filter { it.isNotBlank() },
            openRouterApiKey = p[orKeyKey] ?: "",
            openRouterModel = p[orModelKey] ?: "openrouter/free",
            backendUrl = p[backendUrlKey] ?: BuildConfig.API_BASE_URL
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
            p[orKeyKey] = cfg.openRouterApiKey
            p[orModelKey] = cfg.openRouterModel
            p[backendUrlKey] = cfg.backendUrl
        }
        cachedRoute = null
        cacheUntil = 0
    }

    suspend fun buildClient(base: OkHttpClient): OkHttpClient {
        val cfg = config.first()
        selectRoute(cfg)
        val builder = base.newBuilder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
        when (cfg.mode) {
            ProxyMode.HTTP, ProxyMode.SOCKS5 -> {
                if (cfg.host.isNotBlank() && cfg.port in 1..65535) {
                    val type = if (cfg.mode == ProxyMode.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
                    builder.proxy(Proxy(type, InetSocketAddress(cfg.host, cfg.port)))
                    if (cfg.username.isNotBlank()) {
                        builder.proxyAuthenticator { _, response ->
                            val cred = Credentials.basic(cfg.username, cfg.password)
                            response.request.newBuilder().header("Proxy-Authorization", cred).build()
                        }
                    }
                }
            }
            ProxyMode.AUTO -> {
                val route = cachedRoute ?: ""
                if (route.startsWith("http://") || route.startsWith("socks5://")) {
                    val type = if (route.startsWith("socks")) Proxy.Type.SOCKS else Proxy.Type.HTTP
                    if (cfg.host.isNotBlank()) {
                        builder.proxy(Proxy(type, InetSocketAddress(cfg.host, cfg.port)))
                    }
                }
            }
            else -> {}
        }
        return builder.build()
    }

    /** true = call api.openrouter.ai directly with device-stored key */
    suspend fun useDirectOpenRouter(): Boolean {
        val cfg = config.first()
        if (cfg.mode == ProxyMode.OPENROUTER_DIRECT && cfg.openRouterApiKey.isNotBlank()) return true
        if (cfg.mode == ProxyMode.AUTO) {
            val route = selectRoute(cfg)
            return route == "openrouter-direct"
        }
        return false
    }

    suspend fun openRouterKey(): String = config.first().openRouterApiKey
    suspend fun openRouterModel(): String = config.first().openRouterModel.ifBlank { "openrouter/free" }

    suspend fun effectiveBaseUrl(): String {
        val cfg = config.first()
        if (useDirectOpenRouter()) return "https://openrouter.ai/api"
        val route = selectRoute(cfg)
        return when {
            route.startsWith("relay:") -> route.removePrefix("relay:").trimEnd('/')
            else -> cfg.backendUrl.trimEnd('/')
        }
    }

    suspend fun selectRoute(cfg: ProxyConfig? = null): String = mutex.withLock {
        val c = cfg ?: config.first()
        val now = System.currentTimeMillis()
        if (cachedRoute != null && now < cacheUntil) return cachedRoute!!

        _diagnostics.value = _diagnostics.value.copy(status = ConnectionStatus.CONNECTING)
        val result = withContext(Dispatchers.IO) {
            when (c.mode) {
                ProxyMode.OPENROUTER_DIRECT -> tryOpenRouterDirect(c)
                ProxyMode.DIRECT -> tryBackend(c.backendUrl, "direct")
                ProxyMode.HTTP -> tryUserProxy(c, socks = false)
                ProxyMode.SOCKS5 -> tryUserProxy(c, socks = true)
                ProxyMode.RELAY -> tryRelays(c)
                ProxyMode.AUTO -> autoSelect(c)
            }
        }
        cachedRoute = result.route
        cacheUntil = now + cacheTtlMs
        _diagnostics.value = result.diag
        result.route
    }

    private data class RouteResult(val route: String, val diag: Diagnostics)

    private fun autoSelect(c: ProxyConfig): RouteResult {
        // 1) Direct OpenRouter first when key is present (backend Worker may be undeployed)
        if (c.openRouterApiKey.isNotBlank()) {
            val or = tryOpenRouterDirect(c)
            if (or.diag.openRouter) return or
        }
        // 2) Backend worker if reachable
        val direct = tryBackend(c.backendUrl, "direct")
        if (direct.diag.backend) return direct
        // 3) Relays
        val relay = tryRelays(c)
        if (relay.diag.backend) return relay
        // 4) User proxy
        if (c.host.isNotBlank()) {
            val http = tryUserProxy(c, false)
            if (http.diag.backend || http.diag.openRouter) return http
        }
        return RouteResult(
            "none",
            Diagnostics(
                internet = direct.diag.internet,
                status = ConnectionStatus.NO_ROUTES,
                lastError = "Backend offline. Set OpenRouter API key in Proxy settings (Direct OpenRouter mode).",
                currentRoute = "none"
            )
        )
    }

    private fun tryOpenRouterDirect(c: ProxyConfig): RouteResult {
        if (c.openRouterApiKey.isBlank()) {
            return RouteResult(
                "none",
                Diagnostics(status = ConnectionStatus.AUTH_FAILED, lastError = "OpenRouter API key not set", currentRoute = "none")
            )
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        val start = System.currentTimeMillis()
        return try {
            val req = Request.Builder()
                .url("https://openrouter.ai/api/v1/models")
                .header("Authorization", "Bearer ${c.openRouterApiKey}")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                if (resp.isSuccessful) {
                    RouteResult(
                        "openrouter-direct",
                        Diagnostics(
                            internet = true,
                            backend = false,
                            openRouter = true,
                            latencyMs = latency,
                            lastSuccessAt = System.currentTimeMillis(),
                            currentRoute = "openrouter-direct",
                            status = ConnectionStatus.CONNECTED
                        )
                    )
                } else {
                    RouteResult(
                        "none",
                        Diagnostics(
                            internet = true,
                            status = if (resp.code in listOf(401, 403)) ConnectionStatus.AUTH_FAILED else ConnectionStatus.FAILED,
                            lastError = "OpenRouter HTTP ${resp.code}",
                            latencyMs = latency,
                            currentRoute = "none"
                        )
                    )
                }
            }
        } catch (e: Exception) {
            RouteResult(
                "none",
                Diagnostics(
                    status = ConnectionStatus.FAILED,
                    lastError = e.message ?: "OpenRouter failed",
                    currentRoute = "none"
                )
            )
        }
    }

    private fun tryBackend(baseUrl: String, label: String): RouteResult {
        val base = baseUrl.trimEnd('/')
        if (base.isBlank()) {
            return RouteResult("none", Diagnostics(status = ConnectionStatus.BACKEND_UNAVAILABLE, lastError = "Backend URL empty"))
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
        return probe("$base/health", client, label)
    }

    private fun tryUserProxy(cfg: ProxyConfig, socks: Boolean): RouteResult {
        if (cfg.host.isBlank()) {
            return RouteResult("none", Diagnostics(status = ConnectionStatus.PROXY_UNAVAILABLE, lastError = "Proxy host empty"))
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
        val label = if (socks) "socks5://${cfg.host}:${cfg.port}" else "http://${cfg.host}:${cfg.port}"
        // Prefer OpenRouter direct through proxy if key set
        if (cfg.openRouterApiKey.isNotBlank()) {
            return try {
                val start = System.currentTimeMillis()
                val req = Request.Builder()
                    .url("https://openrouter.ai/api/v1/models")
                    .header("Authorization", "Bearer ${cfg.openRouterApiKey}")
                    .get().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        RouteResult(
                            label,
                            Diagnostics(
                                internet = true, openRouter = true, proxyReachable = true,
                                latencyMs = System.currentTimeMillis() - start,
                                lastSuccessAt = System.currentTimeMillis(),
                                currentRoute = label, status = ConnectionStatus.CONNECTED
                            )
                        )
                    } else probe("${cfg.backendUrl.trimEnd('/')}/health", client, label)
                }
            } catch (_: Exception) {
                probe("${cfg.backendUrl.trimEnd('/')}/health", client, label)
            }
        }
        return probe("${cfg.backendUrl.trimEnd('/')}/health", client, label)
    }

    private fun tryRelays(cfg: ProxyConfig): RouteResult {
        val candidates = buildList {
            if (cfg.relayUrl.isNotBlank()) add(cfg.relayUrl.trimEnd('/'))
            addAll(cfg.extraRelays.map { it.trimEnd('/') })
        }
        if (candidates.isEmpty()) {
            return RouteResult("none", Diagnostics(status = ConnectionStatus.NO_ROUTES, lastError = "No relay configured"))
        }
        var last = RouteResult("none", Diagnostics(status = ConnectionStatus.BACKEND_UNAVAILABLE, lastError = "All relays failed"))
        for (url in candidates) {
            val client = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).build()
            val r = probe("$url/health", client, "relay:$url")
            if (r.diag.backend) return r
            last = r
        }
        return last
    }

    private fun probe(url: String, client: OkHttpClient, routeLabel: String): RouteResult {
        val start = System.currentTimeMillis()
        var internet = false
        try {
            try { internet = java.net.InetAddress.getByName("1.1.1.1") != null } catch (_: Exception) {}
            val health = Request.Builder().url(url).get().build()
            client.newCall(health).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                if (resp.isSuccessful) {
                    return RouteResult(
                        routeLabel,
                        Diagnostics(
                            internet = true, backend = true, openRouter = true,
                            proxyReachable = routeLabel.startsWith("http") || routeLabel.startsWith("socks"),
                            latencyMs = latency, lastSuccessAt = System.currentTimeMillis(),
                            currentRoute = routeLabel, status = ConnectionStatus.CONNECTED
                        )
                    )
                }
                return RouteResult(
                    "none",
                    Diagnostics(
                        internet = internet,
                        status = if (resp.code in listOf(401, 403)) ConnectionStatus.AUTH_FAILED else ConnectionStatus.BACKEND_UNAVAILABLE,
                        lastError = "HTTP ${resp.code}", latencyMs = latency, currentRoute = "none"
                    )
                )
            }
        } catch (e: java.net.SocketTimeoutException) {
            return RouteResult("none", Diagnostics(internet = internet, status = ConnectionStatus.TIMEOUT, lastError = "Timeout", currentRoute = "none"))
        } catch (e: java.net.UnknownHostException) {
            return RouteResult("none", Diagnostics(internet = internet, status = ConnectionStatus.BACKEND_UNAVAILABLE, lastError = "DNS: ${e.message}", currentRoute = "none"))
        } catch (e: Exception) {
            return RouteResult("none", Diagnostics(internet = internet, status = ConnectionStatus.FAILED, lastError = e.message ?: e.javaClass.simpleName, currentRoute = "none"))
        }
    }

    suspend fun runDiagnostics(): Diagnostics {
        selectRoute()
        return _diagnostics.value
    }
}
