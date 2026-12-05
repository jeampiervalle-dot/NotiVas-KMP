package me.joxquin.notivas.domain.books

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Un archivo dentro del ZIP legible de un libro. */
data class ReadableExportFile(
    val path: String,
    val bytes: ByteArray
)

/**
 * Exportación legible de un [BookBackup] para abrir en cualquier PC sin la app.
 *
 * Genera un ZIP con:
 * - `README.md`: índice del libro con la jerarquía de notas.
 * - `Notas/NOMBRE.md`: una nota por archivo (título + contenido + enlace al PDF).
 * - `adjuntos/NOMBRE.pdf`: los PDFs originales, sin base64.
 *
 * El ZIP se escribe con compresión STORE (sin deflate), válido para cualquier descompresor.
 */
object BookReadableExport {

    @OptIn(ExperimentalEncodingApi::class)
    fun build(backup: BookBackup): ByteArray {
        val notes = backup.notes
        val usedPaths = HashSet<String>(notes.size * 3)

        // 1. Nombres únicos para las notas.
        val notePaths = HashMap<String, String>(notes.size * 2)
        notes.forEachIndexed { index, note ->
            val base = sanitizeFileName(note.title.ifBlank { note.sourceId.ifBlank { "nota-${index + 1}" } })
            notePaths[note.sourceId] = uniquePath("Notas/$base.md", usedPaths)
        }

        // 2. PDFs sueltos (decodificados desde el respaldo).
        val attachmentPaths = HashMap<String, String>(notes.size * 2)
        val attachmentFiles = mutableListOf<ReadableExportFile>()
        notes.forEachIndexed { index, note ->
            val encoded = note.pdfBase64 ?: return@forEachIndexed
            val bytes = try {
                Base64.Default.decode(encoded)
            } catch (_: Throwable) {
                null
            } ?: return@forEachIndexed
            if (bytes.isEmpty()) return@forEachIndexed
            val rawName = sanitizeFileName(note.pdfName ?: "adjunto-${index + 1}.pdf")
            val pdfName = if (rawName.lowercase().endsWith(".pdf")) rawName else "$rawName.pdf"
            val path = uniquePath(
                "adjuntos/${(index + 1).toString().padStart(2, '0')} - $pdfName",
                usedPaths
            )
            attachmentPaths[note.sourceId] = path
            attachmentFiles += ReadableExportFile(path, bytes)
        }

        // 3. Una nota Markdown por archivo.
        val noteFiles = notes.mapNotNull { note ->
            val path = notePaths[note.sourceId] ?: return@mapNotNull null
            ReadableExportFile(path, buildNoteMarkdown(note, attachmentPaths[note.sourceId]).encodeToByteArray())
        }

        // 4. Índice con la jerarquía y backup JSON restaurable.
        val readme = ReadableExportFile(
            "README.md",
            buildReadme(backup, notePaths).encodeToByteArray()
        )
        val backupJson = ReadableExportFile(
            "libro.notivas.json",
            BookBackupJson.encode(backup).encodeToByteArray()
        )

        return ZipArchiveWriter.build(listOf(readme, backupJson) + noteFiles + attachmentFiles)
    }

    private fun buildNoteMarkdown(note: BackupNote, attachmentPath: String?): String = buildString {
        append("# ").append(note.title.ifBlank { note.sourceId }).append("\n\n")
        val content = note.content.trimEnd()
        if (content.isNotEmpty()) {
            append(content).append("\n\n")
        }
        if (attachmentPath != null) {
            val name = attachmentPath.substringAfterLast('/')
            append('[').append(name).append("](<../").append(encodeLinkPath(attachmentPath)).append(">)\n")
        }
    }

