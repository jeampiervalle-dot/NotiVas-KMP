package me.joxquin.notivas.data.remote

import kotlin.test.Test
import kotlin.test.assertEquals

class GoogleDriveApiServiceTest {

    @Test
    fun filesInFolderQueryEscapesAndScopesToParent() {
        val query = filesInFolderQuery("abc'123")
        assertEquals("'abc\\'123' in parents and trashed = false", query)
    }

    @Test
    fun filterBySuffixKeepsOnlyRealSuffixMatches() {
        val files = listOf(
            GoogleDriveFile(id = "1", name = "Calculo-12345678.notivas.json"),
            GoogleDriveFile(id = "2", name = "Calculo-12345678.zip"),
            GoogleDriveFile(id = "3", name = ".notivas.json.backup")
        )

        val json = filterBySuffix(files, ".notivas.json")
        assertEquals(listOf("1"), json.map { it.id })

        val all = filterBySuffix(files, null)
        assertEquals(listOf("1", "2", "3"), all.map { it.id })
    }
}
