package com.example.engine

import android.graphics.Bitmap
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

private const val TAG = "QuizAiSolver"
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

data class QuizActionDecision(
    val status: String,        // "SOLVED", "NEXT_AVAILABLE", "WAIT", "NO_QUIZ"
    val question: String,
    val answerText: String,
    val targetId: String,
    val action: String,        // "click", "fill", "fill_enter", "click_xy", "wait", "none"
    val fillValue: String,
    val nextButtonId: String,
    val targetX: Int = -1,     // normalized 0..1000 viewport X when action == "click_xy"
    val targetY: Int = -1,     // normalized 0..1000 viewport Y when action == "click_xy"
    val explanation: String,
    val confidence: String,
)

/**
 * In-app WebView AI Screen Controller & Math/Quiz Solver.
 * Routes through user-configured Gemini API keys (up to 7 rotating slots + chosen model)
 * when enabled, otherwise falls back to Firebase AI Logic.
 */
class QuizAiSolver(
    private val keyStore: GeminiKeyStore? = null,
    private val directClient: GeminiDirectClient? = null,
) {

    private val quizSystemPrompt =
        "You are DevShield AI Screen Controller for quizzes, math games, and interactive educational webpages inside DevShield's WebView. " +
            "Given the current webpage screenshot, visible text, and interactive DOM elements list (`items`, each with exact `id`, `text`, and normalized `cx`,`cy` 0..1000), calculate carefully step-by-step and choose the single best next action. " +
            "Rules: " +
            "(1) For math/arithmetic/word/logic problems, compute the exact answer carefully first (respecting order of operations, signs, units, and game rules). " +
            "(2) Prefer selecting `targetId` from the exact `id` values listed in `items` (never invent IDs). " +
            "(3) If a math game or canvas/SVG button is clearly visible in the screenshot but missing from `items`, set action='click_xy' with normalized viewport coordinates `targetX` and `targetY` (integers 0..1000) and leave targetId=''. " +
            "(4) For text/number input fields: use action='fill_enter' if entering the answer should immediately submit/check it (very common in math games), or action='fill' if a separate Submit button must be clicked next. " +
            "(5) If a problem is already answered and a Next/Continue/'다음 문제' button exists, return status='NEXT_AVAILABLE' with that button's `id` in both targetId and nextButtonId and action='click'. " +
            "(6) If an animation/turn transition is still in progress and no action is ready yet, return status='WAIT', action='wait'. " +
            "(7) If there is clearly no question/game action on the page, return status='NO_QUIZ', action='none', targetId=''. " +
            "(8) Write `explanation` concisely in Korean (show the brief math calculation when relevant)."

    private val quizRestSchema: JSONObject by lazy {
        JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put(
                        "status",
                        JSONObject()
                            .put("type", "STRING")
                            .put("enum", JSONArray(listOf("SOLVED", "NEXT_AVAILABLE", "WAIT", "NO_QUIZ"))),
                    )
                    .put("question", JSONObject().put("type", "STRING"))
                    .put("answerText", JSONObject().put("type", "STRING"))
                    .put("targetId", JSONObject().put("type", "STRING"))
                    .put(
                        "action",
                        JSONObject()
                            .put("type", "STRING")
                            .put("enum", JSONArray(listOf("click", "fill", "fill_enter", "click_xy", "wait", "none"))),
                    )
                    .put("fillValue", JSONObject().put("type", "STRING"))
                    .put("nextButtonId", JSONObject().put("type", "STRING"))
                    .put("targetX", JSONObject().put("type", "INTEGER"))
                    .put("targetY", JSONObject().put("type", "INTEGER"))
                    .put("explanation", JSONObject().put("type", "STRING"))
                    .put(
                        "confidence",
                        JSONObject()
                            .put("type", "STRING")
                            .put("enum", JSONArray(listOf("높음", "보통", "낮음"))),
                    ),
            )
            .put(
                "required",
                JSONArray(
                    listOf(
                        "status", "question", "answerText", "targetId",
                        "action", "fillValue", "nextButtonId", "targetX", "targetY",
                        "explanation", "confidence",
                    ),
                ),
            )
    }

    private val quizResponseSchema = Schema.obj(
        properties = mapOf(
            "status" to Schema.enumeration(
                values = listOf("SOLVED", "NEXT_AVAILABLE", "WAIT", "NO_QUIZ"),
                description = "SOLVED for next action, NEXT_AVAILABLE when a Next button is ready, WAIT if transitioning, NO_QUIZ if nothing actionable.",
            ),
            "question" to Schema.string(description = "Detected math/quiz problem or game prompt (short)."),
            "answerText" to Schema.string(description = "Calculated answer or chosen control label."),
            "targetId" to Schema.string(description = "Exact data-ds-quiz-id (e.g. q_2) from items list. Empty if click_xy/none."),
            "action" to Schema.enumeration(
                values = listOf("click", "fill", "fill_enter", "click_xy", "wait", "none"),
                description = "Action to perform on the WebView.",
            ),
            "fillValue" to Schema.string(description = "Value to enter when action is fill or fill_enter; else empty."),
            "nextButtonId" to Schema.string(description = "Exact id of Next/Continue button if visible, else empty."),
            "targetX" to Schema.integer(description = "Normalized viewport X (0..1000) when action is click_xy, else -1."),
            "targetY" to Schema.integer(description = "Normalized viewport Y (0..1000) when action is click_xy, else -1."),
            "explanation" to Schema.string(description = "Brief Korean explanation (include calculation if math)."),
            "confidence" to Schema.enumeration(
                values = listOf("높음", "보통", "낮음"),
                description = "Confidence level in Korean.",
            ),
        ),
    )

    private fun quizConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = quizResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = quizConfig(level),
            systemInstruction = content { text(quizSystemPrompt) },
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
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
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun solveQuiz(
        domSnapshotJson: String,
        screenshot: Bitmap?,
        goalHint: String = "",
    ): QuizActionDecision {
        val hintSection = if (goalHint.isNotBlank()) {
            "\n\nUser Goal / Strategy Hint:\n${goalHint.trim()}"
        } else {
            ""
        }
        val userPrompt = "Analyze this webpage/game screen, solve any math or quiz problem carefully, and return the exact action JSON.$hintSection\n\nDOM Snapshot JSON:\n$domSnapshotJson"

        val rawJson = if (keyStore?.shouldUseDirectKeys() == true && directClient != null) {
            directClient.generateJson(
                systemPrompt = quizSystemPrompt,
                userPrompt = userPrompt,
                screenshot = screenshot,
                responseSchemaJson = quizRestSchema,
            )
        } else {
            ensureAppCheckTokenReady()
            val promptContent = content {
                if (screenshot != null) {
                    image(screenshot)
                }
                text(userPrompt)
            }
            runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
        }

        if (rawJson.isBlank()) {
            error("AI가 빈 응답을 반환했습니다.")
        }

        val cleaned = rawJson.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val json = JSONObject(cleaned)
        return QuizActionDecision(
            status = json.optString("status", "NO_QUIZ"),
            question = json.optString("question", ""),
            answerText = json.optString("answerText", ""),
            targetId = json.optString("targetId", ""),
            action = json.optString("action", "none"),
            fillValue = json.optString("fillValue", ""),
            nextButtonId = json.optString("nextButtonId", ""),
            targetX = json.optInt("targetX", -1),
            targetY = json.optInt("targetY", -1),
            explanation = json.optString("explanation", ""),
            confidence = json.optString("confidence", "보통"),
        )
    }
}
