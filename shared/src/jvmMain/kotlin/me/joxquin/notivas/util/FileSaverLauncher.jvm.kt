package me.joxquin.notivas.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

@Composable
actual fun rememberFileSaver(mimeType: String): FileSaverLauncher {
    return remember(mimeType) {
        FileSaverLauncher { suggestedName, payload ->
            runCatching {
                val chooser = JFileChooser().apply {
                    selectedFile = File(suggestedName)
                    val ext = suggestedName.substringAfterLast('.', "")
                    if (ext.isNotBlank()) {
                        fileFilter = FileNameExtensionFilter(ext.uppercase(), ext)
                    }
                }
                val result = chooser.showSaveDialog(null)
                if (result == JFileChooser.APPROVE_OPTION) {
                    chooser.selectedFile.writeBytes(payload)
                }
            }
        }
    }
}
