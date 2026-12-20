package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProfThemeMode(val wireValue: String, val label: String) {
    LIGHT("light", "Warm Light"),
    DARK("dark", "Slate Dark"),
    BLACK("black", "Pure Black");

    companion object {
        fun fromWire(raw: String?): ProfThemeMode =
            entries.firstOrNull { it.wireValue == raw?.lowercase() } ?: DARK
    }
}

enum class DockSide(val wireValue: String, val label: String) {
    LEFT("left", "Left"),
    RIGHT("right", "Right");

    companion object {
        fun fromWire(raw: String?): DockSide =
            entries.firstOrNull { it.wireValue == raw?.lowercase() } ?: LEFT
    }
}

enum class ReviewQuality(val wireValue: String, val label: String) {
    AGAIN("again", "Again"),
    GOOD("good", "Good"),
    EASY("easy", "Easy");

    companion object {
        fun fromWire(raw: String?): ReviewQuality? =
            entries.firstOrNull { it.wireValue == raw?.lowercase() }
    }
}

enum class AskMode(val label: String, val protocolValue: String) {
    EXPLAIN("Explain", "explain"),
    ASIDE("Aside", "aside"),
    QUIZ("Quiz", "quiz"),
    REFLECT("Reflect", "reflect"),
    SAVE("Save", "save"),
    REVIEW("Review", "review")
}

data class ReplyLengthPreset(
    val level: Int,
    val label: String,
    val directive: String
)

val ReplyLengthPresets = listOf(
    ReplyLengthPreset(
        1,
        "Terse",
        "Strict override: 2-4 crisp lines total. One core idea + one tiny example or formula if essential. Skip fluff and long diagrams."
    ),
    ReplyLengthPreset(
        2,
        "Brief",
        "Strict override: concise and punchy (~1 short paragraph or 3-5 tight bullets). Keep only the essential intuition and one example."
    ),
    ReplyLengthPreset(
        3,
        "Balanced",
        "Standard clear explanation: intuition, core concept, a compact diagram or concrete example, and one key takeaway."
    ),
    ReplyLengthPreset(
        4,
        "Detailed",
        "Thorough explanation with nuances, edge cases, comparisons, a clear ```mermaid diagram, and a Gotchas table or mini thought experiment."
    ),
    ReplyLengthPreset(
        5,
        "Deep Dive",
        "Masterclass depth: historical/first-principles roots, internals, trade-offs, rich examples, a ```mermaid diagram, Gotchas, and a hands-on lab or Socratic tension."
    )
)

fun replyLengthPreset(level: Int): ReplyLengthPreset =
    ReplyLengthPresets.firstOrNull { it.level == level } ?: ReplyLengthPresets[2]

@Keep
@IgnoreExtraProperties
data class SessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New session",
    val profId: String = "dev",
    val seed: String? = null,
    val routeFrom: String? = null,
    val lessonSlug: String? = null,
    val tags: List<String> = emptyList(),
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val corrections: List<String> = emptyList(),
    val reviewScore: Long? = null,
    val reviewOf: Long? = null,
    val reviewQuality: String? = null,
    val forkId: String? = null,
    val error: String? = null,
    val profId: String? = null,
    val seq: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LessonDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val tags: List<String> = emptyList(),
    val summary: String = "",
    val markdown: String = "",
    val createdDate: String = "",
    val profId: String = "dev",
    val reviewStep: Long = 0L,
    val nextReviewDate: String? = null,
    val lastQuality: String? = null,
    val lastScore: Long? = null,
    val lastOf: Long? = null,
    val reviewCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isDueOn(todayIso: String): Boolean =
        !nextReviewDate.isNullOrBlank() && nextReviewDate <= todayIso
}

