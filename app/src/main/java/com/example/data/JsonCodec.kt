package com.example.data

import org.json.JSONArray
import org.json.JSONObject

object JsonCodec {

    fun encodeMessages(messages: List<ChatMessage>): String {
        val arr = JSONArray()
        messages.takeLast(60).forEach { msg ->
            arr.put(
                JSONObject().apply {
                    put("id", msg.id)
                    put("role", msg.role)
                    put("text", msg.text)
                    put("timestampMs", msg.timestampMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodeMessages(raw: String): List<ChatMessage> {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChatMessage(
                    id = o.optString("id", "m_$i"),
                    role = o.optString("role", "user"),
                    text = o.optString("text", ""),
                    timestampMs = o.optLong("timestampMs", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeFlashcards(cards: List<Flashcard>): String {
        val arr = JSONArray()
        cards.forEach { card ->
            arr.put(
                JSONObject().apply {
                    put("front", card.front)
                    put("back", card.back)
                }
            )
        }
        return arr.toString()
    }

    fun decodeFlashcards(raw: String): List<Flashcard> {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Flashcard(
                    front = o.optString("front", ""),
                    back = o.optString("back", "")
                )
            }.filter { it.front.isNotBlank() && it.back.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeQuizQuestions(questions: List<QuizQuestion>): String {
        val arr = JSONArray()
        questions.forEach { q ->
            arr.put(
                JSONObject().apply {
                    put("question", q.question)
                    put("options", JSONArray(q.options))
                    put("correctIndex", q.correctIndex)
                    put("explanation", q.explanation)
                    put("topicTag", q.topicTag)
                    put("questionStyle", q.questionStyle)
                }
            )
        }
        return arr.toString()
    }

    fun decodeQuizQuestions(raw: String): List<QuizQuestion> {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val optsArr = o.optJSONArray("options") ?: JSONArray()
                val opts = (0 until optsArr.length()).map { optsArr.optString(it) }
                QuizQuestion(
                    question = o.optString("question", ""),
                    options = opts,
                    correctIndex = o.optInt("correctIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                    explanation = o.optString("explanation", ""),
                    topicTag = o.optString("topicTag", "General"),
                    questionStyle = o.optString("questionStyle", "MCQ")
                )
            }.filter { it.question.isNotBlank() && it.options.size >= 2 }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
