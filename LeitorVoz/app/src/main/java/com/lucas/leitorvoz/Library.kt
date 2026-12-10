package com.lucas.leitorvoz

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID

data class ChapterMeta(val index: Int, val title: String, val chars: Int)
data class BookMeta(val id: String, val title: String, val chapters: List<ChapterMeta>)

/** Guarda os livros importados (texto por capítulo) e os áudios gravados. */
class Library(private val ctx: Context) {

    private val root = File(ctx.filesDir, "books").apply { mkdirs() }

    private fun dir(id: String) = File(root, id)

    fun list(): List<BookMeta> =
        (root.listFiles() ?: emptyArray())
            .mapNotNull { load(it.name) }
            .sortedBy { it.title.lowercase() }

    fun load(id: String): BookMeta? = try {
        val j = JSONObject(File(dir(id), "book.json").readText())
        val arr = j.getJSONArray("chapters")
        BookMeta(
            id, j.getString("title"),
            (0 until arr.length()).map {
                val c = arr.getJSONObject(it)
                ChapterMeta(it, c.getString("title"), c.getInt("chars"))
            }
        )
    } catch (e: Exception) {
        null
    }

    fun chapterText(id: String, index: Int): String = File(dir(id), "ch_$index.txt").readText()

    fun audioDir(id: String): File =
        File(ctx.getExternalFilesDir(Environment.DIRECTORY_MUSIC), id).apply { mkdirs() }

    fun audioFile(bookId: String, ch: ChapterMeta): File =
        File(audioDir(bookId), String.format(Locale.ROOT, "%02d - %s.m4a", ch.index + 1, safeName(ch.title)))

    fun delete(id: String) {
        dir(id).deleteRecursively()
        audioDir(id).deleteRecursively()
    }

    /** Importa um EPUB/PDF sem DRM. Lança IllegalStateException com mensagem amigável se não der. */
    fun import(uri: Uri): BookMeta {
        val name = displayName(uri) ?: "livro"
        val fallbackTitle = name.substringBeforeLast('.').ifBlank { "Livro" }
        val tmp = File(ctx.cacheDir, "import_${System.nanoTime()}")
        try {
            ctx.contentResolver.openInputStream(uri)?.use { i -> tmp.outputStream().use { i.copyTo(it) } }
                ?: throw IllegalStateException("Não consegui abrir o arquivo.")
            val parsed = if (BookParser.isPdf(tmp)) BookParser.parsePdf(tmp, fallbackTitle)
            else BookParser.parseEpub(tmp, fallbackTitle)

            val id = UUID.randomUUID().toString().take(8)
            val d = dir(id).apply { mkdirs() }
            val arr = JSONArray()
            parsed.chapters.forEachIndexed { i, c ->
                File(d, "ch_$i.txt").writeText(c.text)
                arr.put(JSONObject().put("title", c.title).put("chars", c.text.length))
            }
            File(d, "book.json").writeText(JSONObject().put("title", parsed.title).put("chapters", arr).toString())
            return load(id)!!
        } finally {
            tmp.delete()
        }
    }

    /** Copia um áudio para a pasta Música do celular (Música/LeitorVoz/<livro>/). */
    fun saveToMusic(bookTitle: String, file: File) {
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Audio.Media.TITLE, file.nameWithoutExtension)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
            put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/LeitorVoz/${safeName(bookTitle)}")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
            ?: throw IllegalStateException("Não consegui salvar em Música.")
        resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
        values.clear()
        values.put(MediaStore.Audio.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }

    private fun displayName(uri: Uri): String? =
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    companion object {
        fun safeName(s: String): String =
            s.replace(Regex("[^\\p{L}\\p{N} ._-]"), "").trim().take(60).ifEmpty { "sem titulo" }
    }
}
