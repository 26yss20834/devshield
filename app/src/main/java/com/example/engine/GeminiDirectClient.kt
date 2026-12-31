package com.example.engine

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiDirectClient"
private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

private val AUTO_MODEL_CANDIDATES = listOf(
    "gemini-3.5-flash-lite" to "MINIMAL", // 15 RPM / 500 RPD
    "gemini-3.1-flash-lite" to "MINIMAL", // 15 RPM / 500 RPD
    "gemini-4-hydrogen" to "LOW",         // 5 RPM / 20 RPD
    "gemini-helium" to "LOW",             // 5 RPM / 20 RPD
    "gemini-3.8-flash" to "LOW",          // 5 RPM / 20 RPD
    "gemini-3.6-flash" to "LOW",          // 5 RPM / 20 RPD
    "gemini-3-flash" to "LOW",            // 5 RPM / 20 RPD
)

data class GeminiKeyTestResult(
    val workingSlotIndex: Int?,
    val workingModel: String?,
    val summaryMessage: String,
    val slotDetails: List<String>,
)

/**
 * Direct Gemini Developer API REST client using user-provided API keys (up to 7 slots).
 * Supports user-selectable models, live model discovery via GET /v1beta/models,
 * automatic key rotation across populated slots, and safe retries for thinkingConfig/responseSchema incompatibilities.
 * Never logs raw API keys.
 */
