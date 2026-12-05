package me.joxquin.notivas.domain.books

/**
 * Lectura mínima de ZIP para importación local.
 *
 * Soporta STORE (método 0) en commonMain y DEFLATE (método 8) mediante [inflateRaw].
 * Rechaza rutas peligrosas y límites de tamaño para evitar zip bombs.
 */
object ZipArchiveReader {
    private const val EOCD_SIGNATURE = 0x06054b50
    private const val CENTRAL_SIGNATURE = 0x02014b50
    private const val LOCAL_SIGNATURE = 0x04034b50
    private const val METHOD_STORE = 0
    private const val METHOD_DEFLATE = 8
    private const val MAX_ENTRY_BYTES = 50L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 200L * 1024L * 1024L

    fun read(bytes: ByteArray): List<ReadableExportFile> {
        if (bytes.size < 22) error("ZIP inválido")
        val eocd = findEocd(bytes)
        val totalEntries = readU16(bytes, eocd + 10)
        val centralSize = readU32(bytes, eocd + 12)
        val centralOffset = readU32(bytes, eocd + 16).toInt()
        if (centralOffset < 0 || centralOffset + centralSize > bytes.size.toLong()) error("ZIP inválido")

        val out = ArrayList<ReadableExportFile>(totalEntries)
        var offset = centralOffset
        var totalUncompressed = 0L
        repeat(totalEntries) {
            if (offset + 46 > bytes.size) error("ZIP inválido")
            if (readU32(bytes, offset).toInt() != CENTRAL_SIGNATURE) error("ZIP inválido")
            val method = readU16(bytes, offset + 10)
            val compressedSize = readU32(bytes, offset + 20)
            val uncompressedSize = readU32(bytes, offset + 24)
            val nameLen = readU16(bytes, offset + 28)
            val extraLen = readU16(bytes, offset + 30)
            val commentLen = readU16(bytes, offset + 32)
            val localOffset = readU32(bytes, offset + 42).toInt()
            val nameStart = offset + 46
            val nameEnd = nameStart + nameLen
            if (nameEnd > bytes.size) error("ZIP inválido")
            val name = bytes.decodeToString(nameStart, nameEnd).normalizeZipPath()

            offset = nameEnd + extraLen + commentLen

            if (name.isEmpty() || name.endsWith("/")) return@repeat
            validatePath(name)
            if (uncompressedSize > MAX_ENTRY_BYTES) error("Archivo ZIP demasiado grande")
            totalUncompressed += uncompressedSize
            if (totalUncompressed > MAX_TOTAL_BYTES) error("ZIP demasiado grande")

            if (localOffset < 0 || localOffset + 30 > bytes.size) error("ZIP inválido")
            if (readU32(bytes, localOffset).toInt() != LOCAL_SIGNATURE) error("ZIP inválido")
            val localNameLen = readU16(bytes, localOffset + 26)
            val localExtraLen = readU16(bytes, localOffset + 28)
            val dataStart = localOffset + 30 + localNameLen + localExtraLen
            val dataEnd = dataStart + compressedSize.toInt()
            if (dataStart < 0 || dataEnd > bytes.size || dataEnd < dataStart) error("ZIP inválido")

            val data = bytes.copyOfRange(dataStart, dataEnd)
            val content = when (method) {
                METHOD_STORE -> data
                METHOD_DEFLATE -> inflateRaw(data, uncompressedSize.toInt())
                else -> error("Método ZIP no soportado")
            }
            if (content.size.toLong() != uncompressedSize) {
                // Algunos zips usan tamaños desconocidos; aceptar solo si coincide al ser razonable.
                if (uncompressedSize != 0L) error("ZIP inválido")
            }
            out += ReadableExportFile(path = name, bytes = content)
        }
        return out
    }

    private fun findEocd(bytes: ByteArray): Int {
        val min = maxOf(0, bytes.size - 65557)
        for (i in bytes.size - 22 downTo min) {
            if (readU32(bytes, i).toInt() == EOCD_SIGNATURE) return i
        }
        error("ZIP inválido")
    }

    private fun validatePath(name: String) {
        if (name.startsWith("/") || name.startsWith("\\") || name.contains("..") || name.contains(":")) {
            error("Ruta ZIP no permitida")
        }
    }

    private fun String.normalizeZipPath(): String =
        replace('\\', '/').trimStart('/').trim()

    private fun readU16(bytes: ByteArray, offset: Int): Int {
        if (offset + 2 > bytes.size) error("ZIP inválido")
        return (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun readU32(bytes: ByteArray, offset: Int): Long {
        if (offset + 4 > bytes.size) error("ZIP inválido")
        return (bytes[offset].toLong() and 0xFF) or
            ((bytes[offset + 1].toLong() and 0xFF) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFF) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFF) shl 24)
    }
}

internal expect fun inflateRaw(data: ByteArray, expectedSize: Int): ByteArray
