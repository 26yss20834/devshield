package com.example.engine

import android.util.Log
import com.example.firebase.ensureAppCheckTokenReady
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "WebAiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GameDebugPatch(
    val summary: String,
    val detectedTarget: String,
    val jsCode: String,
    val revertJs: String,
)

/**
 * Shared Firebase AI Logic assistant for:
 * 1. Streaming Korean webpage summarization
 * 2. In-app Game Developer / Debug Sandbox JS patch generation (strictly client-side WebView console scope)
 */
class WebAiAssistant(
    private val keyStore: GeminiKeyStore? = null,
    private val directClient: GeminiDirectClient? = null,
) {

    private val summarySystemPrompt =
        "당신은 DevShield 브라우저에 내장된 한국어 웹페이지 요약 어시스턴트입니다. " +
            "제공된 웹페이지 본문만 근거로 과장 없이 핵심만 깔끔하게 정리하세요. " +
            "형식:\n• 한 줄 요약: ...\n• 핵심 포인트 (3~5개 글머리 기호)\n• 정리/시사점: ..."

    private val gameSystemPrompt =
        "You are DevShield's local WebView Game Developer Debug Console assistant. " +
            "The user is debugging/testing HTML5/JS games inside DevShield's own WebView (especially the built-in offline Game Debug Sandbox at https://devshield.local/game or their own local web game). " +
            "Given the inspected JavaScript state JSON and the user's tuning request (e.g., max attack, max defense, god mode, full HP, speed boost, reset defaults), " +
            "produce a clean, safe, self-contained client-side JavaScript snippet using ONLY standard DOM/window APIs and the exact variable names present in the snapshot. " +
            "Rules: (1) If window.gameState exists, update its fields directly and call window.gameDebug.apply() if available (or window.gameDebug.reset() for reset requests). " +
            "(2) Never attempt network attacks, cookie theft, credential access, eval of remote URLs, or external anti-cheat bypass. " +
            "(3) Always return a valid JSON object matching the schema with summary in Korean."

    private val gamePatchRestSchema: JSONObject by lazy {
        JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put("summary", JSONObject().put("type", "STRING"))
                    .put("detectedTarget", JSONObject().put("type", "STRING"))
                    .put("jsCode", JSONObject().put("type", "STRING"))
                    .put("revertJs", JSONObject().put("type", "STRING")),
            )
            .put("required", JSONArray(listOf("summary", "detectedTarget", "jsCode", "revertJs")))
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "당신은 DevShield 브라우저에 내장된 한국어 웹페이지 요약 어시스턴트입니다. " +
                        "제공된 웹페이지 본문만 근거로 과장 없이 핵심만 깔끔하게 정리하세요. " +
                        "형식:\n• 한 줄 요약: ...\n• 핵심 포인트 (3~5개 글머리 기호)\n• 정리/시사점: ...",
                )
            },
        )

    private val primarySummaryModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackSummaryModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val gamePatchSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Brief Korean explanation of the debug parameter changes."),
            "detectedTarget" to Schema.string(description = "Target JS object or DOM area detected (e.g. window.gameState)."),
            "jsCode" to Schema.string(description = "Safe, self-contained JavaScript snippet executed in the active WebView to inspect/tune game parameters."),
            "revertJs" to Schema.string(description = "Optional JavaScript snippet to restore default state, or empty string."),
        ),
    )

    private fun createGameModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = gamePatchSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "You are DevShield's local WebView Game Developer Debug Console assistant. " +
                        "The user is debugging/testing HTML5/JS games inside DevShield's own WebView (especially the built-in offline Game Debug Sandbox at https://devshield.local/game or their own local web game). " +
                        "Given the inspected JavaScript state JSON and the user's tuning request (e.g., max attack, max defense, god mode, full HP, speed boost, reset defaults), " +
                        "produce a clean, safe, self-contained client-side JavaScript snippet using ONLY standard DOM/window APIs and the exact variable names present in the snapshot. " +
                        "Rules: (1) If window.gameState exists, update its fields directly and call window.gameDebug.apply() if available (or window.gameDebug.reset() for reset requests). " +
                        "(2) Never attempt network attacks, cookie theft, credential access, eval of remote URLs, or external anti-cheat bypass. " +
                        "(3) Always return a valid JSON object matching the schema with summary in Korean.",
                )
            },
        )

    private val primaryGameModel by lazy {
        createGameModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackGameModel by lazy {
        createGameModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun summarizePageStreaming(
        title: String,
        url: String,
        pageText: String,
        onPartial: (String) -> Unit,
    ): String {
        val prompt = buildString {
            appendLine("제목: $title")
            appendLine("URL: $url")
            appendLine()
            appendLine("본문:")
            append(pageText.take(14_000))
        }
        val result = if (keyStore?.shouldUseDirectKeys() == true && directClient != null) {
            directClient.generateTextStreaming(
                systemPrompt = summarySystemPrompt,
                userPrompt = prompt,
                onPartial = onPartial,
            )
        } else {
            ensureAppCheckTokenReady()
            runWithFallback(primarySummaryModel, fallbackSummaryModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartial(buffer.toString())
                    }
                }
                buffer.toString()
            }
        }
        if (result.isBlank()) {
            error("AI가 빈 요약 응답을 반환했습니다.")
        }
        return result
    }

    suspend fun generateGameDebugPatch(
        requestText: String,
        snapshotJson: String,
    ): GameDebugPatch {
        val prompt = """
            User debug request (Korean): $requestText

            Current webpage game state snapshot (JSON):
            $snapshotJson
        """.trimIndent()

        val rawJson = if (keyStore?.shouldUseDirectKeys() == true && directClient != null) {
            directClient.generateJson(
                systemPrompt = gameSystemPrompt,
                userPrompt = prompt,
                screenshot = null,
                responseSchemaJson = gamePatchRestSchema,
            )
        } else {
            ensureAppCheckTokenReady()
            runWithFallback(primaryGameModel, fallbackGameModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
        }
        if (rawJson.isBlank()) {
            error("AI가 빈 디버그 스크립트를 반환했습니다.")
        }
        val cleaned = rawJson.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val json = JSONObject(cleaned)
        return GameDebugPatch(
            summary = json.optString("summary", "게임 파라미터 조정 스크립트 생성됨"),
            detectedTarget = json.optString("detectedTarget", "window"),
            jsCode = json.optString("jsCode", ""),
            revertJs = json.optString("revertJs", ""),
        )
    }

    companion object {
        fun extractPageTextScript(): String = """
            (function() {
              try {
                var main = document.querySelector('article, main, [role="main"]') || document.body;
                var clone = main.cloneNode(true);
                clone.querySelectorAll('script, style, noscript, svg, nav, footer, header, #ds-ai-quiz-overlay').forEach(function(el) {
                  el.remove();
                });
                var text = (clone.innerText || clone.textContent || '')
                  .replace(/[ \t]+/g, ' ')
                  .replace(/\n{3,}/g, '\n\n')
                  .trim()
                  .slice(0, 14000);
                return JSON.stringify({
                  title: document.title || '',
                  url: location.href || '',
                  text: text
                });
              } catch (e) {
                return JSON.stringify({
                  title: document.title || '',
                  url: location.href || '',
                  text: (document.body ? document.body.innerText : '').slice(0, 10000),
                  error: String(e)
                });
              }
            })();
        """.trimIndent()

        fun inspectGameStateScript(): String = """
            (function() {
              try {
                var result = {
                  url: location.href || '',
                  title: document.title || '',
                  hasGameState: !!window.gameState,
                  hasGameDebug: !!window.gameDebug,
                  gameState: null,
                  debugMethods: [],
                  candidateGlobals: {},
                  hudText: ''
                };
                if (window.gameState && typeof window.gameState === 'object') {
                  result.gameState = JSON.parse(JSON.stringify(window.gameState));
                }
                if (window.gameDebug && typeof window.gameDebug === 'object') {
                  result.debugMethods = Object.keys(window.gameDebug).filter(function(k) {
                    return typeof window.gameDebug[k] === 'function';
                  });
                }
                var pattern = /(game|player|hero|char|stats|score|hp|health|mp|atk|attack|def|defense|speed|gold|coin|money|level|exp|ammo|life|lives|power|damage)/i;
                var keys = Object.getOwnPropertyNames(window);
                var count = 0;
                for (var i = 0; i < keys.length && count < 24; i++) {
                  var k = keys[i];
                  if (k === 'gameState' || k === 'gameDebug') continue;
                  if (!pattern.test(k)) continue;
                  try {
                    var v = window[k];
                    if (typeof v === 'number' || typeof v === 'boolean' || typeof v === 'string') {
                      result.candidateGlobals[k] = String(v).slice(0, 60);
                      count++;
                    } else if (v && typeof v === 'object' && !Array.isArray(v)) {
                      var sample = {};
                      var subKeys = Object.keys(v).slice(0, 12);
                      var ok = false;
                      for (var j = 0; j < subKeys.length; j++) {
                        var sk = subKeys[j];
                        var sv = v[sk];
                        if (typeof sv === 'number' || typeof sv === 'boolean') {
                          sample[sk] = sv;
                          ok = true;
                        }
                      }
                      if (ok) {
                        result.candidateGlobals[k] = sample;
                        count++;
                      }
                    }
                  } catch (_) {}
                }
                result.hudText = (document.body ? document.body.innerText : '')
                  .replace(/\s+/g, ' ')
                  .trim()
                  .slice(0, 1500);
                return JSON.stringify(result);
              } catch (e) {
                return JSON.stringify({ error: String(e), url: location.href || '', title: document.title || '' });
              }
            })();
        """.trimIndent()
    }
}
