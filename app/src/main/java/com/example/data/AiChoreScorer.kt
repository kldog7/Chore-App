package com.example.data

import android.util.Log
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
import org.json.JSONObject

private const val TAG = "AiChoreScorer"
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

private const val CHORE_SCORING_RUBRIC = """
You are the fair, playful, and strictly consistent referee for a two-partner household chore tracker called ChoreDuel.
Parse a plain-English household chore description into structured JSON so similar chores ALWAYS earn comparable effort scores week to week.

Consistent Effort Score Rubric (integer from 1 to 100):
- 1–10 (Micro, 1–5 min): Taking out bins, wiping a counter, grabbing mail, refilling pet water bowl, quick tidy.
- 11–20 (Quick, 5–15 min): Unloading dishwasher, making the bed, quick sweep, feeding pets + short walk, starting a laundry load.
- 21–35 (Standard, 15–30 min): Vacuuming living room / dog hair, folding a full basket of laundry, quick kitchen reset, cleaning litter box, grocery top-up.
- 36–55 (Substantial, 30–45 min): Cooking dinner from scratch, mowing a small yard, mopping floors, cleaning fridge shelves, meal prep.
- 56–75 (Heavy, 45–75 min): Cooking dinner AND cleaning kitchen, 1-hour bathroom deep clean, full house vacuum & mop, washing bedding + multiple laundry loads, major errands/admin haul.
- 76–90 (Grueling / Unpleasant, 60–120 min): Deep-scrubbing oven/grout, heavy yard work/weeding/leaf blowing, assembling bulky furniture, deep car detailing, multi-hour declutter.
- 91–100 (Heroic, 2+ hrs): Full garage overhaul, major DIY repair, deep-cleaning the entire house solo, massive move/renovation task.

Scoring rules:
1. Factor in: (a) Time spent, (b) Physical exertion, (c) Unpleasantness / "ick factor" (toilets, grease, pet mess, cold weather), and (d) Mental load / multi-step effort.
2. When duration is mentioned, anchor strongly to it; when omitted, infer a realistic household duration in minutes.
3. Combine multi-part phrases (e.g., "cooked dinner and cleaned the kitchen") into one clean short title and score the combined effort fairly.
4. Choose exactly one category from: CLEANING, KITCHEN, LAUNDRY, PETS, YARD, MAINTENANCE, ERRANDS.
5. Write a warm, witty, concise ONE-sentence reasoning (max 18 words) explaining why those exact points were awarded.
"""

class AiChoreScorer {

    private val choreSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Clean, short 2-5 word chore title"),
            "durationMinutes" to Schema.integer(description = "Estimated or mentioned duration in minutes (1 to 360)"),
            "category" to Schema.enumeration(
                values = ChoreCategory.entries.map { it.key },
                description = "Primary household chore category"
            ),
            "effortScore" to Schema.integer(description = "Fair effort score from 1 to 100 following the rubric"),
            "reasoning" to Schema.string(description = "Brief one-sentence explanation for the score awarded")
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = choreSchema
        maxOutputTokens = 4096
        temperature = 0.2f
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = content { text(CHORE_SCORING_RUBRIC) }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL; LOW keeps latency crisp.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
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
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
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
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun scoreChore(
        rawPhrase: String,
        partnerId: PartnerId
    ): AiChoreParseResult {
        val cleaned = rawPhrase.trim()
        require(cleaned.isNotEmpty()) { "Please describe a chore first." }

        val prompt = "Score this completed household chore using the consistent rubric:\n\"$cleaned\""

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI scorer returned an empty response. Please try again.")
        }

        val trimmed = jsonString.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonBody = if (trimmed.startsWith("{")) {
            trimmed
        } else {
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
        }

        val json = JSONObject(jsonBody)
        val title = json.optString("title").trim().ifBlank { cleaned.take(40) }
        val duration = json.optDouble("durationMinutes", 15.0)
            .let { if (it.isNaN()) 15 else it.toInt() }
            .coerceIn(1, 480)
        val category = ChoreCategory.fromKey(json.optString("category"))
        val score = json.optDouble("effortScore", 25.0)
            .let { if (it.isNaN()) 25 else it.toInt() }
            .coerceIn(1, 100)
        val reasoning = json.optString("reasoning").trim()
            .ifBlank { "Scored for typical effort and time required." }

        return AiChoreParseResult(
            rawInput = cleaned,
            title = title,
            durationMinutes = duration,
            category = category,
            effortScore = score,
            reasoning = reasoning,
            partnerId = partnerId
        )
    }
}
