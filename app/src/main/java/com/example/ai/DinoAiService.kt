package com.example.ai

import com.example.data.ChatMessage
import com.example.data.ExplanationMode
import com.example.data.Flashcard
import com.example.data.PlannedTaskSuggestion
import com.example.data.QuizQuestion
import com.example.data.SectionItem
import com.example.data.StudyPdfContent
import com.example.data.TermDefinition
import com.example.data.UserProfile

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "DinoAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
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

class DinoAiService {

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstructionText) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 8192
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private val generalPrimary by lazy {
        createTextModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            "You are Dino AI, a warm, encouraging, Socratic personal learning companion for K-12 and CBSE students. " +
                "Never invent facts or claim uncertain things are verified. Explain step-by-step with clear headings, formulas, and real-world analogies."
        )
    }
    private val generalFallback by lazy {
        createTextModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            "You are Dino AI, a warm, encouraging, Socratic personal learning companion for K-12 and CBSE students. " +
                "Never invent facts or claim uncertain things are verified. Explain step-by-step with clear headings, formulas, and real-world analogies."
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamJson(
        prompt: String,
        schema: Schema,
        maxTokens: Int = 8192
    ): String {
        val primary = createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, schema, maxTokens)
        val fallback = createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema, maxTokens)
        return runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) sb.append(delta)
            }
            sb.toString()
        }
    }

    fun streamTutorReply(
        history: List<ChatMessage>,
        userMessage: String,
        subject: String,
        mode: ExplanationMode,
        profile: UserProfile?,
        hintOnly: Boolean = false
    ): Flow<String> = flow {
        val modeGuide = when (mode) {
            ExplanationMode.ELI7 -> "Explain like I am 7 years old using playful everyday stories and super simple words."
            ExplanationMode.BEGINNER -> "Assume I am a beginner. Build foundations gently step by step."
            ExplanationMode.STANDARD -> "Use clear textbook-level explanations with worked examples."
            ExplanationMode.ADVANCED -> "Provide rigorous advanced depth, derivations, and edge cases."
            ExplanationMode.EXAM_PREP -> "Focus on CBSE board exam scoring keywords, marking scheme points, and common mistakes."
        }
        val studentContext = buildString {
            append("Student class: ${profile?.classLevel ?: "Class 10 CBSE"}. ")
            append("Subject focus: $subject. ")
            if (!profile?.learningGoals.isNullOrBlank()) {
                append("Goal: ${profile?.learningGoals}. ")
            }
            append("Explanation mode: $modeGuide ")
            if (hintOnly) {
                append("Give ONLY a guiding Socratic hint and a question back so the student discovers the answer themselves — do NOT reveal the full final answer.")
            }
        }
        val recentHistory: List<Content> = history.takeLast(12).map { msg ->
            content(if (msg.role == "user") "user" else "model") { text(msg.text) }
        }
        val finalPrompt = "$studentContext\n\nStudent question: $userMessage"

        val result = runWithFallback(generalPrimary, generalFallback) { model ->
            val chat = model.startChat(history = recentHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(finalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            accumulated.toString()
        }
        if (result.isBlank()) {
            throw IllegalStateException("Dino AI returned an empty response. Please try again.")
        }
    }

    suspend fun explainWhiteboard(
        conceptPrompt: String,
        subject: String,
        classLevel: String,
        bitmap: Bitmap?
    ): String {
        val promptContent = content {
            if (bitmap != null) {
                image(bitmap)
            }
            text(
                "You are Dino AI explaining a student's whiteboard sketch/concept for $classLevel ($subject).\n" +
                    "Concept described: ${conceptPrompt.ifBlank { "Analyze the diagram drawn on the whiteboard." }}\n" +
                    "Provide a structured explanation: 1) Core Idea, 2) Step-by-Step Breakdown, 3) Formula/Rule if relevant, 4) Quick Check Question."
            )
        }
        return runWithFallback(generalPrimary, generalFallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) sb.append(delta)
            }
            sb.toString().ifBlank {
                throw IllegalStateException("Empty explanation received.")
            }
        }
    }

    suspend fun generateCbseQuiz(
        subject: String,
        classLevel: String,
        topic: String,
        difficulty: String,
        questionCount: Int,
        groundingText: String? = null
    ): List<QuizQuestion> {
        val schema = Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string("Latest CBSE pattern question text"),
                            "options" to Schema.array(Schema.string("Option text"), "Exactly 4 options A-D"),
                            "correctIndex" to Schema.integer("0-based index of the correct option (0..3)"),
                            "explanation" to Schema.string("Step-by-step explanation of why the answer is right"),
                            "topicTag" to Schema.string("Sub-topic tested"),
                            "questionStyle" to Schema.string("MCQ, Assertion-Reason, or Case-Based")
                        )
                    )
                )
            )
        )
        val safeCount = questionCount.coerceIn(3, 15)
        val prompt = buildString {
            append("Generate exactly $safeCount latest CBSE 2025-26 exam pattern multiple-choice practice questions.\n")
            append("Class: $classLevel | Subject: $subject | Topic: $topic | Difficulty: $difficulty.\n")
            append("Include a realistic mix of competency-based MCQs, Assertion-Reason, and conceptual application questions.\n")
            append("Ensure every question has exactly 4 distinct options and a clear step-by-step explanation.\n")
            if (!groundingText.isNullOrBlank()) {
                append("\nBase all questions strictly on this study material:\n")
                append(groundingText.take(12000))
            }
        }
        val raw = streamJson(prompt, schema, maxTokens = 8192)
        if (raw.isBlank()) throw IllegalStateException("AI returned empty quiz JSON.")
        val root = JSONObject(raw)
        val arr = root.getJSONArray("questions")
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val optsArr = obj.getJSONArray("options")
                val opts = (0 until optsArr.length()).map { optsArr.getString(it) }
                if (opts.size >= 2) {
                    val idx = obj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex)
                    add(
                        QuizQuestion(
                            question = obj.getString("question"),
                            options = opts,
                            correctIndex = idx,
                            explanation = obj.optString("explanation", ""),
                            topicTag = obj.optString("topicTag", topic),
                            questionStyle = obj.optString("questionStyle", "MCQ")
                        )
                    )
                }
            }
        }
    }

    suspend fun generateStudyPdf(
        subject: String,
        classLevel: String,
        chapter: String,
        difficulty: String,
        style: String
    ): StudyPdfContent {
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Document title"),
                "introduction" to Schema.string("Engaging topic introduction"),
                "keyConcepts" to Schema.array(Schema.string(), "Bullet list of core concepts"),
                "detailedExplanations" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "heading" to Schema.string(),
                            "body" to Schema.string()
                        )
                    )
                ),
                "definitions" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "term" to Schema.string(),
                            "definition" to Schema.string()
                        )
                    )
                ),
                "formulas" to Schema.array(Schema.string(), "Important formulas or rules"),
                "examples" to Schema.array(Schema.string(), "Worked examples"),
                "importantPoints" to Schema.array(Schema.string(), "Exam high-yield points"),
                "practiceQuestions" to Schema.array(Schema.string(), "CBSE style practice questions"),
                "revisionSummary" to Schema.string("Concise last-minute revision summary")
            )
        )
        val prompt = """
            Create comprehensive, accurate CBSE-aligned study notes in structured format.
            Subject: $subject
            Class: $classLevel
            Chapter / Topic: $chapter
            Difficulty: $difficulty
            Notes Style: $style
            Include clear formulas (plain Unicode math like x², √, Δ, →), solved examples, high-yield exam points, 5 practice questions, and a tight revision summary.
        """.trimIndent()
        val raw = streamJson(prompt, schema, maxTokens = 8192)
        if (raw.isBlank()) throw IllegalStateException("AI returned empty study PDF data.")
        val json = JSONObject(raw)
        fun readStrings(key: String): List<String> {
            val a = json.optJSONArray(key) ?: return emptyList()
            return (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
        }
        val sections = json.optJSONArray("detailedExplanations")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SectionItem(o.optString("heading"), o.optString("body"))
            }
        } ?: emptyList()
        val defs = json.optJSONArray("definitions")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TermDefinition(o.optString("term"), o.optString("definition"))
            }
        } ?: emptyList()
        return StudyPdfContent(
            title = json.optString("title", chapter),
            subject = subject,
            classLevel = classLevel,
            difficulty = difficulty,
            introduction = json.optString("introduction"),
            keyConcepts = readStrings("keyConcepts"),
            detailedExplanations = sections,
            definitions = defs,
            formulas = readStrings("formulas"),
            examples = readStrings("examples"),
            importantPoints = readStrings("importantPoints"),
            practiceQuestions = readStrings("practiceQuestions"),
            revisionSummary = json.optString("revisionSummary")
        )
    }

    suspend fun generateSummaryAndFlashcards(
        title: String,
        contentText: String
    ): Pair<String, List<Flashcard>> {
        val schema = Schema.obj(
            properties = mapOf(
                "summary" to Schema.string("Crisp 3-5 sentence summary"),
                "flashcards" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "front" to Schema.string("Question or term"),
                            "back" to Schema.string("Concise answer or definition")
                        )
                    )
                )
            )
        )
        val prompt = "Summarize this study note and create 6 high-yield active-recall flashcards.\n" +
            "Title: $title\n\nContent:\n${contentText.take(12000)}"
        val raw = streamJson(prompt, schema, maxTokens = 4096)
        val json = JSONObject(raw)
        val summary = json.optString("summary", "")
        val cardsArr = json.optJSONArray("flashcards") ?: JSONArray()
        val cards = (0 until cardsArr.length()).map {
            val o = cardsArr.getJSONObject(it)
            Flashcard(o.optString("front"), o.optString("back"))
        }.filter { it.front.isNotBlank() && it.back.isNotBlank() }
        return summary to cards
    }

    suspend fun answerFromDocument(
        docName: String,
        extractedText: String,
        question: String
    ): String {
        val prompt = """
            Answer the student's question STRICTLY grounded in the uploaded document below.
            If the answer is not present in the document, honestly state that it is not found in the uploaded text.
            Document: $docName
            Question: $question

            --- DOCUMENT EXCERPT ---
            ${extractedText.take(18000)}
        """.trimIndent()
        return runWithFallback(generalPrimary, generalFallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) sb.append(delta)
            }
            sb.toString().ifBlank {
                throw IllegalStateException("No answer returned from Dino AI.")
            }
        }
    }

    suspend fun generateStudyPlan(
        classLevel: String,
        subjects: List<String>,
        weakTopics: List<String>,
        goalText: String,
        startDate: String
    ): List<PlannedTaskSuggestion> {
        val schema = Schema.obj(
            properties = mapOf(
                "tasks" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "subject" to Schema.string(),
                            "chapter" to Schema.string(),
                            "targetDate" to Schema.string("YYYY-MM-DD"),
                            "goal" to Schema.string(),
                            "priority" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH"))
                        )
                    )
                )
            )
        )
        val prompt = """
            Build a realistic 7-day study plan starting on $startDate for a $classLevel student.
            Subjects: ${subjects.joinToString(", ").ifBlank { "Mathematics, Science" }}
            Weak topics needing priority revision: ${weakTopics.joinToString(", ").ifBlank { "None yet" }}
            Student goal: ${goalText.ifBlank { "Steady daily conceptual revision" }}
            Create 6 balanced, achievable study tasks with healthy pacing.
        """.trimIndent()
        val raw = streamJson(prompt, schema, maxTokens = 4096)
        val json = JSONObject(raw)
        val arr = json.optJSONArray("tasks") ?: return emptyList()
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            PlannedTaskSuggestion(
                subject = o.optString("subject", "General"),
                chapter = o.optString("chapter", "Revision"),
                targetDate = o.optString("targetDate", startDate),
                goal = o.optString("goal", ""),
                priority = o.optString("priority", "MEDIUM")
            )
        }
    }
}