    private fun buildReadme(backup: BookBackup, notePaths: Map<String, String>): String {
        val notes = backup.notes
        val byId = notes.associateBy { it.sourceId }
        val children = notes.groupBy { it.parentSourceId }
        val visited = HashSet<String>(notes.size * 2)
        val out = StringBuilder()

        out.append("# ").append(backup.bookTitle.ifBlank { "NotiVas" }).append("\n\n")

        fun link(note: BackupNote): String {
            val path = notePaths[note.sourceId] ?: return note.title
            val text = note.title.replace("[", "\\[").replace("]", "\\]")
            return "[$text](<${encodeLinkPath(path)}>)"
        }

        fun render(note: BackupNote, depth: Int) {
            if (!visited.add(note.sourceId)) return
            repeat(depth) { out.append("  ") }
            out.append("- ").append(link(note)).append('\n')
            children[note.sourceId]?.forEach { child -> render(child, depth + 1) }
        }

        // Raíces: sin padre o con un padre que no está en el respaldo.
        notes.filter { it.parentSourceId == null || byId[it.parentSourceId] == null }
            .forEach { render(it, 0) }

        // Cualquier nota no visitada (ciclo corrupto o id duplicado) se lista al final.
        val leftovers = notes.filter { it.sourceId !in visited }
        if (leftovers.isNotEmpty()) {
            out.append('\n')
            leftovers.forEach { render(it, 0) }
        }

        return out.toString()
    }

    /** Evita rutas repetidas añadiendo ` (2)`, ` (3)`, etc. */
    private fun uniquePath(path: String, used: MutableSet<String>): String {
        if (used.add(path.lowercase())) return path
        val slash = path.lastIndexOf('/')
        val dot = path.lastIndexOf('.')
        val hasExtension = dot > slash
        val base = if (hasExtension) path.substring(0, dot) else path
        val extension = if (hasExtension) path.substring(dot) else ""
        var counter = 2
        while (true) {
            val candidate = "$base ($counter)$extension"
            if (used.add(candidate.lowercase())) return candidate
            counter++
        }
    }

    /**
     * Codifica el destino de un enlace Markdown. `#` y `?` se interpretarían como fragmento o
     * query, así que se escapan junto con `%` para que el lector abra el archivo real.
     */
    private fun encodeLinkPath(path: String): String = buildString(path.length + 8) {
        for (ch in path) {
            when (ch) {
                '%' -> append("%25")
                '#' -> append("%23")
                '?' -> append("%3F")
                '<' -> append("%3C")
                '>' -> append("%3E")
                '\n', '\r' -> append(' ')
                else -> append(ch)
            }
        }
    }

    /** Nombres que Windows reserva para dispositivos; no se pueden extraer tal cual. */
    private val WINDOWS_RESERVED_NAMES: Set<String> =
        setOf("CON", "PRN", "AUX", "NUL") +
            (1..9).flatMap { listOf("COM$it", "LPT$it") }

    /** Nombre seguro para Windows, macOS y Linux (sin separadores ni caracteres reservados). */
    private fun sanitizeFileName(raw: String): String {
        var cleaned = raw.trim().map { ch ->
            when {
                ch == '/' || ch == '\\' || ch == ':' || ch == '*' || ch == '?' ||
                    ch == '"' || ch == '<' || ch == '>' || ch == '|' -> '_'
                ch.code < 32 -> '_'
                else -> ch
            }
        }.joinToString("")
            .trim()
        // Evita segmentos ".." que algunos descompresores tratan como navegación de rutas.
        while (cleaned.contains("..")) {
            cleaned = cleaned.replace("..", ".")
        }
        cleaned = cleaned.trimEnd('.').trim()
        if (cleaned.isBlank()) return "sin-titulo"
        // `AUX.md` sigue siendo un nombre reservado en Windows: se antepone un guion bajo.
        if (cleaned.substringBefore('.').trim().uppercase() in WINDOWS_RESERVED_NAMES) {
            cleaned = "_$cleaned"
        }
        return cleaned.take(80)
    }
}

/**
 * Escritor ZIP mínimo (método STORE) para multiplataforma.
 * No comprime: los PDFs ya vienen comprimidos y las notas son pequeñas.
 */
private object ZipArchiveWriter {

    private const val LOCAL_HEADER_SIGNATURE = 0x04034b50L
    private const val CENTRAL_HEADER_SIGNATURE = 0x02014b50L
    private const val END_OF_CENTRAL_DIRECTORY_SIGNATURE = 0x06054b50L
    private const val UTF8_FLAG = 0x0800
    private const val DOS_DATE_1980_01_01 = 0x21
    private const val VERSION = 20

