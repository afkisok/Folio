package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

private const val TAG = "GeminiRepository"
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

class GeminiRepository {

    private val sharedSystemInstruction = content {
        text(
            "You are a concise, calm personal assistant inside a minimal Android phone launcher. " +
                "Answer directly in 2 to 5 clear sentences unless the user asks for more detail. " +
                "Avoid markdown clutter, filler, or emojis."
        )
    }

    private val greetingSystemInstruction = content {
        text(
            "You write ultra-brief, playful yet composed editorial quips for a minimal Android phone launcher. " +
                "Respond with strictly 2 to 4 words in sentence case or Title Case, plain text only, optionally with one internal comma for rhythm. " +
                "Take subtle inspiration from the provided weather, time of day, day of week, or next event—do NOT literally repeat those words. " +
                "Examples of exact vibe: 'Soft light, steady focus', 'Halfway through the noise', 'Low clouds, calm pace', 'Quiet hours hit different'. " +
                "Never include a trailing period, quotation marks, markdown, hashtags, or emojis."
        )
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        instruction: com.google.firebase.ai.type.Content = sharedSystemInstruction,
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = instruction,
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val greetingPrimaryModel by lazy {
        createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            instruction = greetingSystemInstruction,
        )
    }

    private val greetingFallbackModel by lazy {
        createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            instruction = greetingSystemInstruction,
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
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
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamAnswer(
        prompt: String,
        onChunk: (accumulatedText: String) -> Unit,
    ): String {
        return runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun craftMastheadGreeting(
        dayOfWeek: String,
        dateLabel: String,
        timeOfDay: String,
        weatherContext: String,
        nextEventTitle: String? = null,
    ): String {
        val eventClause = nextEventTitle
            ?.takeIf { it.isNotBlank() }
            ?.let { " Next calendar item mood: $it." }
            .orEmpty()
        val prompt = "Context — Day: $dayOfWeek, Date: $dateLabel, Time of day: $timeOfDay, Weather: $weatherContext.$eventClause " +
            "Write one calm, atmospheric 2 to 4 word editorial phrase (e.g. 'Soft dusk, easy pace') inspired by this context without literally listing day, date, weather, or time."
        val raw = runWithFallback(
            primary = greetingPrimaryModel,
            fallback = greetingFallbackModel,
        ) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                }
            }
            accumulated.toString()
        }
        return sanitizeGreeting(raw)
    }

    private fun sanitizeGreeting(raw: String): String {
        val cleaned = raw
            .replace("\n", " ")
            .replace(Regex("""["'“”‘’`*#•]"""), "")
            .trim()
            .trimEnd('.', '!', '?', ',', ';', ':')
            .replace(Regex("""\s+"""), " ")
        if (cleaned.isBlank()) return ""
        val words = cleaned.split(' ').filter { it.isNotBlank() }
        return if (words.size <= 4) {
            words.joinToString(" ")
        } else {
            words.take(4).joinToString(" ").trimEnd(',', ';', ':')
        }
    }
}
