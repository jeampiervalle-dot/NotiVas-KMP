package me.joxquin.notivas.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
@Composable
actual fun rememberFileSaver(mimeType: String): FileSaverLauncher {
    return remember(mimeType) {
        FileSaverLauncher { suggestedName, payload ->
            val base64 = Base64.Default.encode(payload)
            saveBytesDownload(suggestedName, mimeType, base64)
        }
    }
}

private fun saveBytesDownload(fileName: String, mimeType: String, base64: String): Unit = js(
    """{
        const binary = atob(base64);
        const len = binary.length;
        const bytes = new Uint8Array(len);
        for (let i = 0; i < len; i++) bytes[i] = binary.charCodeAt(i);
        const blob = new Blob([bytes], { type: mimeType });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = fileName;
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    }"""
)
