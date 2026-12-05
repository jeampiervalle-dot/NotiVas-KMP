package me.joxquin.notivas.util

import me.joxquin.notivas.data.local.PlatformFileSystem
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Web: lee el PDF desde IndexedDB, crea un Blob URL y lo abre en una pestaña nueva.
 * Revoca la URL después de un retardo para no cortar la carga del visor.
 */
@OptIn(ExperimentalEncodingApi::class)
actual object PlatformPdfOpener {
    actual suspend fun openPdf(path: String): Boolean {
        return runCatching {
            val bytes = PlatformFileSystem.readBytes(path) ?: return@runCatching false
            if (bytes.isEmpty()) return@runCatching false
            val base64 = Base64.Default.encode(bytes)
            openPdfBlob(base64)
            true
        }.getOrDefault(false)
    }
}

private fun openPdfBlob(base64: String): Unit = js(
    """{
        const binary = atob(base64);
        const len = binary.length;
        const bytes = new Uint8Array(len);
        for (let i = 0; i < len; i++) bytes[i] = binary.charCodeAt(i);
        const blob = new Blob([bytes], { type: 'application/pdf' });
        const url = URL.createObjectURL(blob);
        window.open(url, '_blank');
        setTimeout(() => URL.revokeObjectURL(url), 60000);
    }"""
)