class GeminiDirectClient(
    private val keyStore: GeminiKeyStore,
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun buildModelCandidates(selectedModelId: String = keyStore.getSelectedModel()): List<Pair<String, String?>> {
        val clean = selectedModelId.trim()
        if (clean.isEmpty() || clean == GEMINI_MODEL_AUTO) {
            return AUTO_MODEL_CANDIDATES
        }
        val knownThinking = DEFAULT_GEMINI_MODELS.firstOrNull { it.id == clean }?.defaultThinkingLevel
            ?: if ("lite" in clean.lowercase()) "MINIMAL" else "LOW"
        val ordered = mutableListOf<Pair<String, String?>>(clean to knownThinking)
        AUTO_MODEL_CANDIDATES.forEach { fallback ->
            if (fallback.first != clean) ordered.add(fallback)
        }
        return ordered
    }

    suspend fun generateJson(
        systemPrompt: String,
        userPrompt: String,
        screenshot: Bitmap? = null,
        responseSchemaJson: JSONObject? = null,
    ): String = executeWithKeyRotation(
        systemPrompt = systemPrompt,
        userPrompt = userPrompt,
        screenshot = screenshot,
        jsonMode = true,
        responseSchemaJson = responseSchemaJson,
        onPartial = null,
    )

    suspend fun generateTextStreaming(
        systemPrompt: String,
        userPrompt: String,
        onPartial: (String) -> Unit,
    ): String = executeWithKeyRotation(
        systemPrompt = systemPrompt,
        userPrompt = userPrompt,
        screenshot = null,
        jsonMode = false,
        responseSchemaJson = null,
        onPartial = onPartial,
    )

    /**
     * Queries the live list of generateContent-capable models enabled for the user's API key.
     * Merges with curated defaults while excluding deprecated legacy models.
     */
    suspend fun fetchAvailableModels(): List<GeminiModelOption> = withContext(Dispatchers.IO) {
        val candidates = keyStore.getOrderedCandidateSlots()
        if (candidates.isEmpty()) return@withContext DEFAULT_GEMINI_MODELS

        var lastError: Exception? = null
        for ((slotIdx, apiKey) in candidates) {
            currentCoroutineContext().ensureActive()
            try {
                val request = Request.Builder()
                    .url("$BASE_URL?pageSize=100")
                    .header("x-goog-api-key", apiKey)
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw HttpApiException(response.code, raw)
                    }
                    val root = JSONObject(raw)
                    val arr = root.optJSONArray("models") ?: JSONArray()
                    val discovered = mutableListOf<GeminiModelOption>()
                    val seen = linkedSetOf<String>()
                    seen.add(GEMINI_MODEL_AUTO)

                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val fullName = obj.optString("name", "")
                        val id = fullName.removePrefix("models/").trim()
                        if (id.isEmpty() || !seen.add(id)) continue
                        val lower = id.lowercase()
                        if (!lower.startsWith("gemini-")) continue
                        if ("embedding" in lower || "imagen" in lower || "veo" in lower ||
                            "tts" in lower || "audio" in lower || "live" in lower ||
                            "gemini-1.5" in lower || "gemini-2.0" in lower || "aqa" in lower
                        ) continue

                        val methods = obj.optJSONArray("supportedGenerationMethods")
                        var supportsGenerate = false
                        if (methods != null) {
                            for (m in 0 until methods.length()) {
                                if (methods.optString(m) == "generateContent") {
                                    supportsGenerate = true
                                    break
                                }
                            }
                        }
                        if (!supportsGenerate) continue

                        val displayName = obj.optString("displayName", "").ifBlank { id }
                        val thinking = if ("lite" in lower) "MINIMAL" else "LOW"
                        discovered.add(GeminiModelOption(id, displayName, thinking))
                    }

                    if (discovered.isNotEmpty()) {
                        keyStore.setActiveSlot(slotIdx)
                        val merged = mutableListOf<GeminiModelOption>()
                        val mergedIds = mutableSetOf<String>()
                        merged.add(DEFAULT_GEMINI_MODELS.first()) // auto
                        mergedIds.add(GEMINI_MODEL_AUTO)
                        discovered.forEach {
                            if (mergedIds.add(it.id)) merged.add(it)
                        }
                        DEFAULT_GEMINI_MODELS.forEach {
                            if (mergedIds.add(it.id)) merged.add(it)
                        }
                        return@withContext merged
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Model list fetch failed on slot #${slotIdx + 1}", e)
            }
        }
        if (lastError != null) throw lastError
        DEFAULT_GEMINI_MODELS
    }

    suspend fun testAllKeys(): GeminiKeyTestResult = withContext(Dispatchers.IO) {
        val candidates = keyStore.getOrderedCandidateSlots()
        if (candidates.isEmpty()) {
            return@withContext GeminiKeyTestResult(
                workingSlotIndex = null,
                workingModel = null,
                summaryMessage = "입력된 API 키가 없습니다. 최소 1개 이상 입력하고 저장하세요.",
                slotDetails = emptyList(),
            )
        }
        val modelCandidates = buildModelCandidates()
        val details = mutableListOf<String>()
        var firstWorkingSlot: Int? = null
        var firstWorkingModel: String? = null

        for ((slotIdx, apiKey) in candidates) {
            currentCoroutineContext().ensureActive()
            var slotOk = false
            var lastReason = ""
            for ((model, _) in modelCandidates) {
                val pingThinking: String? = if ("lite" in model.lowercase()) "MINIMAL" else "LOW"
                var tryThinking: String? = pingThinking
                var retriedWithoutThinking = false
                var moveNextModel = false

                while (true) {
                    try {
                        val body = buildRequestBody(
                            systemPrompt = "Reply with OK.",
                            userPrompt = "Ping",
                            screenshot = null,
                            jsonMode = false,
                            responseSchemaJson = null,
                            thinkingLevel = tryThinking,
                            maxOutputTokens = 128,
                        )
                        val parsed = callUnaryDetailed(model, apiKey, body)
                        if (parsed.text.isNotBlank()) {
                            keyStore.recordSlotSuccess(slotIdx, model)
                            details.add("키 ${slotIdx + 1}: 정상 ($model)")
                            if (firstWorkingSlot == null) {
                                firstWorkingSlot = slotIdx
                                firstWorkingModel = model
                            }
                            slotOk = true
                            break
                        }
                        if (!retriedWithoutThinking && tryThinking != null) {
                            // Some thinking models spend maxOutputTokens on thoughts; retry without thinkingConfig
                            tryThinking = null
                            retriedWithoutThinking = true
                            continue
                        }
                        lastReason = parsed.emptyReason.ifBlank { "빈 응답" }
                        moveNextModel = true
                        break
                    } catch (e: HttpApiException) {
                        if (e.code == 400 && !retriedWithoutThinking && "thinking" in e.body.lowercase()) {
                            tryThinking = null
                            retriedWithoutThinking = true
                            continue
                        }
                        lastReason = shortHttpReason(e)
                        if (e.code == 404 || e.code == 429 ||
                            "quota" in e.body.lowercase() || "resource_exhausted" in e.body.lowercase()
                        ) {
                            moveNextModel = true
                            break
                        }
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastReason = "네트워크 오류"
                        Log.w(TAG, "Key slot #${slotIdx + 1} test failed", e)
                        break
                    }
                }
                if (slotOk) break
                if (!moveNextModel) break
            }
            if (!slotOk) {
                keyStore.recordSlotFailure(slotIdx, lastReason.ifBlank { "실패" }, rotateActive = false)
                details.add("키 ${slotIdx + 1}: 실패 ($lastReason)")
            }
        }

        if (firstWorkingSlot != null) {
            keyStore.setActiveSlot(firstWorkingSlot)
        }

        val summary = if (firstWorkingSlot != null) {
            "테스트 완료: 키 ${firstWorkingSlot + 1} ($firstWorkingModel) 사용 가능!"
        } else {
            "사용 가능한 API 키가 없습니다. 키 유효성·한도·네트워크를 확인하세요."
        }
        GeminiKeyTestResult(firstWorkingSlot, firstWorkingModel, summary, details)
    }

    private suspend fun executeWithKeyRotation(
        systemPrompt: String,
        userPrompt: String,
        screenshot: Bitmap?,
        jsonMode: Boolean,
        responseSchemaJson: JSONObject?,
        onPartial: ((String) -> Unit)?,
    ): String = withContext(Dispatchers.IO) {
        val candidates = keyStore.getOrderedCandidateSlots()
        if (candidates.isEmpty()) {
            error("입력된 Gemini API 키가 없습니다.")
        }

        val modelCandidates = buildModelCandidates()
        val failures = mutableListOf<String>()

        for ((slotIdx, apiKey) in candidates) {
            currentCoroutineContext().ensureActive()
            var slotFailureReason = ""

            for ((model, thinkingLevel) in modelCandidates) {
                currentCoroutineContext().ensureActive()
                var includeThinking: String? = thinkingLevel
                var triedWithoutThinking = false
                var includeSchema = responseSchemaJson != null
                var triedWithoutSchema = false

                while (true) {
                    val body = buildRequestBody(
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        screenshot = screenshot,
                        jsonMode = jsonMode,
                        responseSchemaJson = if (includeSchema) responseSchemaJson else null,
                        thinkingLevel = includeThinking,
                        maxOutputTokens = if (jsonMode) 4096 else 2048,
                    )
                    try {
                        val output = if (onPartial != null) {
                            callStreaming(model, apiKey, body, onPartial)
                        } else {
                            val parsed = callUnaryDetailed(model, apiKey, body)
                            if (parsed.text.isBlank()) {
                                slotFailureReason = parsed.emptyReason.ifBlank { "빈 응답" }
                                ""
                            } else {
                                parsed.text
                            }
                        }
                        if (output.isBlank()) {
                            if (!triedWithoutThinking && includeThinking != null) {
                                includeThinking = null
                                triedWithoutThinking = true
                                continue
                            }
                            if (slotFailureReason.isBlank()) slotFailureReason = "빈 응답"
                            break
                        }
                        keyStore.recordSlotSuccess(slotIdx, model)
                        return@withContext output
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: HttpApiException) {
                        val lowerBody = e.body.lowercase()
                        if (e.code == 400 && !triedWithoutThinking && "thinking" in lowerBody) {
                            includeThinking = null
                            triedWithoutThinking = true
                            continue
                        }
                        if (e.code == 400 && !triedWithoutSchema && includeSchema && "schema" in lowerBody) {
                            includeSchema = false
                            triedWithoutSchema = true
                            continue
                        }
                        if (e.code == 404) {
                            slotFailureReason = "모델 없음(404)"
                            break // try next model on same key
                        }
                        val isQuotaLimit = e.code == 429 ||
                            "quota" in lowerBody || "resource_exhausted" in lowerBody
                        if (isQuotaLimit) {
                            slotFailureReason = "한도초과(429)"
                            Log.w(TAG, "Slot #${slotIdx + 1} hit 429 on $model; trying next model on same key")
                            break // quotas are per-model; try remaining models before rotating key
                        }
                        slotFailureReason = shortHttpReason(e)
                        Log.w(TAG, "Slot #${slotIdx + 1} failed with $slotFailureReason on $model; rotating key")
                        keyStore.recordSlotFailure(slotIdx, slotFailureReason)
                        failures.add("키 ${slotIdx + 1}: $slotFailureReason")
                        slotFailureReason = "ROTATED"
                        break
                    } catch (e: Exception) {
                        slotFailureReason = e.localizedMessage?.take(36) ?: "네트워크 오류"
                        Log.w(TAG, "Slot #${slotIdx + 1} error on $model; rotating key", e)
                        keyStore.recordSlotFailure(slotIdx, slotFailureReason)
                        failures.add("키 ${slotIdx + 1}: $slotFailureReason")
                        slotFailureReason = "ROTATED"
                        break
                    }
                }

                if (slotFailureReason == "ROTATED") {
                    break
                }
            }

            if (slotFailureReason != "ROTATED" && slotFailureReason.isNotBlank()) {
                keyStore.recordSlotFailure(slotIdx, slotFailureReason)
                failures.add("키 ${slotIdx + 1}: $slotFailureReason")
            }
        }

        val detail = failures.joinToString(" / ")
        error("등록된 Gemini API 키 ${candidates.size}개가 모두 실패했습니다. ($detail)")
    }

    private fun buildRequestBody(
        systemPrompt: String,
        userPrompt: String,
        screenshot: Bitmap?,
        jsonMode: Boolean,
        responseSchemaJson: JSONObject?,
        thinkingLevel: String?,
        maxOutputTokens: Int,
    ): JSONObject {
        val parts = JSONArray()
        if (screenshot != null) {
            val baos = ByteArrayOutputStream()
            screenshot.compress(Bitmap.CompressFormat.JPEG, 75, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", b64),
                ),
            )
        }
        parts.put(JSONObject().put("text", userPrompt))

        val genConfig = JSONObject().put("maxOutputTokens", maxOutputTokens)
        if (jsonMode) {
            genConfig.put("responseMimeType", "application/json")
            if (responseSchemaJson != null) {
                genConfig.put("responseSchema", responseSchemaJson)
            }
        }
        if (!thinkingLevel.isNullOrBlank()) {
            genConfig.put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
        }

        return JSONObject()
            .put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt)),
                ),
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", parts),
                ),
            )
            .put("generationConfig", genConfig)
    }

    private data class ParsedCandidate(val text: String, val emptyReason: String)

    private fun callUnaryDetailed(model: String, apiKey: String, body: JSONObject): ParsedCandidate {
        val request = Request.Builder()
            .url("$BASE_URL/$model:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw HttpApiException(response.code, raw)
            }
            return parseCandidateJsonDetailed(raw)
        }
    }

    private fun callStreaming(
        model: String,
        apiKey: String,
        body: JSONObject,
        onPartial: (String) -> Unit,
    ): String {
        val request = Request.Builder()
            .url("$BASE_URL/$model:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val accumulated = StringBuilder()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val raw = response.body?.string().orEmpty()
                throw HttpApiException(response.code, raw)
            }
            val stream = response.body?.byteStream() ?: return ""
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val current = line ?: continue
                    if (!current.startsWith("data:")) continue
                    val data = current.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    val delta = parseCandidateJsonDetailed(data).text
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        onPartial(accumulated.toString())
                    }
                }
            }
        }
        return accumulated.toString()
    }

    private fun parseCandidateJsonDetailed(rawJson: String): ParsedCandidate {
        return runCatching {
            val root = JSONObject(rawJson)
            val candidates = root.optJSONArray("candidates")
                ?: return ParsedCandidate("", "응답 후보 없음")
            val first = candidates.optJSONObject(0)
                ?: return ParsedCandidate("", "응답 후보 비어있음")
            val finishReason = first.optString("finishReason", "")
            val content = first.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    if (part.optBoolean("thought", false)) continue
                    val text = part.optString("text", "")
                    if (text.isNotEmpty()) sb.append(text)
                }
            }
            val text = sb.toString()
            val emptyReason = when {
                text.isNotBlank() -> ""
                finishReason == "SAFETY" -> "안전 필터 차단"
                finishReason == "RECITATION" -> "저작권 필터 차단"
                finishReason == "MAX_TOKENS" -> "토큰 부족"
                else -> "빈 응답"
            }
            ParsedCandidate(text, emptyReason)
        }.getOrDefault(ParsedCandidate("", "응답 파싱 오류"))
    }

    private fun shortHttpReason(e: HttpApiException): String {
        val msg = runCatching {
            JSONObject(e.body).optJSONObject("error")?.optString("message", "").orEmpty()
        }.getOrDefault("")
        val lower = msg.lowercase()
        return when {
            e.code == 429 || "quota" in lower || "resource_exhausted" in lower -> "한도초과(429)"
            "api_key_invalid" in lower || "api key not valid" in lower -> "잘못된 키(${e.code})"
            e.code == 401 || e.code == 403 -> "권한오류(${e.code})"
            e.code == 404 -> "모델없음(404)"
            e.code in 500..599 -> "서버오류(${e.code})"
            else -> "HTTP ${e.code}"
        }
    }

    private class HttpApiException(val code: Int, val body: String) :
        RuntimeException("Gemini API HTTP $code")
}
