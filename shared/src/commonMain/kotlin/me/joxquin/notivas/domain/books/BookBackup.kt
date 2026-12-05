package me.joxquin.notivas.domain.books

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Respaldo portátil de un libro (carpeta) para subirlo a Google Drive.
 *
 * Incluye las notas (título, contenido y jerarquía por `parentSourceId`) y sus PDFs adjuntos
 * codificados en base64 dentro de [BackupNote.pdfBase64]. No guarda rutas locales ni ids de Room:
 * al restaurar se generan ids nuevos y se remapea la jerarquía.
 */
@Serializable
data class BookBackup(
    val schemaVersion: Int = SCHEMA_VERSION,
    val bookTitle: String,
    val bookCreatedAt: Long = 0L,
    val exportedAt: Long = 0L,
    val notes: List<BackupNote> = emptyList()
) {
    companion object {
        const val SCHEMA_VERSION = 1

        /** Sufijo de los archivos de respaldo en Google Drive. */
        const val FILE_SUFFIX = ".notivas.json"
    }
}

/** Una nota dentro de un [BookBackup]. */
@Serializable
data class BackupNote(
    /** Id original de la nota; solo sirve para remapear `parentSourceId` al restaurar. */
    val sourceId: String,
    val title: String,
    val content: String,
    val parentSourceId: String? = null,
    val updatedAt: Long = 0L,
    val pdfName: String? = null,
    /** PDF adjunto codificado en base64, o null si la nota no tiene PDF. */
    val pdfBase64: String? = null
)

/** Serialización JSON del respaldo, tolerante a campos nuevos o desconocidos. */
object BookBackupJson {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun encode(backup: BookBackup): String = json.encodeToString(BookBackup.serializer(), backup)

    fun decode(text: String): BookBackup? = try {
        json.decodeFromString(BookBackup.serializer(), text)
    } catch (_: Throwable) {
        null
    }
}
