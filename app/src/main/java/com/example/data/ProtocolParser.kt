package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ProfMeta(
    val topic: String = "",
    val relation: String = "same",
    val tags: List<String> = emptyList(),
    val prof: String = ""
)

data class ReviewScore(
    val score: Int,
    val of: Int
)

data class ParsedLesson(
    val slug: String,
    val title: String,
    val tags: List<String>,
    val createdDate: String,
    val summary: String,
    val markdown: String
)

data class ParsedResponse(
    val meta: ProfMeta? = null,
    val corrections: List<String> = emptyList(),
    val lesson: ParsedLesson? = null,
    val review: ReviewScore? = null,
    val body: String = ""
)

data class SanitizedStream(
    val display: String,
    val writingLesson: Boolean,
    val corrections: List<String>
)

object ProtocolParser {
    private val metaRe = Regex("""(?m)^\s*<!--\s*prof\s+(\{.*?\})\s*-->\s*\r?\n?""")
    private val reviewRe = Regex("""<!--\s*prof-review\s+(\{.*?\})\s*-->""")
    private val correctionRe = Regex("""```correction\s*\r?\n([\s\S]*?)```\s*\r?\n?""")
    private val lessonRe = Regex("""<<<LESSON\s*\r?\n([\s\S]*?)\r?\nLESSON>>>""")
    private val trailingPartialRe =
        Regex("""(?:<<<?L?E?S?S?O?N?|<!--?p?r?o?f?|```c?o?r?r?e?c?t?i?o?n?)$""")
    private val frontmatterRe = Regex("""^---\s*\r?\n([\s\S]*?)\r?\n---\s*\r?\n?([\s\S]*)$""")

    fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun addDaysIso(days: Int, fromIso: String? = null): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        if (!fromIso.isNullOrBlank()) {
            try {
                fmt.parse(fromIso)?.let { cal.time = it }
            } catch (_: Exception) {
            }
        }
        cal.add(Calendar.DAY_OF_YEAR, days)
        return fmt.format(cal.time)
    }

    fun slugify(input: String): String {
        val cleaned = input.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(64)
        return cleaned.ifBlank { "lesson-${System.currentTimeMillis() % 100000}" }
    }

    fun parse(raw: String): ParsedResponse {
        var body = raw.replace("\r\n", "\n")

        var meta: ProfMeta? = null
        metaRe.find(body)?.let { match ->
            meta = parseMetaJson(match.groupValues[1])
            body = metaRe.replace(body, "")
        }

        val corrections = mutableListOf<String>()
        correctionRe.findAll(body).forEach { match ->
            match.groupValues[1].trim().split("\n").forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) corrections.add(trimmed)
            }
        }
        body = correctionRe.replace(body, "")

        var parsedLesson: ParsedLesson? = null
        lessonRe.find(body)?.let { match ->
            parsedLesson = parseLessonRaw(match.groupValues[1].trim())
            body = lessonRe.replace(body, "")
        }

        var review: ReviewScore? = null
        reviewRe.find(body)?.let { match ->
            review = parseReviewJson(match.groupValues[1])
            body = reviewRe.replace(body, "")
        }

        return ParsedResponse(
            meta = meta,
            corrections = corrections,
            lesson = parsedLesson,
            review = review,
            body = body.trim()
        )
    }

    fun sanitizeStreamingDisplay(raw: String, streaming: Boolean): SanitizedStream {
        var text = raw.replace("\r\n", "\n")
        if (Regex("""^\s*<!--""").containsMatchIn(text) && !text.contains("-->")) {
            return SanitizedStream(display = "", writingLesson = false, corrections = emptyList())
        }

        text = metaRe.replace(text, "")
        text = reviewRe.replace(text, "")

        val corrections = mutableListOf<String>()
        text = correctionRe.replace(text) { match ->
            match.groupValues[1].trim().split("\n").forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) corrections.add(trimmed)
            }
            ""
        }
        val openCorrIdx = text.indexOf("```correction")
        if (openCorrIdx >= 0) {
            text = text.substring(0, openCorrIdx)
        }

        var writingLesson = false
        if (lessonRe.containsMatchIn(text)) {
            text = lessonRe.replace(text, "")
        } else {
            val lessonStart = text.indexOf("<<<LESSON")
            if (lessonStart >= 0) {
                writingLesson = true
                text = text.substring(0, lessonStart).trimEnd()
            }
        }

        if (streaming) {
            text = trailingPartialRe.replace(text, "")
        }

        return SanitizedStream(
            display = text.trim(),
            writingLesson = writingLesson,
            corrections = corrections
        )
    }

    private fun parseMetaJson(jsonText: String): ProfMeta? = try {
        val obj = JSONObject(jsonText)
        val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
        val tags = (0 until tagsArr.length()).mapNotNull {
            tagsArr.optString(it).trim().lowercase(Locale.US).takeIf(String::isNotEmpty)
        }.take(10)
        ProfMeta(
            topic = obj.optString("topic").trim(),
            relation = obj.optString("relation", "same").trim().lowercase(Locale.US),
            tags = tags,
            prof = obj.optString("prof").trim().lowercase(Locale.US)
        )
    } catch (_: Exception) {
        null
    }

    private fun parseReviewJson(jsonText: String): ReviewScore? = try {
        val obj = JSONObject(jsonText)
        val score = obj.optInt("score", 0)
        val of = obj.optInt("of", 3)
        if (of > 0) ReviewScore(score = score.coerceIn(0, of), of = of) else null
    } catch (_: Exception) {
        null
    }

    private fun parseLessonRaw(raw: String): ParsedLesson {
        val fmMatch = frontmatterRe.find(raw)
        if (fmMatch == null) {
            val title = raw.lineSequence()
                .firstOrNull { it.startsWith("# ") }
                ?.removePrefix("# ")
                ?.trim()
                ?.take(180)
                ?: "Saved Lesson"
            return ParsedLesson(
                slug = slugify(title),
                title = title,
                tags = emptyList(),
                createdDate = todayIso(),
                summary = raw.lineSequence()
                    .firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                    ?.trim()
                    ?.take(220)
                    ?: "",
                markdown = raw
            )
        }

        val header = fmMatch.groupValues[1]
        val markdownBody = fmMatch.groupValues[2].trim()
        var title = "Saved Lesson"
        val tags = mutableListOf<String>()
        var created = todayIso()
        var summary = ""

        header.lines().forEach { line ->
            val idx = line.indexOf(':')
            if (idx <= 0) return@forEach
            val key = line.substring(0, idx).trim().lowercase(Locale.US)
            val value = line.substring(idx + 1).trim().trim('"', '\'')
            when (key) {
                "title" -> if (value.isNotEmpty()) title = value.take(200)
                "created" -> if (value.isNotEmpty()) created = value.take(20)
                "summary" -> summary = value.take(500)
                "tags" -> {
                    value.removePrefix("[").removeSuffix("]")
                        .split(",")
                        .map { it.trim().trim('"', '\'').lowercase(Locale.US) }
                        .filter { it.isNotEmpty() }
                        .take(10)
                        .forEach(tags::add)
                }
            }
        }

        return ParsedLesson(
            slug = slugify(title),
            title = title,
            tags = tags.distinct().take(10),
            createdDate = created,
            summary = summary,
            markdown = markdownBody.ifBlank { "# $title" }
        )
    }

    fun nextReviewSchedule(
        currentStep: Int,
        quality: ReviewQuality,
        today: String = todayIso()
    ): Pair<Int, String> {
        val rawNext = when (quality) {
            ReviewQuality.AGAIN -> 0
            ReviewQuality.GOOD -> currentStep + 1
            ReviewQuality.EASY -> currentStep + 2
        }
        val clampedStep = rawNext.coerceIn(0, REVIEW_LADDER_DAYS.lastIndex)
        val daysToAdd = REVIEW_LADDER_DAYS[clampedStep]
        return clampedStep to addDaysIso(daysToAdd, today)
    }
}
