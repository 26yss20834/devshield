package com.example.engine

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

const val MAX_GEMINI_KEYS = 7
const val GEMINI_MODEL_AUTO = "auto"

private const val PREF_NAME = "devshield_gemini_keys_secure"
private const val KEYSTORE_ALIAS = "devshield_gemini_api_key_master"
private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_BITS = 128

private const val PREF_USE_DIRECT = "use_direct_keys"
private const val PREF_ACTIVE_SLOT = "active_slot"
private const val PREF_SELECTED_MODEL = "selected_model"
private const val PREF_KEY_PREFIX = "enc_key_"
private const val PREF_STATUS_PREFIX = "slot_status_"

data class GeminiModelOption(
    val id: String,
    val label: String,
    val defaultThinkingLevel: String? = "LOW",
)

val DEFAULT_GEMINI_MODELS: List<GeminiModelOption> = listOf(
    GeminiModelOption(GEMINI_MODEL_AUTO, "자동 (한도 최적·500/일 우선)", "MINIMAL"),
    GeminiModelOption("gemini-3.5-flash-lite", "3.5 Flash-Lite (15RPM·500/일 추천)", "MINIMAL"),
    GeminiModelOption("gemini-3.1-flash-lite", "3.1 Flash-Lite (15RPM·500/일)", "MINIMAL"),
    GeminiModelOption("gemini-4-hydrogen", "4 Hydrogen (5RPM·20/일)", "LOW"),
    GeminiModelOption("gemini-helium", "Helium (5RPM·20/일)", "LOW"),
    GeminiModelOption("gemini-3.8-flash", "3.8 Flash (5RPM·20/일)", "LOW"),
    GeminiModelOption("gemini-3.6-flash", "3.6 Flash (5RPM·20/일)", "LOW"),
    GeminiModelOption("gemini-3-flash", "3 Flash (5RPM·20/일)", "LOW"),
    GeminiModelOption("gemini-4-neon", "4 Neon (무료 한도 0/0)", "LOW"),
    GeminiModelOption("gemini-4-carbon", "4 Carbon (무료 한도 0/0)", "MEDIUM"),
)

data class GeminiKeySlotInfo(
    val slotIndex: Int,      // 0..6
    val apiKey: String,
    val maskedKey: String,
    val statusText: String,
    val isActive: Boolean,
)

data class GeminiKeyStoreSnapshot(
    val slots: List<GeminiKeySlotInfo>,
    val activeSlot: Int,
    val useDirectKeys: Boolean,
    val configuredCount: Int,
    val selectedModel: String = GEMINI_MODEL_AUTO,
) {
    val shouldUseDirectKeys: Boolean
        get() = useDirectKeys && configuredCount > 0
}

/**
 * Stores up to 7 user-entered Gemini API keys locally using Android Keystore AES-256-GCM encryption.
 * Raw keys are never logged or embedded into the APK or BuildConfig.
 */
class GeminiKeyStore(context: Context) {

    private val appContext = context.applicationContext ?: context
    private val prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private val _snapshot = MutableStateFlow(readSnapshot())
    val snapshot: StateFlow<GeminiKeyStoreSnapshot> = _snapshot.asStateFlow()