    private class Entry(
        val name: ByteArray,
        val crc: Long,
        val size: Long,
        val offset: Long
    )

    fun build(files: List<ReadableExportFile>): ByteArray {
        val out = ByteSink()
        val entries = ArrayList<Entry>(files.size)

        for (file in files) {
            val name = file.path.replace('\\', '/').trimStart('/').encodeToByteArray()
            val crc = crc32(file.bytes)
            val offset = out.size.toLong()

            out.u32(LOCAL_HEADER_SIGNATURE)
            out.u16(VERSION)
            out.u16(UTF8_FLAG)
            out.u16(0) // STORE
            out.u16(0) // hora
            out.u16(DOS_DATE_1980_01_01)
            out.u32(crc)
            out.u32(file.bytes.size.toLong())
            out.u32(file.bytes.size.toLong())
            out.u16(name.size)
            out.u16(0)
            out.bytes(name)
            out.bytes(file.bytes)

            entries += Entry(name, crc, file.bytes.size.toLong(), offset)
        }

        val centralStart = out.size.toLong()
        for (entry in entries) {
            out.u32(CENTRAL_HEADER_SIGNATURE)
            out.u16(VERSION) // version made by
            out.u16(VERSION) // version needed
            out.u16(UTF8_FLAG)
            out.u16(0) // STORE
            out.u16(0) // hora
            out.u16(DOS_DATE_1980_01_01)
            out.u32(entry.crc)
            out.u32(entry.size)
            out.u32(entry.size)
            out.u16(entry.name.size)
            out.u16(0) // extra
            out.u16(0) // comentario
            out.u16(0) // disco inicial
            out.u16(0) // atributos internos
            out.u32(0) // atributos externos
            out.u32(entry.offset)
            out.bytes(entry.name)
        }

        val centralSize = out.size.toLong() - centralStart
        out.u32(END_OF_CENTRAL_DIRECTORY_SIGNATURE)
        out.u16(0)
        out.u16(0)
        out.u16(entries.size)
        out.u16(entries.size)
        out.u32(centralSize)
        out.u32(centralStart)
        out.u16(0)

        return out.toByteArray()
    }

    private fun crc32(bytes: ByteArray): Long {
        var crc = -1
        for (byte in bytes) {
            crc = CRC_TABLE[(crc xor byte.toInt()) and 0xFF] xor (crc ushr 8)
        }
        return crc.inv().toLong() and 0xFFFFFFFFL
    }

    private val CRC_TABLE: IntArray = IntArray(256) { n ->
        var c = n
        repeat(8) {
            c = if ((c and 1) != 0) 0xEDB88320.toInt() xor (c ushr 1) else c ushr 1
        }
        c
    }

    private class ByteSink(initialCapacity: Int = 16 * 1024) {
        private var buffer = ByteArray(initialCapacity)
        var size: Int = 0
            private set

        private fun ensure(extra: Int) {
            val needed = size + extra
            if (needed <= buffer.size) return
            var newSize = buffer.size
            while (newSize < needed) {
                newSize = if (newSize < 1 shl 20) newSize * 2 else newSize + (1 shl 20)
            }
            buffer = buffer.copyOf(newSize)
        }

        fun u16(value: Int) {
            ensure(2)
            buffer[size++] = (value and 0xFF).toByte()
            buffer[size++] = ((value ushr 8) and 0xFF).toByte()
        }

        fun u32(value: Long) {
            require(value in 0..0xFFFFFFFFL) { "ZIP entry too large" }
            ensure(4)
            buffer[size++] = (value and 0xFF).toByte()
            buffer[size++] = ((value ushr 8) and 0xFF).toByte()
            buffer[size++] = ((value ushr 16) and 0xFF).toByte()
            buffer[size++] = ((value ushr 24) and 0xFF).toByte()
        }

        fun bytes(value: ByteArray) {
            ensure(value.size)
            value.copyInto(buffer, destinationOffset = size)
            size += value.size
        }

        fun toByteArray(): ByteArray = buffer.copyOf(size)
    }
}
