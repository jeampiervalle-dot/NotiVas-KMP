package me.joxquin.notivas.domain.books

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BookReadableExportTest {

    @OptIn(ExperimentalEncodingApi::class)
    @Test
    fun zipContainsReadmeNotesHierarchyAndLoosePdfs() {
        val pdf = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x34)
        val backup = BookBackup(
            bookTitle = "Cálculo",
            notes = listOf(
                BackupNote(
                    sourceId = "a",
                    title = "Derivadas",
                    content = "Contenido del padre",
                    pdfName = "derivadas.pdf",
                    pdfBase64 = Base64.Default.encode(pdf)
                ),
                BackupNote(
                    sourceId = "b",
                    title = "Regla de la cadena",
                    content = "Contenido de la hija",
                    parentSourceId = "a"
                )
            )
        )

        val entries = unzip(BookReadableExport.build(backup))

        val readme = entries.getValue("README.md").decodeToString()
        assertTrue(readme.startsWith("# Cálculo"))
        assertTrue(readme.contains("[Derivadas](<Notas/Derivadas.md>)"))
        assertTrue(readme.contains("  - [Regla de la cadena](<Notas/Regla de la cadena.md>)"))

        val parent = entries.getValue("Notas/Derivadas.md").decodeToString()
        assertTrue(parent.startsWith("# Derivadas"))
        assertTrue(parent.contains("Contenido del padre"))
        assertTrue(parent.contains("../adjuntos/01 - derivadas.pdf"))

        val child = entries.getValue("Notas/Regla de la cadena.md").decodeToString()
        assertTrue(child.contains("Contenido de la hija"))

        val pdfEntry = entries.entries.first { it.key.startsWith("adjuntos/") && it.key.endsWith(".pdf") }
        assertContentEquals(pdf, pdfEntry.value)
    }

    @Test
    fun duplicateTitlesAndUnsafePdfNamesGetUniqueSafePaths() {
        val backup = BookBackup(
            bookTitle = "Libro",
            notes = listOf(
                BackupNote(sourceId = "1", title = "Nota", content = "uno"),
                BackupNote(sourceId = "2", title = "Nota", content = "dos"),
                BackupNote(
                    sourceId = "3",
                    title = "Nota",
                    content = "tres",
                    pdfName = "../secreto.pdf",
                    pdfBase64 = "JVBERi0xLjQK"
                )
            )
        )

        val entries = unzip(BookReadableExport.build(backup))

        assertTrue(entries.containsKey("Notas/Nota.md"))
        assertTrue(entries.containsKey("Notas/Nota (2).md"))
        assertTrue(entries.containsKey("Notas/Nota (3).md"))
        val pdfPath = entries.keys.first { it.startsWith("adjuntos/") }
        assertFalse(pdfPath.contains(".."))
        assertFalse(pdfPath.contains("/secreto"))
    }

    @Test
    fun emptyBookStillProducesValidZipWithReadmeAndBackupJson() {
        val entries = unzip(BookReadableExport.build(BookBackup(bookTitle = "Vacío")))
        assertEquals(setOf("README.md", "libro.notivas.json"), entries.keys)
        assertTrue(entries.getValue("README.md").decodeToString().contains("Vacío"))
        assertTrue(entries.getValue("libro.notivas.json").decodeToString().contains("Vacío"))
    }

    @Test
    fun utf8FileNamesSurviveTheZip() {
        val backup = BookBackup(
            bookTitle = "Libro",
            notes = listOf(BackupNote(sourceId = "a", title = "Programación y ñandú", content = "x"))
        )
        val entries = unzip(BookReadableExport.build(backup))
        assertTrue(entries.containsKey("Notas/Programación y ñandú.md"))
    }

    @Test
    fun markdownLinksEncodeHashAndReservedWindowsNamesAreSafe() {
        val backup = BookBackup(
            bookTitle = "Libro",
            notes = listOf(
                BackupNote(sourceId = "a", title = "Tema #1", content = "x"),
                BackupNote(
                    sourceId = "b",
                    title = "AUX",
                    content = "ver",
                    pdfName = "CON.pdf",
                    pdfBase64 = "JVBERi0xLjQK"
                )
            )
        )

        val entries = unzip(BookReadableExport.build(backup))

        val readme = entries.getValue("README.md").decodeToString()
        assertTrue(readme.contains("Notas/Tema %231.md"))
        assertFalse(readme.contains("Notas/Tema #1.md"))

        assertTrue(entries.containsKey("Notas/Tema #1.md"))
        assertTrue(entries.keys.any { it == "Notas/_AUX.md" || it.startsWith("Notas/_AUX") })

        val aux = entries.entries.first { it.key.startsWith("Notas/_AUX") }.value.decodeToString()
        assertTrue(aux.contains("../adjuntos/"))
        assertFalse(aux.contains("CON.pdf](<../adjuntos/01 - CON.pdf>)"))
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                out[entry.name] = zip.readBytes()
            }
        }
        return out
    }
}
