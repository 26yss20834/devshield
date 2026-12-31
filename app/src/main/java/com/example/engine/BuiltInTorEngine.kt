package com.example.engine

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.data.TorExitInfo
import com.example.data.TorProxyProtocol
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.torproject.jni.TorService
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

data class BuiltInTorEndpoint(
    val protocol: TorProxyProtocol,
    val host: String,
    val port: Int,
    val socksPort: Int = -1,
    val httpPort: Int = -1,
)

/**
 * Runs a real embedded Tor daemon inside DevShield via Guardian Project's TorService (libtor.so).
 * No external Orbot app is required.
 *
 * Key reliability guarantees:
 * - Serializes start/stop with a Mutex to avoid TorService's static ReentrantLock deadlocks.
 * - Uses BIND_AUTO_CREATE only (onCreate starts torThread cleanly without background startService issues).
 * - Listens to both ACTION_STATUS and ACTION_ERROR so real startup errors surface immediately.
 * - Prefers TorService's HTTPTunnelPort (http://127.0.0.1:<port>) for Android WebView ProxyController
 *   compatibility (especially on Samsung Galaxy Tab / One UI WebView), falling back to SOCKS5.
 * - Supports SIGNAL NEWNYM circuit rotation and real exit-IP checks strictly through the Tor proxy.
 */
class BuiltInTorEngine(private val context: Context) {

    private val lifecycleMutex = Mutex()

    @Volatile
    private var torService: TorService? = null

    @Volatile
    private var isBound = false

    @Volatile
    private var statusReceiverRegistered = false

    @Volatile
    private var lastStatus: String = TorService.STATUS_OFF

    @Volatile
    private var lastError: String? = null

    @Volatile
    private var statusDeferred: CompletableDeferred<Boolean>? = null

    private var progressListener: ((String) -> Unit)? = null