    private fun getOrCreateMasterKey(forceReset: Boolean = false): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (forceReset && ks.containsAlias(KEYSTORE_ALIAS)) {
            runCatching { ks.deleteEntry(KEYSTORE_ALIAS) }
        }
        val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipherBytesWithIv = runCatching {
            encryptOnce(plainText, forceReset = false)
        }.getOrElse {
            encryptOnce(plainText, forceReset = true)
        }
        return cipherBytesWithIv
    }

    private fun encryptOnce(plainText: String, forceReset: Boolean): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey(forceReset))
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ivB64:$ctB64"
    }

    private fun decrypt(encoded: String): String {
        if (encoded.isBlank()) return ""
        val parts = encoded.split(":", limit = 2)
        if (parts.size != 2) return ""
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    private fun readSlotKey(slotIndex: Int): String {
        val raw = prefs.getString("$PREF_KEY_PREFIX$slotIndex", null) ?: return ""
        return runCatching { decrypt(raw).trim() }.getOrDefault("")
    }

    private fun readSnapshot(): GeminiKeyStoreSnapshot {
        val active = prefs.getInt(PREF_ACTIVE_SLOT, 0).coerceIn(0, MAX_GEMINI_KEYS - 1)
        val useDirect = prefs.getBoolean(PREF_USE_DIRECT, true)
        val selectedModel = prefs.getString(PREF_SELECTED_MODEL, GEMINI_MODEL_AUTO)
            ?.trim()
            .takeUnless { it.isNullOrBlank() }
            ?: GEMINI_MODEL_AUTO

        val slots = (0 until MAX_GEMINI_KEYS).map { i ->
            val key = readSlotKey(i)
            val status = prefs.getString("$PREF_STATUS_PREFIX$i", null).orEmpty()
                .ifBlank { if (key.isNotEmpty()) "대기 중" else "미입력" }
            GeminiKeySlotInfo(
                slotIndex = i,
                apiKey = key,
                maskedKey = maskKey(key),
                statusText = status,
                isActive = i == active && key.isNotEmpty(),
            )
        }
        val configured = slots.count { it.apiKey.isNotEmpty() }
        val normalizedActive = if (slots.getOrNull(active)?.apiKey?.isNotEmpty() == true) {
            active
        } else {
            slots.firstOrNull { it.apiKey.isNotEmpty() }?.slotIndex ?: 0
        }
        val normalizedSlots = slots.map { slot ->
            slot.copy(isActive = slot.slotIndex == normalizedActive && slot.apiKey.isNotEmpty())
        }
        return GeminiKeyStoreSnapshot(
            slots = normalizedSlots,
            activeSlot = normalizedActive,
            useDirectKeys = useDirect,
            configuredCount = configured,
            selectedModel = selectedModel,
        )
    }

    fun refresh() {
        _snapshot.value = readSnapshot()
    }

    fun getOrderedCandidateSlots(): List<Pair<Int, String>> {
        val current = _snapshot.value
        val start = current.activeSlot.coerceIn(0, MAX_GEMINI_KEYS - 1)
        val ordered = mutableListOf<Pair<Int, String>>()
        for (offset in 0 until MAX_GEMINI_KEYS) {
            val idx = (start + offset) % MAX_GEMINI_KEYS
            val key = current.slots.getOrNull(idx)?.apiKey.orEmpty()
            if (key.isNotBlank()) {
                ordered.add(idx to key)
            }
        }
        return ordered
    }

    fun shouldUseDirectKeys(): Boolean = _snapshot.value.shouldUseDirectKeys

    fun getSelectedModel(): String = _snapshot.value.selectedModel

    fun saveSelectedModel(modelId: String) {
        val clean = modelId.trim().ifBlank { GEMINI_MODEL_AUTO }
        prefs.edit().putString(PREF_SELECTED_MODEL, clean).apply()
        refresh()
    }

    /**
     * Saves up to 7 keys encrypted via Android Keystore.
     * Returns the number of non-empty keys that failed to encrypt (0 on normal success).
     */
    fun saveKeys(
        keys: List<String>,
        useDirectKeys: Boolean,
        selectedModel: String = _snapshot.value.selectedModel,
    ): Int {
        val previousSnapshot = _snapshot.value
        val editor = prefs.edit()
        var firstNonEmpty = -1
        var encryptFailures = 0

        for (i in 0 until MAX_GEMINI_KEYS) {
            val cleaned = keys.getOrNull(i)?.trim().orEmpty()
            if (cleaned.isNotEmpty()) {
                if (firstNonEmpty == -1) firstNonEmpty = i
                val prev = previousSnapshot.slots.getOrNull(i)?.apiKey.orEmpty()
                val encrypted = runCatching { encrypt(cleaned) }.getOrElse { "" }
                if (encrypted.isNotEmpty()) {
                    editor.putString("$PREF_KEY_PREFIX$i", encrypted)
                    if (cleaned != prev) {
                        editor.putString("$PREF_STATUS_PREFIX$i", "저장됨 (미테스트)")
                    }
                } else {
                    encryptFailures++
                    editor.putString("$PREF_STATUS_PREFIX$i", "암호화 저장 실패")
                }
            } else {
                editor.remove("$PREF_KEY_PREFIX$i")
                editor.putString("$PREF_STATUS_PREFIX$i", "미입력")
            }
        }
        val currentActive = previousSnapshot.activeSlot.coerceIn(0, MAX_GEMINI_KEYS - 1)
        val activeKeyNow = keys.getOrNull(currentActive)?.trim().orEmpty()
        val nextActive = when {
            activeKeyNow.isNotEmpty() -> currentActive
            firstNonEmpty != -1 -> firstNonEmpty
            else -> 0
        }
        editor.putInt(PREF_ACTIVE_SLOT, nextActive)
        editor.putBoolean(PREF_USE_DIRECT, useDirectKeys)
        editor.putString(PREF_SELECTED_MODEL, selectedModel.trim().ifBlank { GEMINI_MODEL_AUTO })
        editor.commit()
        refresh()
        return encryptFailures
    }

    fun clearAllKeys() {
        val editor = prefs.edit()
        for (i in 0 until MAX_GEMINI_KEYS) {
            editor.remove("$PREF_KEY_PREFIX$i")
            editor.putString("$PREF_STATUS_PREFIX$i", "미입력")
        }
        editor.putInt(PREF_ACTIVE_SLOT, 0)
        editor.commit()
        refresh()
    }

    fun setActiveSlot(slotIndex: Int) {
        val bounded = slotIndex.coerceIn(0, MAX_GEMINI_KEYS - 1)
        prefs.edit().putInt(PREF_ACTIVE_SLOT, bounded).apply()
        refresh()
    }

    fun recordSlotSuccess(slotIndex: Int, modelName: String) {
        prefs.edit()
            .putInt(PREF_ACTIVE_SLOT, slotIndex.coerceIn(0, MAX_GEMINI_KEYS - 1))
            .putString("$PREF_STATUS_PREFIX$slotIndex", "정상 ($modelName)")
            .apply()
        refresh()
    }

    fun recordSlotFailure(slotIndex: Int, reason: String, rotateActive: Boolean = true) {
        val editor = prefs.edit()
            .putString("$PREF_STATUS_PREFIX$slotIndex", reason.take(40))
        if (rotateActive) {
            val currentSlots = _snapshot.value.slots
            var nextActive = slotIndex.coerceIn(0, MAX_GEMINI_KEYS - 1)
            for (offset in 1..MAX_GEMINI_KEYS) {
                val candidate = (slotIndex + offset) % MAX_GEMINI_KEYS
                if (currentSlots.getOrNull(candidate)?.apiKey?.isNotBlank() == true) {
                    nextActive = candidate
                    break
                }
            }
            editor.putInt(PREF_ACTIVE_SLOT, nextActive)
        }
        editor.apply()
        refresh()
    }

    companion object {
        fun maskKey(key: String): String {
            if (key.isBlank()) return ""
            return if (key.length > 10) {
                "${key.take(6)}••••${key.takeLast(4)}"
            } else {
                "••••"
            }
        }
    }
}
