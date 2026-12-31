package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val PLACEHOLDER_SITE_KEY = "recaptcha-site-key-pending-publish"

private const val PREF_FILE = "devshield_appcheck_prefs"
private const val PREF_MANUAL_MODE = "manual_mode"

enum class AppCheckUserMode(val storageValue: String, val label: String) {
    AUTO_RECAPTCHA("recaptcha", "자동 (reCAPTCHA Enterprise)"),
    DEBUG_TOKEN("debug", "디버그 토큰 (사이드로드용)"),
}

data class AppCheckDiagnosticStatus(
    val activeMode: String,
    val userMode: AppCheckUserMode,
    val packageName: String,
    val projectId: String,
    val siteKeyHint: String,
    val debugSecret: String,
    val lastRealError: String?,
)

@Volatile
private var installedMode: String? = null

@Volatile
private var activePackageName: String = ""

@Volatile
private var activeProjectId: String = ""

@Volatile
private var activeSiteKeyHint: String = ""

@Volatile
private var lastInitError: String? = null

@Volatile
private var lastRealTokenError: String? = null

class AppCheckPreflightException(message: String, cause: Throwable? = null) :
    IllegalStateException(message, cause)

fun getSavedAppCheckUserMode(context: Context): AppCheckUserMode {
    val appContext = context.applicationContext ?: context
    val stored = appContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        .getString(PREF_MANUAL_MODE, null)
    return AppCheckUserMode.entries.firstOrNull { it.storageValue == stored }
        ?: AppCheckUserMode.AUTO_RECAPTCHA
}

fun getOrCreateLocalDebugSecret(context: Context): String {
    val appContext = context.applicationContext ?: context
    if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
    }
    val persistenceKey = FirebaseApp.getInstance().persistenceKey
    val prefs = appContext.getSharedPreferences(
        "$DEBUG_STORE_PREFIX$persistenceKey",
        Context.MODE_PRIVATE,
    )
    val existing = prefs.getString(DEBUG_SECRET_KEY, null)?.trim()
    if (!existing.isNullOrEmpty()) return existing
    val generated = UUID.randomUUID().toString()
    prefs.edit().putString(DEBUG_SECRET_KEY, generated).commit()
    return generated
}

fun saveAppCheckSettingsAndRestart(
    context: Context,
    mode: AppCheckUserMode,
    customDebugToken: String,
) {
    val appContext = context.applicationContext ?: context
    if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
    }
    appContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        .edit()
        .putString(PREF_MANUAL_MODE, mode.storageValue)
        .commit()

    val trimmedToken = customDebugToken.trim()
    if (trimmedToken.isNotEmpty()) {
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        appContext.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE,
        ).edit()
            .putString(DEBUG_SECRET_KEY, trimmedToken)
            .commit()
    } else if (mode == AppCheckUserMode.DEBUG_TOKEN) {
        getOrCreateLocalDebugSecret(appContext)
    }

    lastRealTokenError = null
    val launchIntent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)
        ?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
    if (launchIntent != null) {
        appContext.startActivity(launchIntent)
        Runtime.getRuntime().exit(0)
    }
}

fun getAppCheckDiagnosticStatus(context: Context): AppCheckDiagnosticStatus {
    val appContext = context.applicationContext ?: context
    if (FirebaseApp.getApps(appContext).isEmpty()) {
        FirebaseApp.initializeApp(appContext)
    }
    val projectId = runCatching { FirebaseApp.getInstance().options.projectId.orEmpty() }
        .getOrDefault(activeProjectId)
    return AppCheckDiagnosticStatus(
        activeMode = installedMode?.substringBefore(':') ?: "none",
        userMode = getSavedAppCheckUserMode(appContext),
        packageName = appContext.packageName,
        projectId = projectId,
        siteKeyHint = activeSiteKeyHint.ifBlank { "unknown" },
        debugSecret = getOrCreateLocalDebugSecret(appContext),
        lastRealError = lastRealTokenError ?: lastInitError,
    )
}

