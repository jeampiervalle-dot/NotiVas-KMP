package me.joxquin.notivas.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.uuid.Uuid
import me.joxquin.notivas.data.local.FileStorageProvider
import me.joxquin.notivas.data.local.PlatformFileSystem
import me.joxquin.notivas.data.local.db.dao.BookDao
import me.joxquin.notivas.data.local.db.dao.NoteDao
import me.joxquin.notivas.data.local.db.entities.BookEntity
import me.joxquin.notivas.data.local.db.entities.NoteEntity
import me.joxquin.notivas.data.model.Book
import me.joxquin.notivas.data.model.Note
import me.joxquin.notivas.domain.books.BackupNote
import me.joxquin.notivas.domain.books.BookBackup
import me.joxquin.notivas.domain.books.wouldCreateCycle
import me.joxquin.notivas.util.AppDispatchers
import me.joxquin.notivas.util.DateTimeUtil

/**
 * Persistencia de Libros + Notas sobre Room 3 KMP.
 *
 * Los PDFs se copian a almacenamiento propio de la app (`books_pdfs`); nunca se guarda la URI original.
 * Borrar un libro borra en cascada sus notas y sus PDFs copiados; borrar una nota borra su PDF copiado.
 * Los enlaces del grafo NO se persisten; se derivan en tiempo de ejecución.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class BooksRepository(
    private val bookDao: BookDao,
    private val noteDao: NoteDao
) {
    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 64)
    private suspend fun notifyChanged() { changes.emit(Unit) }

    // ---------- Libros ----------

    fun observeBooks(): Flow<List<Book>> =
        merge(
            bookDao.observeAll(),
            changes.onStart { emit(Unit) }.flatMapLatest { flow { emit(bookDao.observeAll().first()) } }
        ).map { list -> list.map { it.toDomain() } }.distinctUntilChanged()

    suspend fun getBook(id: String): Book? = bookDao.getById(id)?.toDomain()

    suspend fun createBook(title: String): Book {
        val book = Book(
            id = newId(),
            title = title.trim(),
            createdAt = DateTimeUtil.nowEpochMillis()
        )
        bookDao.upsert(BookEntity.fromDomain(book))
        notifyChanged()
        return book
    }

    suspend fun renameBook(id: String, title: String): Book? {
        val existing = bookDao.getById(id) ?: return null
        val updated = existing.toDomain().copy(title = title.trim())
        bookDao.upsert(BookEntity.fromDomain(updated))
        notifyChanged()
        return updated
    }

    /** Borra el libro, sus notas (CASCADE + explícito) y sus PDFs copiados. */
    suspend fun deleteBook(id: String) {
        val notes = noteDao.getByBook(id)
        notes.forEach { note -> deletePdfFile(note.pdfPath) }
        noteDao.deleteByBook(id)
        bookDao.deleteById(id)
        notifyChanged()
    }

    // ---------- Notas ----------

    fun observeNotes(bookId: String): Flow<List<Note>> =
        merge(
            noteDao.observeByBook(bookId),
            changes.onStart { emit(Unit) }.flatMapLatest { flow { emit(noteDao.observeByBook(bookId).first()) } }
        ).map { list -> list.map { it.toDomain() } }.distinctUntilChanged()

    suspend fun getNotes(bookId: String): List<Note> =
        noteDao.getByBook(bookId).map { it.toDomain() }

    suspend fun getNote(id: String): Note? = noteDao.getById(id)?.toDomain()

    suspend fun createNote(bookId: String, title: String, content: String = ""): Note {
        val note = Note(
            id = newId(),
            bookId = bookId,
            title = title.trim(),
            content = content,
            pdfPath = null,
            pdfName = null,
            updatedAt = DateTimeUtil.nowEpochMillis()
        )
        noteDao.upsert(NoteEntity.fromDomain(note))
        notifyChanged()
        return note
    }

    /** Guarda título/contenido. Conserva `pdfPath`/`pdfName` existentes. */
    suspend fun updateNote(id: String, title: String, content: String): Note? {
        val existing = noteDao.getById(id) ?: return null
        val updated = existing.toDomain().copy(
            title = title.trim(),
            content = content,
            updatedAt = DateTimeUtil.nowEpochMillis()
        )
        noteDao.upsert(NoteEntity.fromDomain(updated))
        notifyChanged()
        return updated
    }

    suspend fun renameNote(id: String, title: String): Note? {
        val existing = noteDao.getById(id) ?: return null
        val updated = existing.toDomain().copy(
            title = title.trim(),
            updatedAt = DateTimeUtil.nowEpochMillis()
        )
        noteDao.upsert(NoteEntity.fromDomain(updated))
        notifyChanged()
        return updated
    }

    suspend fun deleteNote(id: String) {
        val existing = noteDao.getById(id) ?: return
        // Al borrar un padre, sus hijas NO se borran: vuelven a la carpeta (parentNoteId = null).
        noteDao.clearParentOfChildren(id)
        deletePdfFile(existing.pdfPath)
        noteDao.deleteById(id)
        notifyChanged()
    }


    /** Fija el padre de una nota (jerarquía). null = vuelve a la carpeta. Prohíbe ciclos; no permite otro libro. */
    suspend fun setParentNote(noteId: String, parentNoteId: String?): Note? {
        val existing = noteDao.getById(noteId) ?: return null

        if (parentNoteId != null) {
            if (parentNoteId == noteId) return null
            val parent = noteDao.getById(parentNoteId) ?: return null
            if (parent.bookId != existing.bookId) return null
            val all = noteDao.getByBook(existing.bookId).map { it.toDomain() }
            if (wouldCreateCycle(all, noteId, parentNoteId)) return null
        }

        val updated = existing.toDomain().copy(
            parentNoteId = parentNoteId,
            updatedAt = DateTimeUtil.nowEpochMillis()
        )
        noteDao.upsert(NoteEntity.fromDomain(updated))
        notifyChanged()
        return updated
    }

    // ---------- PDF adjunto ----------

    /** Copia `pdfBytes` a almacenamiento propio y enlaza la nota. Reemplaza un PDF previo. */
    suspend fun attachPdf(noteId: String, pdfBytes: ByteArray, pdfName: String): Note? {
        val existing = noteDao.getById(noteId) ?: return null
        val target = pdfFilePath(noteId)
        deletePdfFile(existing.pdfPath)
        if (!PlatformFileSystem.writeBytes(target, pdfBytes)) return null
        val updated = existing.toDomain().copy(
            pdfPath = target,
            pdfName = pdfName,
            updatedAt = DateTimeUtil.nowEpochMillis()
        )
        noteDao.upsert(NoteEntity.fromDomain(updated))
        notifyChanged()
        return updated
    }

    /** Quita el PDF adjunto y borra el archivo copiado. */
    suspend fun removePdf(noteId: String): Note? {
        val existing = noteDao.getById(noteId) ?: return null
        deletePdfFile(existing.pdfPath)
        val updated = existing.toDomain().copy(
            pdfPath = null,
            pdfName = null,
            updatedAt = DateTimeUtil.nowEpochMillis()
        )
        noteDao.upsert(NoteEntity.fromDomain(updated))
        notifyChanged()
        return updated
    }

    // ---------- Respaldo en Drive ----------

    /**
     * Construye un [BookBackup] con el libro, sus notas y sus PDFs (base64).
     * Devuelve null si el libro no existe.
     */
    @OptIn(ExperimentalEncodingApi::class)
    suspend fun exportBook(bookId: String): BookBackup? = withContext(AppDispatchers.IO) {
        val book = bookDao.getById(bookId)?.toDomain() ?: return@withContext null
        val notes = noteDao.getByBook(bookId).map { it.toDomain() }
        val backupNotes = notes.map { note ->
            val pdfBytes = note.pdfPath?.let { path ->
                try { PlatformFileSystem.readBytes(path) } catch (_: Throwable) { null }
            }
            BackupNote(
                sourceId = note.id,
                title = note.title,
                content = note.content,
                parentSourceId = note.parentNoteId,
                updatedAt = note.updatedAt,
                pdfName = note.pdfName,
                pdfBase64 = pdfBytes?.takeIf { it.isNotEmpty() }?.let { Base64.Default.encode(it) }
            )
        }
        BookBackup(
            bookTitle = book.title,
            bookCreatedAt = book.createdAt,
            exportedAt = DateTimeUtil.nowEpochMillis(),
            notes = backupNotes
        )
    }

    /**
     * Importa un [BookBackup] como un libro NUEVO (ids nuevos) y remapea la jerarquía.
     * Si algo falla, borra el libro a medias y devuelve null.
     */
    @OptIn(ExperimentalEncodingApi::class)
    suspend fun importBook(backup: BookBackup): Book? = withContext(AppDispatchers.IO) {
        val title = backup.bookTitle.trim().ifBlank { return@withContext null }
        val book = Book(
            id = newId(),
            title = title,
            createdAt = backup.bookCreatedAt.takeIf { it > 0L } ?: DateTimeUtil.nowEpochMillis()
        )
        bookDao.upsert(BookEntity.fromDomain(book))
        try {
            // 1. Nuevo id para cada nota (y mapa para remapear padres).
            val idMap = HashMap<String, String>(backup.notes.size * 2)
            for (n in backup.notes) {
                if (n.sourceId.isBlank() || n.sourceId in idMap) continue
                idMap[n.sourceId] = newId()
            }
            // Padres declarados en el respaldo, para descartar ciclos corruptos.
            val parentBySource = HashMap<String, String?>(backup.notes.size * 2)
            for (n in backup.notes) {
                if (n.sourceId.isNotBlank()) parentBySource[n.sourceId] = n.parentSourceId
            }
            fun safeParent(sourceId: String, parentSourceId: String?): Boolean {
                if (parentSourceId == null) return true
                val seen = mutableSetOf(sourceId)
                var current: String? = parentSourceId
                while (current != null) {
                    if (!seen.add(current)) return false
                    current = parentBySource[current]
                }
                return true
            }
            // 2. Insertar notas.
            for (n in backup.notes) {
                val newNoteId = idMap[n.sourceId] ?: continue
                val parentId = n.parentSourceId
                    ?.takeIf { safeParent(n.sourceId, it) }
                    ?.let { idMap[it] }
                    ?.takeIf { it != newNoteId }
                var pdfPath: String? = null
                var pdfName: String? = null
                val base64 = n.pdfBase64
                if (!base64.isNullOrBlank() && !n.pdfName.isNullOrBlank()) {
                    val bytes = try { Base64.Default.decode(base64) } catch (_: Throwable) { null }
                    val target = pdfFilePath(newNoteId)
                    val wrote = bytes != null && bytes.isNotEmpty() && PlatformFileSystem.writeBytes(target, bytes)
                    if (!wrote) {
                        // No dejar un libro incompleto: limpiar PDFs/notas ya insertados.
                        try { deleteBook(book.id) } catch (_: Throwable) { /* best-effort */ }
                        return@withContext null
                    }
                    pdfPath = target
                    pdfName = n.pdfName
                }
                val note = Note(
                    id = newNoteId,
                    bookId = book.id,
                    title = n.title,
                    content = n.content,
                    parentNoteId = parentId,
                    pdfPath = pdfPath,
                    pdfName = pdfName,
                    updatedAt = n.updatedAt.takeIf { it > 0L } ?: DateTimeUtil.nowEpochMillis()
                )
                noteDao.upsert(NoteEntity.fromDomain(note))
            }
            notifyChanged()
            book
        } catch (e: CancellationException) {
            try { deleteBook(book.id) } catch (_: Throwable) { /* best-effort */ }
            throw e
        } catch (e: Throwable) {
            // No dejar un libro a medias si el respaldo venía corrupto.
            try { deleteBook(book.id) } catch (_: Throwable) { /* best-effort */ }
            null
        }
    }

    // ---------- helpers ----------

    private fun newId(): String = Uuid.random().toString()

    private fun pdfDirectory(): String =
        FileStorageProvider.getAppDataDirectory().trimEnd('/') + "/books_pdfs"

    private fun pdfFilePath(noteId: String): String = pdfDirectory() + "/" + noteId + ".pdf"

    private suspend fun deletePdfFile(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            PlatformFileSystem.deleteFile(path)
        } catch (_: Throwable) {
            // best-effort: no bloquear el borrado de datos si el archivo no se puede quitar
        }
    }
}
