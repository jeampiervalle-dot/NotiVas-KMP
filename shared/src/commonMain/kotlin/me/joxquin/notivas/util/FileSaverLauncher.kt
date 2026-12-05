package me.joxquin.notivas.util

import androidx.compose.runtime.Composable

class FileSaverLauncher(
    private val onSave: (String, ByteArray) -> Unit
) {
    fun save(fileName: String, bytes: ByteArray) = onSave(fileName, bytes)
}

@Composable
expect fun rememberFileSaver(mimeType: String): FileSaverLauncher
