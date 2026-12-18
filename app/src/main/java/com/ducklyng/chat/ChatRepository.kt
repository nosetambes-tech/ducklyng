package com.ducklyng.chat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class Role { USER, ASSISTANT }

data class ChatMessage(val id: Long, val role: Role, val text: String)

data class ConversationSummary(val id: String, val title: String, val updatedAt: Long)

data class Conversation(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val messages: List<ChatMessage>,
)

/** Historial de chats guardado como un JSON por conversación, solo en el teléfono. */
class ChatRepository(context: Context) {

    private val dir: File = File(context.applicationContext.filesDir, "chats").apply { mkdirs() }

    private fun fileFor(id: String): File? {
        if (!id.matches(Regex("[A-Za-z0-9-]{1,64}"))) return null
        return File(dir, "$id.json")
    }

    fun list(): List<ConversationSummary> {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: return emptyList()
        return files.mapNotNull { f ->
            try {
                val o = JSONObject(f.readText())
                ConversationSummary(o.getString("id"), o.optString("title", "Chat"), o.optLong("updatedAt"))
            } catch (e: Exception) {
                null
            }
        }.sortedByDescending { it.updatedAt }
    }

    fun load(id: String): Conversation? {
        val f = fileFor(id) ?: return null
        if (!f.isFile) return null
        return try {
            val o = JSONObject(f.readText())
            val arr = o.getJSONArray("messages")
            val msgs = ArrayList<ChatMessage>(arr.length())
            for (i in 0 until arr.length()) {
                val m = arr.getJSONObject(i)
                val role = if (m.getString("role") == "user") Role.USER else Role.ASSISTANT
                msgs.add(ChatMessage(0L, role, m.getString("text")))
            }
            Conversation(o.getString("id"), o.optString("title", "Chat"), o.optLong("updatedAt"), msgs)
        } catch (e: Exception) {
            null
        }
    }

    fun save(c: Conversation) {
        val f = fileFor(c.id) ?: return
        val arr = JSONArray()
        c.messages.forEach { m ->
            arr.put(
                JSONObject()
                    .put("role", if (m.role == Role.USER) "user" else "assistant")
                    .put("text", m.text)
            )
        }
        val o = JSONObject()
            .put("id", c.id)
            .put("title", c.title)
            .put("updatedAt", c.updatedAt)
            .put("messages", arr)
        val tmp = File(dir, "${c.id}.tmp")
        tmp.writeText(o.toString())
        if (f.exists()) f.delete()
        tmp.renameTo(f)
    }

    fun delete(id: String) {
        fileFor(id)?.delete()
    }
}