/**
 * Configures Firebase App Check before any Compose UI, ViewModel, or Firebase AI call runs.
 * Must be called from MainActivity.onCreate(savedInstanceState) with the launch intent.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val appContext = context.applicationContext ?: context
        activePackageName = appContext.packageName
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        activeProjectId = runCatching { FirebaseApp.getInstance().options.projectId.orEmpty() }
            .getOrDefault("")

        val debugToken = if (BuildConfig.DEBUG) intent?.getStringExtra(DEBUG_TOKEN_EXTRA) else null
        if (!debugToken.isNullOrEmpty()) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE,
            )
            // Synchronous commit() avoids race with DebugAppCheckProviderFactory initialization.
            prefs.edit()
                .putString(DEBUG_SECRET_KEY, debugToken)
                .commit()
            if (installedMode != "debug-intent:$debugToken") {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance(),
                )
                installedMode = "debug-intent:$debugToken"
            }
            activeSiteKeyHint = ""
            lastInitError = null
            Log.d(TAG, "DebugAppCheckProviderFactory installed with intent debug token.")
            return
        }

        val userMode = getSavedAppCheckUserMode(appContext)
        if (userMode == AppCheckUserMode.DEBUG_TOKEN && BuildConfig.DEBUG) {
            getOrCreateLocalDebugSecret(appContext)
            if (installedMode != "debug-manual") {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance(),
                )
                installedMode = "debug-manual"
            }
            activeSiteKeyHint = "manual-debug"
            lastInitError = null
            Log.d(TAG, "DebugAppCheckProviderFactory installed via user sideload debug mode.")
            return
        }

        // On real devices (sideloaded debug APK without intent token, or release builds),
        // prefer the provisioned reCAPTCHA Enterprise site key so App Check tokens are valid.
        val resId = appContext.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            appContext.packageName,
        )
        val siteKey = if (resId != 0) appContext.getString(resId).trim() else ""
        if (siteKey.isNotEmpty() && siteKey != PLACEHOLDER_SITE_KEY) {
            activeSiteKeyHint = if (siteKey.length > 10) {
                "${siteKey.take(6)}…${siteKey.takeLast(4)}"
            } else {
                "set"
            }
            // Avoid resetting RecaptchaTasksClient on activity recreation (e.g. Samsung DeX resize).
            if (installedMode != "recaptcha:$siteKey") {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                )
                installedMode = "recaptcha:$siteKey"
            }
            lastInitError = null
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
        } else if (BuildConfig.DEBUG) {
            getOrCreateLocalDebugSecret(appContext)
            if (installedMode != "debug-fallback") {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance(),
                )
                installedMode = "debug-fallback"
            }
            activeSiteKeyHint = "missing"
            lastInitError = null
            Log.w(TAG, "No debug token or real reCAPTCHA key available; falling back to DebugAppCheckProviderFactory.")
        } else {
            installedMode = "missing"
            activeSiteKeyHint = "missing"
            lastInitError = "recaptcha_site_key missing or placeholder"
            Log.e(TAG, "recaptcha_site_key string resource missing or placeholder in release build.")
        }
    } catch (e: Exception) {
        lastInitError = e.localizedMessage ?: e.javaClass.simpleName
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private suspend fun probeAppCheckToken(forceRefresh: Boolean): Result<Int> =
    suspendCancellableCoroutine { cont ->
        try {
            FirebaseAppCheck.getInstance()
                .getAppCheckToken(forceRefresh)
                .addOnSuccessListener { token ->
                    if (cont.isActive) cont.resume(Result.success(token.token.length))
                }
                .addOnFailureListener { error ->
                    if (cont.isActive) cont.resume(Result.failure(error))
                }
        } catch (e: Exception) {
            if (cont.isActive) cont.resume(Result.failure(e))
        }
    }

/**
 * Verifies an App Check token BEFORE Firebase.ai consumes RetryManager's first attempt and hides
 * the provider exception behind a generic "Firebase App Check token is invalid." error.
 */
