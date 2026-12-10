package com.example.codedrill

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Attempt(val ts: Long, val answer: String, val correct: Boolean)
data class Question(val id: String, val question: String, val answer: String, val history: List<Attempt>)
data class Topic(val topic: String, val language: String, val questions: List<Question>)

/** Each topic = one JSON file in filesDir/topics. Your answers live inside the same file, so export keeps them. */
object TopicStore {
    private fun dir(c: Context) = File(c.filesDir, "topics").apply { mkdirs() }
    private fun fileOf(c: Context, name: String) =
        File(dir(c), name.lowercase().replace(Regex("[^a-z0-9]+"), "_") + ".json")

    fun list(c: Context): List<Topic> =
        dir(c).listFiles()?.mapNotNull { runCatching { parse(it.readText()) }.getOrNull() }
            ?.sortedBy { it.topic } ?: emptyList()

    fun parse(text: String): Topic {
        val o = JSONObject(text)
        val qs = o.getJSONArray("questions")
        val list = (0 until qs.length()).map { i ->
            val q = qs.getJSONObject(i)
            val h = q.optJSONArray("history") ?: JSONArray()
            Question(
                q.getString("id"), q.getString("question"), q.optString("answer", ""),
                (0 until h.length()).map {
                    val a = h.getJSONObject(it)
                    Attempt(a.getLong("ts"), a.getString("answer"), a.getBoolean("correct"))
                }
            )
        }
        return Topic(o.getString("topic"), o.optString("language", ""), list)
    }

    fun toJson(t: Topic): String = JSONObject().apply {
        put("topic", t.topic)
        put("language", t.language)
        put("questions", JSONArray(t.questions.map { q ->
            JSONObject().apply {
                put("id", q.id); put("question", q.question); put("answer", q.answer)
                put("history", JSONArray(q.history.map {
                    JSONObject().put("ts", it.ts).put("answer", it.answer).put("correct", it.correct)
                }))
            }
        }))
    }.toString(2)

    fun save(c: Context, t: Topic) = fileOf(c, t.topic).writeText(toJson(t))
    fun delete(c: Context, t: Topic) { fileOf(c, t.topic).delete() }

    /** Import a topic. If it already exists, new questions are merged in and your old history is kept. */
    fun import(c: Context, text: String): Topic {
        val incoming = parse(text)
        val f = fileOf(c, incoming.topic)
        val old = if (f.exists()) runCatching { parse(f.readText()) }.getOrNull() else null
        val oldHist = old?.questions?.associate { it.id to it.history } ?: emptyMap()
        val merged = incoming.copy(questions = incoming.questions.map {
            it.copy(history = (oldHist[it.id] ?: emptyList()) + it.history)
        })
        save(c, merged)
        return merged
    }

    fun record(c: Context, topicName: String, qid: String, answer: String, correct: Boolean) {
        val t = list(c).firstOrNull { it.topic == topicName } ?: return
        save(c, t.copy(questions = t.questions.map {
            if (it.id == qid) it.copy(history = it.history + Attempt(System.currentTimeMillis(), answer, correct)) else it
        }))
    }

    /** Picks what you struggle with: never-tried / last-missed first, then the least recently practised. */
    fun next(c: Context): Pair<Topic, Question>? =
        list(c).flatMap { t -> t.questions.map { t to it } }
            .minWithOrNull(compareBy<Pair<Topic, Question>>(
                { it.second.history.lastOrNull()?.correct ?: false },
                { it.second.history.lastOrNull()?.ts ?: 0L }
            ))
}