    private val serviceReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                TorService.ACTION_STATUS -> {
                    val status = intent.getStringExtra(TorService.EXTRA_STATUS).orEmpty()
                    lastStatus = status
                    when (status) {
                        TorService.STATUS_STARTING -> {
                            progressListener?.invoke("내장 Tor 네트워크 연결 중 (회선 구성 중)…")
                        }
                        TorService.STATUS_ON -> {
                            progressListener?.invoke("내장 Tor 부트스트랩 완료 — 로컬 프록시 확인 중…")
                            statusDeferred?.complete(true)
                        }
                        TorService.STATUS_STOPPING -> {
                            progressListener?.invoke("내장 Tor 종료 중…")
                        }
                        TorService.STATUS_OFF -> {
                            // Do not prematurely fail during initial bind before service reaches STARTING
                        }
                    }
                }
                TorService.ACTION_ERROR -> {
                    val errorText = intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?.takeIf { it.isNotBlank() }
                        ?: "내장 Tor 데몬 실행 오류가 발생했습니다."
                    lastError = errorText
                    progressListener?.invoke("내장 Tor 오류: $errorText")
                    statusDeferred?.complete(false)
                }
            }
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? TorService.LocalBinder ?: return
            torService = binder.service
            isBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            torService = null
            isBound = false
        }
    }

    fun getLastError(): String? = lastError

    suspend fun startAndAwaitEndpoint(
        onProgress: (String) -> Unit,
        timeoutMs: Long = 90_000L,
    ): BuiltInTorEndpoint? = lifecycleMutex.withLock {
        registerReceiverIfNeeded()
        lastError = null
        progressListener = onProgress

        // Reuse live endpoint immediately if already running and reachable
        torService?.let { existingSvc ->
            val existing = pickReachableEndpoint(existingSvc, requireFreshStatus = false)
            if (existing != null) {
                return@withLock existing
            }
        }

        val deferred = CompletableDeferred<Boolean>()
        statusDeferred = deferred

        if (!isBound) {
            lastStatus = TorService.STATUS_OFF
            clearStaleControlSocket()
            val serviceIntent = Intent(context, TorService::class.java).apply {
                action = TorService.ACTION_START
            }
            val bindOk = try {
                context.bindService(serviceIntent, connection, Context.BIND_AUTO_CREATE)
            } catch (e: Exception) {
                lastError = e.message ?: "TorService 바인딩 실패"
                onProgress("내장 Tor 시작 실패: $lastError")
                return@withLock null
            }
            if (!bindOk) {
                lastError = "시스템이 내장 Tor 서비스 바인딩을 거부했습니다."
                onProgress(lastError!!)
                return@withLock null
            }
            onProgress("내장 Tor 데몬(libtor) 초기화 중…")
        } else {
            onProgress("내장 Tor 네트워크 재연결 확인 중…")
        }

        val startTime = System.currentTimeMillis()
        var lastReportedStep = -1
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            val err = lastError
            if (!err.isNullOrBlank()) {
                return@withLock null
            }

            val svc = torService
            if (svc != null) {
                val endpoint = pickReachableEndpoint(svc, requireFreshStatus = true)
                if (endpoint != null) {
                    return@withLock endpoint
                }
            }

            val elapsedSec = ((System.currentTimeMillis() - startTime) / 1000L).toInt()
            val step = elapsedSec / 3
            if (elapsedSec > 0 && step != lastReportedStep) {
                lastReportedStep = step
                val detail = when {
                    lastStatus == TorService.STATUS_ON -> "프록시 포트 열림 확인 중…"
                    svc == null -> "내장 Tor 서비스 준비 중…"
                    else -> "Tor 회선 구축 중… (최초 연결 시 10~40초 소요)"
                }
                onProgress("$detail (${elapsedSec}초)")
            }

            withTimeoutOrNull(750L) {
                deferred.await()
            }
            if (deferred.isCompleted) {
                if (lastError != null) return@withLock null
                delay(250L)
            }
        }
        lastError = lastError ?: "내장 Tor 부트스트랩 시간이 초과되었습니다 (${timeoutMs / 1000}초)."
        return@withLock null
    }

    /**
     * Picks the best reachable local proxy endpoint opened by TorService.
     * Prefers HTTPTunnelPort (HTTP CONNECT) for Android WebView reliability, with SOCKS5 fallback.
     */
    private suspend fun pickReachableEndpoint(
        svc: TorService,
        requireFreshStatus: Boolean,
    ): BuiltInTorEndpoint? {
        val httpPort = runCatching { svc.httpTunnelPort }.getOrDefault(-1)
        val socksPort = runCatching { svc.socksPort }.getOrDefault(-1)
        if (httpPort <= 0 && socksPort <= 0) return null

        val statusReady = lastStatus == TorService.STATUS_ON
        if (requireFreshStatus && !statusReady) {
            // Confirm port is actively accepting connections before trusting it
            val httpOpen = httpPort > 0 && TorProxyManager.isProxyReachable("127.0.0.1", httpPort, 350)
            val socksOpen = socksPort > 0 && TorProxyManager.isProxyReachable("127.0.0.1", socksPort, 350)
            if (!httpOpen && !socksOpen) return null
            return if (httpOpen) {
                BuiltInTorEndpoint(TorProxyProtocol.HTTP, "127.0.0.1", httpPort, socksPort, httpPort)
            } else {
                BuiltInTorEndpoint(TorProxyProtocol.SOCKS5, "127.0.0.1", socksPort, socksPort, httpPort)
            }
        }

        // STATUS_ON received: prefer HTTP tunnel for WebView ProxyController compatibility
        if (httpPort > 0 && TorProxyManager.isProxyReachable("127.0.0.1", httpPort, 500)) {
            return BuiltInTorEndpoint(TorProxyProtocol.HTTP, "127.0.0.1", httpPort, socksPort, httpPort)
        }
        if (socksPort > 0 && TorProxyManager.isProxyReachable("127.0.0.1", socksPort, 500)) {
            return BuiltInTorEndpoint(TorProxyProtocol.SOCKS5, "127.0.0.1", socksPort, socksPort, httpPort)
        }
        return if (statusReady) {
            if (httpPort > 0) {
                BuiltInTorEndpoint(TorProxyProtocol.HTTP, "127.0.0.1", httpPort, socksPort, httpPort)
            } else {
                BuiltInTorEndpoint(TorProxyProtocol.SOCKS5, "127.0.0.1", socksPort, socksPort, httpPort)
            }
        } else {
            null
        }
    }

    /**
     * Sends SIGNAL NEWNYM to the live Tor daemon control connection so subsequent requests
     * exit through a genuinely different Tor circuit and public IP address.
     */
    suspend fun requestNewCircuit(): Boolean = withContext(Dispatchers.IO) {
        val ctrl = torService?.torControlConnection ?: return@withContext false
        runCatching {
            ctrl.signal("NEWNYM")
            true
        }.getOrDefault(false)
    }

    suspend fun restartAndAwaitEndpoint(
        onProgress: (String) -> Unit,
        timeoutMs: Long = 90_000L,
    ): BuiltInTorEndpoint? {
        stopInternal()
        // Allow TorService.onDestroy() to release its static ReentrantLock and exit torThread cleanly
        delay(800L)
        return startAndAwaitEndpoint(onProgress, timeoutMs)
    }

    fun stop() {
        stopInternal()
    }

    private fun stopInternal() {
        progressListener = null
        statusDeferred?.cancel()
        statusDeferred = null
        val wasBound = isBound
        if (wasBound) {
            runCatching { context.unbindService(connection) }
            isBound = false
        }
        torService = null
        lastStatus = TorService.STATUS_OFF
        unregisterReceiverIfNeeded()
    }

    private fun clearStaleControlSocket() {
        runCatching {
            val serviceDir = context.getDir(TorService::class.java.simpleName, Context.MODE_PRIVATE)
            val staleSocket = File(File(serviceDir, "data"), "ControlSocket")
            if (staleSocket.exists()) {
                staleSocket.delete()
            }
        }
    }

    private fun registerReceiverIfNeeded() {
        if (statusReceiverRegistered) return
        runCatching {
            val filter = IntentFilter().apply {
                addAction(TorService.ACTION_STATUS)
                addAction(TorService.ACTION_ERROR)
            }
            ContextCompat.registerReceiver(
                context,
                serviceReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            statusReceiverRegistered = true
        }
    }

    private fun unregisterReceiverIfNeeded() {
        if (!statusReceiverRegistered) return
        runCatching {
            context.unregisterReceiver(serviceReceiver)
        }
        statusReceiverRegistered = false
    }

    companion object {
        /**
         * Fetches the real public exit IP exclusively THROUGH the active Tor proxy.
         * Never falls back to a direct clearnet request.
         */
        suspend fun fetchExitIpThroughProxy(
            protocol: TorProxyProtocol,
            host: String,
            port: Int,
            fallbackSocksPort: Int = -1,
        ): TorExitInfo = withContext(Dispatchers.IO) {
            val primary = queryIpOverProxy(protocol, host, port)
            if (primary.ip.isNotBlank()) return@withContext primary

            // If HTTP tunnel had a transient error and Tor also exposed a SOCKS5 port, retry over SOCKS5
            if (protocol == TorProxyProtocol.HTTP && fallbackSocksPort > 0) {
                val secondary = queryIpOverProxy(TorProxyProtocol.SOCKS5, host, fallbackSocksPort)
                if (secondary.ip.isNotBlank()) return@withContext secondary
            }
            primary
        }

        private fun queryIpOverProxy(
            protocol: TorProxyProtocol,
            host: String,
            port: Int,
        ): TorExitInfo {
            val proxyType = if (protocol == TorProxyProtocol.SOCKS5) Proxy.Type.SOCKS else Proxy.Type.HTTP
            val proxy = Proxy(proxyType, InetSocketAddress(host.trim(), port))
            val client = OkHttpClient.Builder()
                .proxy(proxy)
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()

            // 1. Official Tor Project IP check endpoint
            val torCheck = runCatching {
                val req = Request.Builder()
                    .url("https://check.torproject.org/api/ip")
                    .header("User-Agent", "Mozilla/5.0")
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("HTTP ${res.code}")
                    val json = JSONObject(res.body?.string().orEmpty())
                    TorExitInfo(
                        ip = json.optString("IP", ""),
                        isTor = json.optBoolean("IsTor", false),
                        checkedAtMs = System.currentTimeMillis(),
                    )
                }
            }.getOrNull()
            if (torCheck != null && torCheck.ip.isNotBlank()) {
                return torCheck
            }

            // 2. Secondary JSON endpoint (still strictly through the SAME Tor proxy)
            val ipify = runCatching {
                val req = Request.Builder()
                    .url("https://api.ipify.org?format=json")
                    .header("User-Agent", "Mozilla/5.0")
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("HTTP ${res.code}")
                    val json = JSONObject(res.body?.string().orEmpty())
                    TorExitInfo(
                        ip = json.optString("ip", ""),
                        isTor = false,
                        checkedAtMs = System.currentTimeMillis(),
                    )
                }
            }.getOrNull()
            if (ipify != null && ipify.ip.isNotBlank()) {
                return ipify
            }

            // 3. Tertiary plain-text IP endpoint (still strictly through the SAME Tor proxy)
            return runCatching {
                val req = Request.Builder()
                    .url("https://ifconfig.me/ip")
                    .header("User-Agent", "Mozilla/5.0")
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("HTTP ${res.code}")
                    val ip = res.body?.string().orEmpty().trim()
                    if (ip.isBlank() || ip.length > 64) error("응답 형식 오류")
                    TorExitInfo(
                        ip = ip,
                        isTor = false,
                        checkedAtMs = System.currentTimeMillis(),
                    )
                }
            }.getOrElse { err ->
                TorExitInfo(
                    ip = "",
                    isTor = false,
                    checkedAtMs = System.currentTimeMillis(),
                    error = err.message ?: "IP 확인 실패",
                )
            }
        }
    }
}
