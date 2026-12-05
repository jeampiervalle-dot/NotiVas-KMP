package me.joxquin.notivas.domain.books

import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ZipArchiveReaderTest {

    @Test
    fun roundTripStoreZipPreservesFiles() {
        val backup = BookBackup(
            bookTitle = "Libro",
            notes = listOf(
                BackupNote(sourceId = "a", title = "Padre", content = "hola"),
                BackupNote(sourceId = "b", title = "Hija", content = "contenido", parentSourceId = "a", pdfName = "x.pdf", pdfBase64 = "JVBERi0xLjQ=")
            )
        )
        val zip = BookReadableExport.build(backup)
        val files = ZipArchiveReader.read(zip)
        val names = files.map { it.path }.toSet()
        assertTrue("README.md" in names)
        assertTrue("libro.notivas.json" in names)
        assertTrue(names.any { it.startsWith("Notas/") && it.endsWith(".md") })
        assertTrue(names.any { it.startsWith("adjuntos/") && it.endsWith(".pdf") })

        val json = files.first { it.path == "libro.notivas.json" }.bytes.decodeToString()
        val decoded = BookBackupJson.decode(json)
        requireNotNull(decoded)
        assertEquals("Libro", decoded.bookTitle)
        assertEquals(listOf("a", "b"), decoded.notes.map { it.sourceId })
        assertEquals("a", decoded.notes[1].parentSourceId)
        assertContentEquals(java.util.Base64.getDecoder().decode("JVBERi0xLjQ="), java.util.Base64.getDecoder().decode(decoded.notes[1].pdfBase64!!))
    }

    @Test
    fun deflateZipCreatedByJavaIsReadableOnJvm() {
        val bytes = "hola mundo"
        val zip = ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zos ->
                zos.setLevel(Deflater.DEFAULT_COMPRESSION)
                zos.putNextEntry(ZipEntry("nota.txt"))
                zos.write(bytes.toByteArray())
                zos.closeEntry()
            }
            out.toByteArray()
        }
        val files = ZipArchiveReader.read(zip)
        assertEquals(1, files.size)
        assertEquals("nota.txt", files[0].path)
        assertEquals(bytes, files[0].bytes.decodeToString())
    }

    @Test
    fun rejectsTraversalPath() {
        val zip = ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zos ->
                zos.putNextEntry(ZipEntry("../evil.txt"))
                zos.write("x".toByteArray())
                zos.closeEntry()
            }
            out.toByteArray()
        }
        assertFailsWith<Throwable> { ZipArchiveReader.read(zip) }
    }
}
