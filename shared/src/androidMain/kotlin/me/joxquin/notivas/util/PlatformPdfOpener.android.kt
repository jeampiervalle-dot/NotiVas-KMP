package me.joxquin.notivas.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.withContext
import java.io.File
import java.lang.ref.WeakReference

actual object PlatformPdfOpener {

    private var contextRef: WeakReference<Context>? = null

    fun init(context: Context) {
        contextRef = WeakReference(context.applicationContext)
    }

    private fun contextOrThrow(): Context {
        return contextRef?.get()
            ?: error("PlatformPdfOpener no inicializado. Llama a PlatformPdfOpener.init(context) en Application/Activity.")
    }

    actual suspend fun openPdf(path: String): Boolean = withContext(AppDispatchers.IO) {
        runCatching {
            val context = contextOrThrow()
            val file = File(path)
            if (!file.exists()) return@runCatching false
            val authority = context.packageName + ".fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
