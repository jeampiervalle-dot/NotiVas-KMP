package me.joxquin.notivas.ui.libros

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.joxquin.notivas.data.local.PreferencesManager
import me.joxquin.notivas.data.model.Book
import me.joxquin.notivas.data.model.Note
import me.joxquin.notivas.data.remote.GoogleDriveApiService
import me.joxquin.notivas.data.repository.BooksRepository
import me.joxquin.notivas.di.AppModule
import me.joxquin.notivas.domain.books.BookBackup
import me.joxquin.notivas.domain.books.BookBackupJson
import me.joxquin.notivas.domain.books.BookReadableExport

/**
 * ViewModel de la función "Libros" + notas Obsidian.
 *
 * No hay tabla de enlaces ni sintaxis `[[ ]]`; el grafo se deriva aparte (Fase 6).
 * PDF: copia a almacenamiento propio vía [BooksRepository]; nunca guarda la URI original.
 * Respaldo: sube/baja un JSON con notas + PDFs a Google Drive (`NotiVas/Libros`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BooksViewModel(
    private val repository: BooksRepository,
    private val drive: GoogleDriveApiService = AppModule.googleDriveApiService,
    private val preferences: PreferencesManager = AppModule.preferencesManager
) : ViewModel() {

    // ---------- Libros ----------

    val books: StateFlow<List<Book>> = repository.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedBook = MutableStateFlow<Book?>(null)
    val selectedBook: StateFlow<Book?> = _selectedBook.asStateFlow()

    private val _selectedBookId = MutableStateFlow<String?>(null)

    /** Notas del libro seleccionado, reactivas. */
    val notes: StateFlow<List<Note>> = _selectedBookId
        .flatMapLatest { bookId ->
            if (bookId == null) flowOf(emptyList()) else repository.observeNotes(bookId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectBook(bookId: String?) {
        _selectedBookId.value = bookId
        viewModelScope.launch {
            _selectedBook.value = bookId?.let { repository.getBook(it) }
        }
    }

    // ---------- Nota seleccionada ----------

    private val _selectedNote = MutableStateFlow<Note?>(null)
    val selectedNote: StateFlow<Note?> = _selectedNote.asStateFlow()

    fun selectNote(noteId: String?) {
        viewModelScope.launch {
            _selectedNote.value = noteId?.let { repository.getNote(it) }
        }
    }

    // ---------- Operaciones de libro ----------

    fun createBook(title: String, onCreated: (Book) -> Unit = {}) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val created = repository.createBook(title)
            onCreated(created)
        }
    }

    fun renameBook(id: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { repository.renameBook(id, title) }
    }

    fun deleteBook(id: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteBook(id)
            onDeleted()
        }
    }

    // ---------- Operaciones de nota ----------

    fun createNote(title: String, content: String = "", onCreated: (Note) -> Unit = {}) {
        val bookId = _selectedBookId.value ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            val created = repository.createNote(bookId, title, content)
            onCreated(created)
        }
    }

    fun updateNote(id: String, title: String, content: String) {
        viewModelScope.launch {
            val updated = repository.updateNote(id, title, content)
            if (updated != null && _selectedNote.value?.id == id) _selectedNote.value = updated
        }
    }

    fun renameNote(id: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val updated = repository.renameNote(id, title)
            if (updated != null && _selectedNote.value?.id == id) _selectedNote.value = updated
        }
    }

    fun deleteNote(id: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteNote(id)
            onDeleted()
        }
    }

    // ---------- Jerarquía (Enlazar nota / Quitar enlace) ----------

    /** Enlaza B como hija de A (A -> B). null = quitar enlace (B vuelve a la carpeta). Mueve si B ya tiene padre. */
    fun setParentNote(noteId: String, parentNoteId: String?, onDone: (Note?) -> Unit = {}) {
        viewModelScope.launch {
            val updated = try { repository.setParentNote(noteId, parentNoteId) } catch (_: Throwable) { null }
            if (updated != null && _selectedNote.value?.id == noteId) _selectedNote.value = updated
            onDone(updated)
        }
    }

    // ---------- PDF adjunto ----------

    private val _pdfOp = MutableStateFlow(PdfOpState())
    val pdfOp: StateFlow<PdfOpState> = _pdfOp.asStateFlow()

    fun clearPdfError() {
        _pdfOp.value = _pdfOp.value.copy(error = null)
    }

    fun attachPdf(noteId: String, pdfBytes: ByteArray, pdfName: String, onDone: (Note?) -> Unit = {}) {
        if (_pdfOp.value.isAttaching) return
        if (pdfBytes.size > MAX_PDF_BYTES) {
            _pdfOp.value = _pdfOp.value.copy(error = PdfOpError.TooLarge)
            onDone(null)
            return
        }
        viewModelScope.launch {
            _pdfOp.value = PdfOpState(isAttaching = true)
            // Defensivo: adjuntar PDF NUNCA debe cerrar el módulo ni limpiar la nota seleccionada.
            val updated = try {
                repository.attachPdf(noteId, pdfBytes, pdfName)
            } catch (_: Throwable) {
                null
            }
            if (updated != null) {
                _selectedNote.value = updated
                _pdfOp.value = PdfOpState()
            } else {
                _pdfOp.value = PdfOpState(error = PdfOpError.AttachFailed)
            }
            onDone(updated)
        }
    }

    fun removePdf(noteId: String, onDone: (Note?) -> Unit = {}) {
        viewModelScope.launch {
            val updated = repository.removePdf(noteId)
            _selectedNote.value = updated ?: _selectedNote.value
            onDone(updated)
        }
    }

    // ---------- Respaldo en Google Drive ----------

    /** Indica si hay una cuenta de Drive vinculada (puede requerir refresco de token). */
    val isDriveConnected: StateFlow<Boolean> = preferences.googleDriveConnected
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            preferences.isGoogleDriveConnected()
        )

    private val _driveBackup = MutableStateFlow(DriveBackupState())
    val driveBackup: StateFlow<DriveBackupState> = _driveBackup.asStateFlow()

    /** Guarda el token obtenido por el selector de Google y recarga la lista de respaldos. */
    fun saveDriveAuth(accessToken: String, refreshToken: String?, email: String?) {
        viewModelScope.launch {
            try {
                preferences.saveGoogleDriveTokens(accessToken, refreshToken, email)
            } catch (_: Throwable) {
                // Si falla el guardado, el respaldo fallará con "sin conexión"; no hay más que hacer aquí.
            }
            refreshBackups()
        }
    }

    /** Lista los respaldos disponibles en `NotiVas/Libros`. */
    fun refreshBackups(silent: Boolean = false) {
        if (_driveBackup.value.phase == DriveBackupPhase.Loading) return
        viewModelScope.launch {
            if (!silent) {
                _driveBackup.value = _driveBackup.value.copy(phase = DriveBackupPhase.Loading, restoredBookTitle = null)
            }
            val files = try {
                if (!drive.hasValidAuth()) {
                    if (!silent) _driveBackup.value = _driveBackup.value.copy(phase = DriveBackupPhase.NotConnected)
                    return@launch
                }
                val folder = drive.findBackupFolder()
                if (folder == null) emptyList() else drive.listFiles(folder.id, BookBackup.FILE_SUFFIX)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                if (!silent) _driveBackup.value = _driveBackup.value.copy(phase = DriveBackupPhase.Failed)
                return@launch
            }
            _driveBackup.value = _driveBackup.value.copy(
                phase = if (silent) _driveBackup.value.phase else DriveBackupPhase.Idle,
                backups = files.map { file ->
                    DriveBackupEntry(
                        fileId = file.id,
                        fileName = file.name,
                        displayName = friendlyBackupName(file.name),
                        modifiedTime = file.modifiedTime
                    )
                }
            )
        }
    }

    /** Sube (o actualiza) el respaldo del libro indicado con sus notas y PDFs. */
    fun backupBook(bookId: String) {
        if (_driveBackup.value.phase == DriveBackupPhase.Uploading ||
            _driveBackup.value.phase == DriveBackupPhase.Restoring
        ) return
        viewModelScope.launch {
            _driveBackup.value = _driveBackup.value.copy(phase = DriveBackupPhase.Uploading, restoredBookTitle = null)
            val outcome = try {
                if (!drive.hasValidAuth()) {
                    _driveBackup.value = _driveBackup.value.copy(phase = DriveBackupPhase.NotConnected)
                    return@launch
                }
                performBackup(bookId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                BackupOutcome.Failed
            }
            when (outcome) {
                BackupOutcome.Failed -> {
                    _driveBackup.value = _driveBackup.value.copy(phase = DriveBackupPhase.Failed)
                }
                BackupOutcome.Full, BackupOutcome.Partial -> {
                    try { preferences.updateGoogleDriveLastSync() } catch (_: Throwable) { }
                    _driveBackup.value = _driveBackup.value.copy(
                        phase = if (outcome == BackupOutcome.Full) {
                            DriveBackupPhase.Uploaded
                        } else {
                            DriveBackupPhase.UploadedPartial
                        }
                    )
                    refreshBackups(silent = true)
                }
            }
        }
    }

    /** Sube el JSON restaurable y, aparte, el ZIP legible (Markdown + PDFs). */
    private suspend fun performBackup(bookId: String): BackupOutcome {
        val backup = repository.exportBook(bookId) ?: return BackupOutcome.Failed
        val folder = drive.getOrCreateBackupFolder() ?: return BackupOutcome.Failed
        val idSuffix = backupIdSuffix(bookId)

        val jsonOk = uploadOrUpdate(
            folderId = folder.id,
            fileName = backupFileName(backup.bookTitle, bookId),
            idSuffix = idSuffix,
            extension = BookBackup.FILE_SUFFIX,
            bytes = BookBackupJson.encode(backup).encodeToByteArray(),
            mimeType = GoogleDriveApiService.MIME_TYPE_JSON
        )
        if (!jsonOk) return BackupOutcome.Failed

        val zipBytes = try {
            BookReadableExport.build(backup)
        } catch (_: Throwable) {
            null
        }
        val zipOk = zipBytes != null && uploadOrUpdate(
            folderId = folder.id,
            fileName = readableFileName(backup.bookTitle, bookId),
            idSuffix = idSuffix,
            extension = ".zip",
            bytes = zipBytes,
            mimeType = GoogleDriveApiService.MIME_TYPE_ZIP
        )
        return if (zipOk) BackupOutcome.Full else BackupOutcome.Partial
    }

    private suspend fun uploadOrUpdate(
        folderId: String,
        fileName: String,
        idSuffix: String,
        extension: String,
        bytes: ByteArray,
        mimeType: String
    ): Boolean {
        val existing = drive.listFiles(folderId, extension)
            .firstOrNull { it.name.endsWith("-$idSuffix$extension") }
        return if (existing != null) {
            val updated = drive.updateFileContent(existing.id, bytes, mimeType)
            if (updated && existing.name != fileName) {
                drive.renameFile(existing.id, fileName)
            }
            updated
        } else {
            drive.uploadFile(fileName, folderId, bytes, mimeType) != null
        }
    }

    /** Descarga un respaldo de Drive y lo importa como un libro nuevo. */
    fun restoreBackup(fileId: String) {
        if (_driveBackup.value.phase == DriveBackupPhase.Uploading ||
            _driveBackup.value.phase == DriveBackupPhase.Restoring
        ) return
        viewModelScope.launch {
            _driveBackup.value = _driveBackup.value.copy(phase = DriveBackupPhase.Restoring, restoredBookTitle = null)
            try {
                if (!drive.hasValidAuth()) {
                    _driveBackup.value = _driveBackup.value.copy(phase = DriveBackupPhase.NotConnected)
                    return@launch
                }
                val bytes = drive.downloadFileBytes(fileId)
                val backup = bytes?.decodeToString()?.let { BookBackupJson.decode(it) }
                val book = backup?.let { repository.importBook(it) }
                if (book == null) {
                    _driveBackup.value = _driveBackup.value.copy(phase = DriveBackupPhase.Failed)
                } else {
                    _driveBackup.value = _driveBackup.value.copy(
                        phase = DriveBackupPhase.Restored,
                        restoredBookTitle = book.title
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _driveBackup.value = _driveBackup.value.copy(phase = DriveBackupPhase.Failed)
            }
        }
    }

    // ---------- Exportar / importar archivo local ----------

    private val _fileTransfer = MutableStateFlow(FileTransferState())
    val fileTransfer: StateFlow<FileTransferState> = _fileTransfer.asStateFlow()

    fun clearFileTransfer() { _fileTransfer.value = FileTransferState() }

    suspend fun exportBookJson(bookId: String): Pair<String, ByteArray>? {
        val backup = repository.exportBook(bookId) ?: return null
        val name = "${safeBookTitle(backup.bookTitle)}-${backupIdSuffix(bookId)}${BookBackup.FILE_SUFFIX}"
        return name to BookBackupJson.encode(backup).encodeToByteArray()
    }

    suspend fun exportBookZip(bookId: String): Pair<String, ByteArray>? {
        val backup = repository.exportBook(bookId) ?: return null
        val name = "${safeBookTitle(backup.bookTitle)}-${backupIdSuffix(bookId)}.zip"
        val bytes = BookReadableExport.build(backup)
        return name to bytes
    }

    fun importBookFromJsonText(text: String) {
        if (_fileTransfer.value.phase == FileTransferPhase.Working) return
        viewModelScope.launch {
            _fileTransfer.value = FileTransferState(phase = FileTransferPhase.Working)
            val result = runCatching {
                val clean = text.removePrefix("﻿").trim()
                require(clean.isNotBlank()) { "empty" }
                val backup = BookBackupJson.decode(clean) ?: error("invalid")
                repository.importBook(backup) ?: error("import")
            }
            _fileTransfer.value = result.fold(
                onSuccess = { FileTransferState(phase = FileTransferPhase.Success, bookTitle = it.title) },
                onFailure = { FileTransferState(phase = FileTransferPhase.Error) }
            )
        }
    }

    fun importBookFromZipBytes(bytes: ByteArray, fallbackName: String) {
        if (_fileTransfer.value.phase == FileTransferPhase.Working) return
        viewModelScope.launch {
            _fileTransfer.value = FileTransferState(phase = FileTransferPhase.Working)
            val result = runCatching {
                val files = me.joxquin.notivas.domain.books.ZipArchiveReader.read(bytes)
                val backupEntry = files.firstOrNull { it.path.endsWith(BookBackup.FILE_SUFFIX) || it.path == "libro.notivas.json" }
                val backup = if (backupEntry != null) {
                    BookBackupJson.decode(backupEntry.bytes.decodeToString()) ?: error("invalid")
                } else {
                    buildBackupFromLooseZip(files, fallbackName)
                }
                repository.importBook(backup) ?: error("import")
            }
            _fileTransfer.value = result.fold(
                onSuccess = { FileTransferState(phase = FileTransferPhase.Success, bookTitle = it.title) },
                onFailure = { FileTransferState(phase = FileTransferPhase.Error) }
            )
        }
    }

    /**
     * Nombre de archivo seguro para Drive: sin comillas ni barras (romperían el JSON de metadatos),
     * con un sufijo corto del id para no pisar libros con el mismo título.
     */
    private fun backupFileName(title: String, bookId: String): String =
        "${safeBookTitle(title)}-${backupIdSuffix(bookId)}${BookBackup.FILE_SUFFIX}"

    private fun readableFileName(title: String, bookId: String): String =
        "${safeBookTitle(title)}-${backupIdSuffix(bookId)}.zip"

    private fun safeBookTitle(title: String): String =
        title.trim()
            .map { ch -> if (ch.isLetterOrDigit() || ch == ' ' || ch == '-' || ch == '_') ch else '_' }
            .joinToString("")
            .trim()
            .trim('_')
            .ifBlank { "libro" }
            .take(60)

    private fun backupIdSuffix(bookId: String): String =
        bookId.filter { it.isLetterOrDigit() }.takeLast(8).ifBlank { "libro" }

    /** Quita el sufijo técnico del id para mostrar solo el título del libro. */
    private fun friendlyBackupName(fileName: String): String {
        val base = fileName.removeSuffix(BookBackup.FILE_SUFFIX)
        val dash = base.lastIndexOf('-')
        if (dash > 0) {
            val suffix = base.substring(dash + 1)
            if (suffix.length == 8 && suffix.all { it.isLetterOrDigit() }) {
                return base.substring(0, dash)
            }
        }
        return base
    }
}

/** Fase actual de la operación de respaldo/restauración en Drive. */
enum class DriveBackupPhase {
    Idle,
    Loading,
    Uploading,
    Restoring,
    Uploaded,
    UploadedPartial,
    Restored,
    NotConnected,
    Failed
}

/** Un respaldo disponible en la carpeta `NotiVas/Libros` de Drive. */
data class DriveBackupEntry(
    val fileId: String,
    val fileName: String,
    val displayName: String,
    val modifiedTime: String?
)

/** Estado observable de la hoja de respaldos. */
data class DriveBackupState(
    val phase: DriveBackupPhase = DriveBackupPhase.Idle,
    val backups: List<DriveBackupEntry> = emptyList(),
    val restoredBookTitle: String? = null
)

/** Resultado interno de subir el JSON y el ZIP legible. */
private enum class BackupOutcome { Full, Partial, Failed }

data class PdfOpState(
    val isAttaching: Boolean = false,
    val error: PdfOpError? = null
)

enum class PdfOpError { AttachFailed, TooLarge }

private const val MAX_PDF_BYTES: Int = 25 * 1024 * 1024

data class FileTransferState(
    val phase: FileTransferPhase = FileTransferPhase.Idle,
    val bookTitle: String? = null
)

enum class FileTransferPhase { Idle, Working, Success, Error }

private fun buildBackupFromLooseZip(files: List<me.joxquin.notivas.domain.books.ReadableExportFile>, fallbackName: String): BookBackup {
    val title = fallbackName.removeSuffix(".zip").removeSuffix(".ZIP").ifBlank { "Libro importado" }
    val notes = mutableListOf<me.joxquin.notivas.domain.books.BackupNote>()
    val folderIds = linkedMapOf<String, String>()

    fun folderId(path: String): String = folderIds.getOrPut(path) {
        "folder:${folderIds.size + 1}:${path.lowercase()}"
    }

    val textFiles = files.filter { it.path.endsWith(".md", true) || it.path.endsWith(".txt", true) }
    for (file in textFiles) {
        val normalized = file.path.replace('\\', '/')
        val parts = normalized.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) continue
        val fileName = parts.last()
        if (fileName.equals("README.md", true)) continue
        val parentPath = parts.dropLast(1).joinToString("/")
        val parentSourceId = if (parentPath.isBlank()) null else folderId(parentPath)
        if (parentSourceId != null && notes.none { it.sourceId == parentSourceId }) {
            notes += me.joxquin.notivas.domain.books.BackupNote(
                sourceId = parentSourceId,
                title = parts.dropLast(1).last().ifBlank { "Carpeta" },
                content = ""
            )
        }
        val noteTitle = fileName.substringBeforeLast('.').ifBlank { fileName }
        notes += me.joxquin.notivas.domain.books.BackupNote(
            sourceId = "note:${normalized.lowercase()}",
            title = noteTitle,
            content = runCatching { file.bytes.decodeToString() }.getOrDefault(""),
            parentSourceId = parentSourceId
        )
    }

    val pdfFiles = files.filter { it.path.endsWith(".pdf", true) }
    for (file in pdfFiles) {
        val normalized = file.path.replace('\\', '/')
        val parts = normalized.split('/').filter { it.isNotBlank() }
        val fileName = parts.lastOrNull() ?: continue
        val base = fileName.substringBeforeLast('.')
        val target = notes.firstOrNull { it.title.equals(base, true) && it.pdfBase64 == null }
        val encoded = kotlin.io.encoding.Base64.Default.encode(file.bytes)
        if (target != null) {
            val idx = notes.indexOf(target)
            notes[idx] = target.copy(pdfName = fileName, pdfBase64 = encoded)
        } else {
            val parentPath = parts.dropLast(1).joinToString("/")
            val parentSourceId = if (parentPath.isBlank()) null else folderId(parentPath)
            if (parentSourceId != null && notes.none { it.sourceId == parentSourceId }) {
                notes += me.joxquin.notivas.domain.books.BackupNote(
                    sourceId = parentSourceId,
                    title = parts.dropLast(1).last().ifBlank { "Carpeta" },
                    content = ""
                )
            }
            notes += me.joxquin.notivas.domain.books.BackupNote(
                sourceId = "pdf:${normalized.lowercase()}",
                title = "Adjunto: $base",
                content = "",
                parentSourceId = parentSourceId,
                pdfName = fileName,
                pdfBase64 = encoded
            )
        }
    }

    if (notes.isEmpty()) error("empty zip")
    return BookBackup(bookTitle = title, notes = notes)
}
