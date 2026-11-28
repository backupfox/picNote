package com.example.photonotes

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class PhotoNote(
    val id: String = UUID.randomUUID().toString(),
    val photos: List<String>,
    val text: String,
    val tags: List<String>,
    val createdAt: Long = System.currentTimeMillis()
)

class NoteStore(private val context: Context) {
    private val notesFile get() = File(context.filesDir, "notes.json")
    private val photosDir get() = File(context.filesDir, "photos").apply { mkdirs() }

    fun photoFile(name: String) = File(photosDir, name)

    fun newPhotoFile(): File =
        File(photosDir, "photo_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg")

    fun load(): List<PhotoNote> {
        if (!notesFile.exists()) return emptyList()
        return try {
            val array = JSONArray(notesFile.readText())
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                PhotoNote(
                    id = obj.getString("id"),
                    photos = obj.getJSONArray("photos").toStringList(),
                    text = obj.optString("text"),
                    tags = obj.optJSONArray("tags")?.toStringList() ?: emptyList(),
                    createdAt = obj.optLong("createdAt")
                )
            }.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(note: PhotoNote) {
        val all = load().filterNot { it.id == note.id } + note
        val array = JSONArray()
        all.sortedByDescending { it.createdAt }.forEach { n ->
            array.put(JSONObject().apply {
                put("id", n.id)
                put("photos", JSONArray(n.photos))
                put("text", n.text)
                put("tags", JSONArray(n.tags))
                put("createdAt", n.createdAt)
            })
        }
        notesFile.writeText(array.toString())
    }

    fun replaceAll(notes: List<PhotoNote>) {
        val array = JSONArray()
        notes.sortedByDescending { it.createdAt }.forEach { n ->
            array.put(JSONObject().apply {
                put("id", n.id)
                put("photos", JSONArray(n.photos))
                put("text", n.text)
                put("tags", JSONArray(n.tags))
                put("createdAt", n.createdAt)
            })
        }
        notesFile.writeText(array.toString())
    }

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).map { getString(it) }
}