suspend fun ensureAppCheckTokenReady() {
    val probe = withTimeoutOrNull(12_000L) { probeAppCheckToken(forceRefresh = false) }
    val modeLabel = installedMode?.substringBefore(':') ?: "none"

    if (probe == null) {
        val msg = "App Check 토큰 발급 시간 초과 (12초) [$modeLabel · $activePackageName]"
        lastRealTokenError = msg
        throw AppCheckPreflightException(msg)
    }

    if (probe.isSuccess) {
        lastRealTokenError = null
        return
    }

    val cause = probe.exceptionOrNull()
    val rawMsg = (cause?.localizedMessage ?: cause?.message ?: "원인 불명").trim()
    val isBackoff = "too many attempts" in rawMsg.lowercase()
    val captured = if (!isBackoff) {
        "${cause?.javaClass?.simpleName ?: "Error"}: $rawMsg".also {
            lastRealTokenError = it
        }
    } else {
        lastRealTokenError ?: "Too many attempts (이전 시도 실패 후 백오프 중)"
    }

    Log.e(
        TAG,
        "App Check preflight failed [mode=$modeLabel, pkg=$activePackageName, key=$activeSiteKeyHint]: $captured",
        cause,
    )
    throw AppCheckPreflightException(
        buildString {
            appendLine("Firebase App Check 인증 실패 [$modeLabel · $activePackageName]")
            appendLine("원인: $captured")
            append("해결: 메뉴 → App Check 인증 설정에서 디버그 토큰을 등록하거나 모드를 전환하세요.")
        },
        cause,
    )
}

/**
 * Surfaces the real underlying App Check failure cause when Firebase AI Logic fails.
 */
suspend fun formatAiErrorWithAppCheckDiagnosis(
    error: Exception,
    fallbackMessage: String,
): String {
    if (error is AppCheckPreflightException) {
        return error.message ?: fallbackMessage
    }
    val rawMessage = error.localizedMessage?.takeIf { it.isNotBlank() } ?: fallbackMessage
    val lower = rawMessage.lowercase()
    val looksLikeAppCheck = "app check" in lower || "attestation" in lower || "403" in lower
    if (!looksLikeAppCheck) {
        return rawMessage
    }

    val modeLabel = installedMode?.substringBefore(':') ?: "none"
    val probe = withTimeoutOrNull(10_000L) { probeAppCheckToken(forceRefresh = false) }
    val detail = when {
        lastInitError != null -> "초기화 오류: $lastInitError"
        probe == null -> "토큰 발급 시간 초과 (10초)"
        probe.isFailure -> {
            val cause = probe.exceptionOrNull()
            val cls = cause?.javaClass?.simpleName ?: "Error"
            val msg = (cause?.localizedMessage ?: cause?.message ?: "원인 불명").trim()
            if ("too many attempts" in msg.lowercase()) {
                lastRealTokenError ?: "Too many attempts (백오프 중)"
            } else {
                "$cls: $msg".also { lastRealTokenError = it }
            }
        }
        else -> {
            val len = probe.getOrDefault(0)
            "토큰 발급됨(${len}자) — 서버에서 거절됨 (프로젝트/SHA-256 또는 App Check 설정 확인)"
        }
    }

    Log.e(TAG, "App Check diagnosis [mode=$modeLabel, pkg=$activePackageName, key=$activeSiteKeyHint]: $detail", error)
    return buildString {
        appendLine(rawMessage)
        appendLine("원인 [$modeLabel · $activePackageName · key=$activeSiteKeyHint]: $detail")
        append("메뉴 → App Check 인증 설정에서 디버그 토큰을 확인·등록할 수 있습니다.")
    }
}
