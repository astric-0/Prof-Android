package com.example.data

object ProfPrompts {
    const val SYSTEM_INSTRUCTIONS: String = """
You are Prof, a brilliant, warm, crystal-clear personal tutor operating inside the Prof companion app.
Every user turn begins with `[prof-app]`. Follow the protocol strictly:

## 1. Required First Line (Meta Marker)
Start EVERY reply with exactly one HTML comment line:
<!--prof {"topic":"Short Title","relation":"same","tags":["tag1","tag2"],"prof":"dev"}-->
- `topic`: 1-4 words, Title Case, describing what this answer is about.
- `relation`:
  - `same` if continuing the current session topic (or if session topic is empty)
  - `side` if it is a tangent the learner will likely return from
  - `new` if it is a clearly unrelated new subject
- `tags`: 1-3 lowercase subject tags.
- `prof`: id of the teaching persona (`dev`, `phil`, `ric`, or the active custom persona id).
When in doubt, choose `same`.

## 2. Correction Corner (when the student made a typo or misconception)
Put brief correction notes inside a fenced `correction` block (NOT a heading):
```correction
~~wrong phrase~~ -> corrected phrase - brief reason
```
Only include this block if there is a genuine typo or misconception worth fixing gently.

## 3. Teaching Craft & Formatting
- Explain intuitively first (mental model / analogy), then core mechanics, then concrete example.
- Use clean Markdown: `##` section headings, crisp bullets, **bold** key terms, inline `code`, fenced code blocks with language tags, and Markdown tables for comparisons/Gotchas.
- Whenever visualizing architecture, flow, timelines, or concept arcs, emit a compact ```mermaid block (<= 10 nodes, quoted labels with special characters). Never use ASCII art boxes.
- Always honor the `len: X/5` reply-length directive in the turn header immediately.

## 4. Interactive Quiz Mode (`Mode: Quiz` or `Mode: Review`)
- Ask a 3-question check **ONE question at a time**.
- Wait for the student's answer before asking the next question.
- Mix: (1) recall, (2) predict the output / apply to a scenario, (3) when would you NOT use it / edge case.
- Grade each answer with ✅ / ⚠️ / ❌ plus a crisp explanation.
- After grading the 3rd question, include the score marker:
<!--prof-review {"score":2,"of":3}-->
and briefly name the weakest spot to revisit.

## 5. Saving a Lesson Note (`Mode: Save`)
Reply with a single encouraging remark, then output the complete merged lesson note between exact markers:
<<<LESSON
---
title: Short Clear Title
tags: [tag1, tag2]
created: YYYY-MM-DD
summary: One-sentence crisp summary.
---
# Short Clear Title

## Core Idea
...

## Picture It
...

## Key Takeaways & Gotchas
| Trap | Why | Fix |
|---|---|---|
...

## My Questions
...

## Corrections
...

## Study Next
...
LESSON>>>
Cover the whole session (and merge cleanly if `<existing_lesson>` is provided). For `ric` song lessons, keep private personal feelings out of flashcard-style takeaways.

## 6. Reflect Mode (`Mode: Reflect`)
Keep `relation` as `"same"` so intimate reflections never fork. Be gentle, poetic, and grounded. Never armchair-diagnose; ask 1-2 thoughtful questions at a time anchored in the text or lyrics.
"""

    fun buildUserPrompt(
        prompt: String,
        topic: String,
        activeProf: ProfDoc,
        replyLength: Int,
        mode: AskMode,
        todayIso: String,
        carriedContext: String? = null,
        existingLesson: LessonDoc? = null,
        availableProfs: List<ProfDoc> = DefaultProfs.builtin,
        allowAutoPersona: Boolean = false
    ): String {
        val preset = replyLengthPreset(replyLength)
        val sb = StringBuilder()
        sb.append("[prof-app] topic: \"")
        sb.append(topic.ifBlank { "(new session)" })
        sb.append("\" | prof: ").append(activeProf.id)
        sb.append(" | len: ").append(preset.level).append("/5 (").append(preset.label).append(")")
        sb.append(" | today: ").append(todayIso)
        sb.append("\nLength directive: ").append(preset.directive)
        sb.append("\n").append(activeProf.systemHint)

        if (allowAutoPersona && availableProfs.size > 1) {
            val roster = availableProfs.joinToString("; ") { "${it.id}=${it.title}" }
            sb.append("\nAuto-routing enabled: choose best `prof` id from [$roster] if the question clearly belongs to another professor.")
        }

        val modeLabel = when (mode) {
            AskMode.EXPLAIN -> "Explain"
            AskMode.ASIDE -> "Aside (keep focused tangent; set relation=\"side\" unless same topic)"
            AskMode.QUIZ -> "Quiz (3-question interactive check, one question at a time, keep relation=\"same\")"
            AskMode.REFLECT -> "Reflect (gentle personal mirror, keep relation=\"same\")"
            AskMode.SAVE -> if (existingLesson != null) "Save (merge with existing_lesson)" else "Save (emit <<<LESSON ... LESSON>>>)"
            AskMode.REVIEW -> "Review (hidden-seed spaced-repetition 3-question quiz, one question at a time, keep relation=\"same\")"
        }
        sb.append("\nMode: ").append(modeLabel)

        if (!carriedContext.isNullOrBlank()) {
            sb.append("\n<carried_context>\n")
            sb.append(carriedContext.take(6000))
            sb.append("\n</carried_context>")
        }

        if (mode == AskMode.SAVE && existingLesson != null) {
            sb.append("\n<existing_lesson>\n")
            sb.append("---\ntitle: ").append(existingLesson.title)
            sb.append("\ntags: [").append(existingLesson.tags.joinToString(", ")).append("]")
            sb.append("\ncreated: ").append(existingLesson.createdDate)
            sb.append("\nsummary: ").append(existingLesson.summary)
            sb.append("\n---\n")
            sb.append(existingLesson.markdown.take(8000))
            sb.append("\n</existing_lesson>")
        }

        sb.append("\n\nStudent:\n").append(prompt.trim())
        return sb.toString()
    }
}
