package com.example.photonotes

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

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

    /** Export all notes and their photo files into one portable ZIP backup. */
    fun exportBackup(output: OutputStream) {
        val notes = load()
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("notes.json"))
            val array = JSONArray()
            notes.forEach { note -> array.put(note.toJson()) }
            zip.write(array.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            val exported = notes.flatMap { it.photos }.distinct()
            exported.forEach { name ->
                val file = photoFile(name)
                if (file.isFile) {
                    zip.putNextEntry(ZipEntry("photos/$name"))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    /** Merge notes from a ZIP backup. Existing note IDs are skipped. Imported photos get new names. */
    fun importBackup(input: InputStream): Int {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                // Accept only the manifest and direct children of photos/. Reject path traversal.
                if (!entry.isDirectory && (name == "notes.json" ||
                    (name.startsWith("photos/") && name.substringAfter("photos/").isNotBlank() &&
                        !name.substringAfter("photos/").contains('/') &&
                        !name.substringAfter("photos/").contains('\\')))) {
                    entries[name] = zip.readBytes()
                }
                zip.closeEntry()
            }
        }
        val manifest = entries["notes.json"] ?: throw IllegalArgumentException("备份文件中没有 notes.json")
        val importedArray = JSONArray(String(manifest, Charsets.UTF_8))
        val existing = load().toMutableList()
        val existingIds = existing.map { it.id }.toMutableSet()
        var added = 0

        for (i in 0 until importedArray.length()) {
            val obj = importedArray.getJSONObject(i)
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            if (id in existingIds) continue
            val oldPhotos = obj.optJSONArray("photos")?.toStringList() ?: emptyList()
            val newPhotos = oldPhotos.mapNotNull { oldName ->
                val bytes = entries["photos/$oldName"] ?: return@mapNotNull null
                val extension = oldName.substringAfterLast('.', "jpg").take(8).let { if (it.isBlank()) "jpg" else it }
                val newName = "import_${UUID.randomUUID()}.$extension"
                photoFile(newName).writeBytes(bytes)
                newName
            }
            if (newPhotos.isEmpty()) continue
            val note = PhotoNote(
                id = id,
                photos = newPhotos,
                text = obj.optString("text"),
                tags = obj.optJSONArray("tags")?.toStringList() ?: emptyList(),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            )
            existing.add(note)
            existingIds.add(id)
            added++
        }
        replaceAll(existing)
        return added
    }

    private fun PhotoNote.toJson() = JSONObject().apply {
        put("id", id)
        put("photos", JSONArray(photos))
        put("text", text)
        put("tags", JSONArray(tags))
        put("createdAt", createdAt)
    }

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).map { getString(it) }
}
