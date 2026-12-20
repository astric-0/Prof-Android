package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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

private const val TAG = "GeminiTutorEngine"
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

class GeminiTutorEngine {
    private val sharedSystemInstruction by lazy {
        content { text(ProfPrompts.SYSTEM_INSTRUCTIONS) }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sharedSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400.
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
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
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

    suspend fun streamReply(
        historyMessages: List<MessageDoc>,
        formattedPrompt: String,
        onChunk: (accumulatedRaw: String) -> Unit
    ): String {
        val history: List<Content> = historyMessages
            .filter { it.error.isNullOrBlank() && it.content.isNotBlank() && (it.role == "user" || it.role == "assistant") }
            .takeLast(16)
            .map { msg ->
                val role = if (msg.role == "user") "user" else "model"
                content(role = role) { text(msg.content.take(4000)) }
            }

        return runWithFallback { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(formattedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    private val architectSystemInstruction by lazy {
        content { text(PROF_ARCHITECT_INSTRUCTIONS) }
    }

    private val architectPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = architectSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val architectFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = architectSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    suspend fun streamProfArchitectReply(
        historyMessages: List<Pair<String, String>>,
        currentProfContext: ProfDoc?,
        userPrompt: String,
        onChunk: (accumulatedRaw: String) -> Unit
    ): String {
        val history: List<Content> = historyMessages
            .filter { it.second.isNotBlank() }
            .takeLast(16)
            .map { (role, text) ->
                content(role = if (role == "user") "user" else "model") { text(text.take(3500)) }
            }

        val contextHeader = if (currentProfContext != null) {
            buildString {
                appendLine("[CONTEXT: User is tweaking/remixing an existing Prof]")
                appendLine("id: ${currentProfContext.id}")
                appendLine("name: ${currentProfContext.name}")
                appendLine("title: ${currentProfContext.title}")
                appendLine("accent: ${currentProfContext.accent}")
                appendLine("description: ${currentProfContext.description}")
                appendLine("keywords: ${currentProfContext.keywords.joinToString(", ")}")
                appendLine("systemHint: ${currentProfContext.systemHint}")
                appendLine("[/CONTEXT]")
                appendLine()
            }
        } else {
            "[CONTEXT: User is designing a brand-new custom Prof]\n\n"
        }

        val formatted = contextHeader + userPrompt

        suspend fun runModel(model: GenerativeModel): String {
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(formatted).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            return accumulated.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { runModel(architectPrimaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Architect primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Architect primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { runModel(architectFallbackModel) }
    }
}

data class ProfDraft(
    val id: String = "",
    val name: String,
    val title: String,
    val accent: String,
    val description: String,
    val keywords: List<String>,
    val systemHint: String
)

object ProfDraftParser {
    private val draftRegex = Regex("""<<<PROF_DRAFT\s*\r?\n([\s\S]*?)\r?\nPROF_DRAFT>>>""")
    private val partialRegex = Regex("""<<<?P?R?O?F?_?D?R?A?F?T?[\s\S]*$""")

    fun sanitizeDisplay(raw: String, streaming: Boolean): String {
        val withoutFull = draftRegex.replace(raw, "").trim()
        return if (streaming && withoutFull.contains("<<<")) {
            val idx = withoutFull.indexOf("<<<")
            withoutFull.substring(0, idx).trim()
        } else {
            partialRegex.replace(withoutFull, "").trim().ifBlank { withoutFull }
        }
    }

    fun extractDraft(raw: String): ProfDraft? {
        val match = draftRegex.find(raw) ?: return null
        val jsonText = match.groupValues.getOrNull(1)?.trim() ?: return null
        return try {
            val obj = org.json.JSONObject(jsonText)
            val name = obj.optString("name").trim()
            val systemHint = obj.optString("systemHint").trim()
            if (name.isBlank() || systemHint.isBlank()) return null
            val keywordsArr = obj.optJSONArray("keywords")
            val keywords = buildList {
                if (keywordsArr != null) {
                    for (i in 0 until keywordsArr.length()) {
                        val kw = keywordsArr.optString(i).trim()
                        if (kw.isNotEmpty()) add(kw)
                    }
                } else {
                    obj.optString("keywords").split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
                }
            }
            val accentRaw = obj.optString("accent", "#0D9488").trim()
            val safeAccent = if (accentRaw.matches(Regex("^#[0-9a-fA-F]{6}$"))) accentRaw else "#0D9488"
            ProfDraft(
                id = obj.optString("id").trim(),
                name = name.take(40),
                title = obj.optString("title", "$name Professor").trim().take(100),
                accent = safeAccent,
                description = obj.optString("description").trim().take(400),
                keywords = keywords.take(40),
                systemHint = systemHint.take(4000)
            )
        } catch (_: Exception) {
            null
        }
    }
}

private const val PROF_ARCHITECT_INSTRUCTIONS = """
You are the Prof Designer — a warm, sharp persona architect helping the user create a brand-new custom AI tutor ("Prof") or tweak/remix an existing Prof inside the Prof study app.

CORE RULES:
1. GET CLARITY FIRST: Never jump straight to outputting a final draft if the user's request is vague or missing key details. First ask 2-3 focused, friendly questions and briefly explain what info makes a Prof great — plus concrete optional ideas they can add more of:
   - Core subject, focus areas, and learner level
   - Personality / voice (e.g., witty, calm, Chidi-like earnest, strict Socratic coach, late-night storyteller)
   - Preferred teaching formats (Mermaid diagrams, step-by-step code labs, thought experiments, line-by-line analysis, tables, analogies, flashcards)
   - Guardrails / things to avoid (e.g., never give the answer too fast, skip jargon, always verify assumptions)
   - Auto-routing keywords (so Prof knows when to switch to them)
   - Accent color hex (suggest a nice one matching their vibe)
2. Keep every reply concise, scannable, and collaborative (short bullets or 2-3 tiny paragraphs).
3. When tweaking an existing Prof, acknowledge what makes the current version work, ask specifically what they want to dial up, soften, or add, and suggest 2-3 upgrade ideas.
4. Once the user has given clear direction — OR explicitly says "ready", "generate", "looks good", "create it", or confirms your summary — write a short summary of what you built AND append ONE exact draft block at the very end:

<<<PROF_DRAFT
{
  "id": "lowercase-slug-or-existing-id",
  "name": "Short name (1-2 words)",
  "title": "Professor title",
  "accent": "#0D9488",
  "description": "1-2 crisp sentences shown in the Profs list",
  "keywords": ["kw1", "kw2", "kw3"],
  "systemHint": "Detailed persona, voice, structure, formatting preferences, quiz style, and guardrails."
}
PROF_DRAFT>>>

5. Never put markdown fences around <<<PROF_DRAFT or PROF_DRAFT>>>. Emit valid JSON inside the block.
6. If the user keeps chatting after seeing a draft, gladly refine it and emit an updated <<<PROF_DRAFT ... PROF_DRAFT>>> block!
"""
