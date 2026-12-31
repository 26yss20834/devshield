package com.example.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.example.data.TorProxyProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Manages real WebView proxy routing to a local Tor daemon or Orbot via androidx.webkit.ProxyController.
 * Never fakes Tor connectivity: probes TCP reachability honestly and uses fail-closed routing without addDirect().
 */
object TorProxyManager {
    const val ORBOT_PACKAGE = "org.torproject.android"
    const val ORBOT_INSTALL_URL = "https://play.google.com/store/apps/details?id=org.torproject.android"
    const val TOR_CHECK_URL = "https://check.torproject.org"

    fun isProxyOverrideSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    suspend fun isProxyReachable(
        host: String,
        port: Int,
        timeoutMs: Int = 1200,
    ): Boolean = withContext(Dispatchers.IO) {
        val safeHost = host.trim()
        if (safeHost.isEmpty() || port !in 1..65535) return@withContext false
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(safeHost, port), timeoutMs)
                true
            }
        }.getOrDefault(false)
    }

    fun applyProxy(
        context: Context,
        protocol: TorProxyProtocol,
        host: String,
        port: Int,
        onApplied: () -> Unit,
        onUnsupported: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!isProxyOverrideSupported()) {
            onUnsupported()
            return
        }
        val safeHost = host.trim()
        if (safeHost.isEmpty() || port !in 1..65535) {
            onError("유효하지 않은 프록시 주소입니다.")
            return
        }
        val rule = "${protocol.scheme}://$safeHost:$port"
        try {
            val proxyConfig = ProxyConfig.Builder()
                .addProxyRule(rule)
                // Keep offline local DevShield Test Lab accessible while routing all real traffic through Tor
                .addBypassRule("devshield.local")
                .build()
            ProxyController.getInstance().setProxyOverride(
                proxyConfig,
                ContextCompat.getMainExecutor(context),
                onApplied,
            )
        } catch (e: Exception) {
            onError(e.message ?: "프록시 설정 적용에 실패했습니다.")
        }
    }

    fun clearProxy(
        context: Context,
        onCleared: () -> Unit = {},
    ) {
        if (!isProxyOverrideSupported()) {
            onCleared()
            return
        }
        try {
            ProxyController.getInstance().clearProxyOverride(
                ContextCompat.getMainExecutor(context),
                onCleared,
            )
        } catch (_: Exception) {
            onCleared()
        }
    }

    fun isOrbotInstalled(context: Context): Boolean {
        return context.packageManager.getLaunchIntentForPackage(ORBOT_PACKAGE) != null
    }

    fun openOrbotOrStore(context: Context): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(ORBOT_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            return true
        }
        return runCatching {
            val storeIntent = Intent(Intent.ACTION_VIEW, Uri.parse(ORBOT_INSTALL_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(storeIntent)
            false
        }.getOrDefault(false)
    }
}
