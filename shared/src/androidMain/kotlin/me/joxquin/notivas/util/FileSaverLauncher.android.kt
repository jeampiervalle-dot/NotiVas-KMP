package me.joxquin.notivas.util

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberFileSaver(mimeType: String): FileSaverLauncher {
    val context = LocalContext.current
    val pendingBytes = remember { mutableStateOf<ByteArray?>(null) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(mimeType)
    ) { uri: Uri? ->
        val payload = pendingBytes.value
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out -> out.write(payload) }
            }
        }
        pendingBytes.value = null
    }
    return remember(launcher) {
        FileSaverLauncher { name, bytes ->
            pendingBytes.value = bytes
            launcher.launch(name)
        }
    }
}
