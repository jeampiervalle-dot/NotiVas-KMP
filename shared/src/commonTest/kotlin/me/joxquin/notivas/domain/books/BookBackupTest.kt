package me.joxquin.notivas.domain.books

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BookBackupTest {

    @Test
    fun encodeDecodeRoundTripKeepsNotesHierarchyAndPdf() {
        val backup = BookBackup(
            bookTitle = "Cálculo",
            bookCreatedAt = 1_700_000_000_000L,
            exportedAt = 1_700_000_100_000L,
            notes = listOf(
                BackupNote(
                    sourceId = "a",
                    title = "Derivadas",
                    content = "Contenido",
                    updatedAt = 10L
                ),
                BackupNote(
                    sourceId = "b",
                    title = "Reglas",
                    content = "Regla de la cadena",
                    parentSourceId = "a",
                    updatedAt = 20L,
                    pdfName = "reglas.pdf",
                    pdfBase64 = "JVBERi0xLjQK"
                )
            )
        )

        val decoded = BookBackupJson.decode(BookBackupJson.encode(backup))

        assertEquals(backup, decoded)
        assertEquals("a", decoded?.notes?.get(1)?.parentSourceId)
        assertEquals("JVBERi0xLjQK", decoded?.notes?.get(1)?.pdfBase64)
    }

    @Test
    fun decodeReturnsNullForInvalidJson() {
        assertNull(BookBackupJson.decode("{not json"))
        assertNull(BookBackupJson.decode(""))
    }

    @Test
    fun decodeIgnoresUnknownFields() {
        val json = """
            {"schemaVersion":1,"bookTitle":"Libro","notes":[],"futureField":true}
        """.trimIndent()
        val decoded = BookBackupJson.decode(json)
        assertEquals("Libro", decoded?.bookTitle)
        assertTrue(decoded?.notes?.isEmpty() == true)
    }
}