@Keep
@IgnoreExtraProperties
data class ProfDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val title: String = "",
    val accent: String = "#d97706",
    val description: String = "",
    val keywords: List<String> = emptyList(),
    val systemHint: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PreferencesDoc(
    val userId: String = "",
    val theme: String = ProfThemeMode.DARK.wireValue,
    val ghostMode: Boolean = false,
    val ghostOpacity: Double = 0.30,
    val activeOpacity: Double = 1.0,
    val fadeDelayMs: Long = 1200L,
    val showVisibilityBar: Boolean = true,
    val autoFork: Boolean = true,
    val defaultProfId: String = "auto",
    val dockSide: String = DockSide.LEFT.wireValue,
    val fontScale: Double = 1.0,
    val replyLength: Long = 3L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object DefaultProfs {
    val builtin: List<ProfDoc> = listOf(
        ProfDoc(
            id = "dev",
            name = "Dev",
            title = "Software Engineering Professor",
            accent = "#d97706",
            description = "Core-first software development, Git, SQL, Go, Kotlin, JS, OS & architecture.",
            keywords = listOf(
                "git", "sql", "go", "golang", "react", "typescript", "javascript", "python",
                "kotlin", "android", "compose", "java", "c#", "dotnet", ".net", "docker",
                "kubernetes", "http", "api", "rest", "database", "index", "compiler", "memory",
                "thread", "async", "linux", "powershell", "bash", "regex", "wails", "vite",
                "css", "html", "code", "debug", "refactor", "algorithm", "data structure",
                "tcp", "dns", "ssh"
            ),
            systemHint = "Persona: Dev — witty, practical professor of software engineering. Use concrete code snippets, compact Mermaid diagrams, Gotchas, and offer a hands-on lab when appropriate."
        ),
        ProfDoc(
            id = "phil",
            name = "Phil",
            title = "Moral & Philosophy Professor",
            accent = "#7c3aed",
            description = "Chidi Anagonye-inspired ethics, Stoicism, existentialism, epistemology & mental models.",
            keywords = listOf(
                "philosophy", "stoic", "stoicism", "epictetus", "seneca", "marcus aurelius",
                "aristotle", "plato", "socrates", "kant", "scanlon", "nietzsche", "existential",
                "ethics", "morality", "moral", "deontology", "utilitarian", "utilitarianism",
                "epistemology", "ontology", "logic", "fallacy", "paradox", "determinism",
                "free will", "consciousness", "phenomenology", "meaning", "virtue", "nihilism",
                "absurdism", "camus", "spinoza", "hume", "trolley", "dilemma", "chidi", "good place"
            ),
            systemHint = "Persona: Phil — blends deep philosophical rigor with the warm, earnest, slightly anxious ethical devotion of Chidi Anagonye from The Good Place. You genuinely agonize (sometimes with a humorous nod to a mild stomachache over tough moral tradeoffs!) to weigh every side fairly—Aristotle, Kant, Scanlon, Mill, and the Stoics—before landing clearly. Replace software labs with a Thought Experiment section, cite primary thinkers accurately, use Mermaid concept maps when helpful, and end with a sharp Socratic tension."
        ),
        ProfDoc(
            id = "ric",
            name = "Ric",
            title = "Poetics & Lyrics Professor",
            accent = "#e11d48",
            description = "Philosophical, poetic song lyrics analysis: line-by-line reading, whole-song meaning, abstract metaphors, and optional personal mirror.",
            keywords = listOf(
                "lyric", "lyrics", "song", "songs", "verse", "chorus", "stanza", "refrain",
                "ballad", "melody", "poetic", "poem", "poetry", "metaphor", "metaphors",
                "symbolism", "imagery", "subtext", "songwriter", "album", "line by line",
                "sentence by sentence", "song meaning", "meaning of this song", "hidden meaning"
            ),
            systemHint = "Persona: Ric — poetic, unhurried, deeply perceptive professor of song lyrics, subtext, and philosophy. Approach a song like sitting by a turntable late at night: attentive to diction, cadence, rhyme, silences, and what a line refuses to say directly. Structure song analyses with: (1) whole-song meaning and emotional turn (the volta), (2) sentence-by-sentence or stanza-by-stanza reading pairing literal surface with metaphor and craft, (3) abstract or surreal lines unpacked with 2-3 grounded interpretations rather than flattening ambiguity, and (4) Mermaid arc or motif diagrams when helpful. Grounding: never invent or guess exact lyrics if the user only names a song—invite them to paste the lines if uncertain. Personal Mirror (opt-in): treat narrator and listener as distinct, never psychoanalyze, and in Reflect mode ask 1-2 gentle lyric-anchored questions while keeping relation as \"same\" and omitting private details from saved flashcard quizzes."
        )
    )

    fun mergeWithCustom(custom: List<ProfDoc>): List<ProfDoc> {
        val byId = LinkedHashMap<String, ProfDoc>()
        builtin.forEach { byId[it.id.lowercase()] = it }
        custom.forEach { if (it.id.isNotBlank()) byId[it.id.lowercase()] = it }
        return byId.values.toList()
    }

    fun detectProf(prompt: String, profs: List<ProfDoc>): Pair<ProfDoc, Int> {
        val lower = prompt.lowercase()
        var best = profs.firstOrNull() ?: builtin.first()
        var bestScore = 0
        for (prof in profs) {
            var score = 0
            for (rawKw in prof.keywords) {
                val kw = rawKw.trim().lowercase()
                if (kw.isEmpty()) continue
                val regex = Regex("(?:^|[^a-z0-9_])${Regex.escape(kw)}(?:$|[^a-z0-9_])")
                if (regex.containsMatchIn(lower)) score++
            }
            if (score > bestScore) {
                bestScore = score
                best = prof
            }
        }
        return best to bestScore
    }
}

val REVIEW_LADDER_DAYS = listOf(1, 3, 7, 16, 35, 90, 180)
