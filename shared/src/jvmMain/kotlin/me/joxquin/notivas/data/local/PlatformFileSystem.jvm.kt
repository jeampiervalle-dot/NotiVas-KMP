package me.joxquin.notivas.data.local

import java.io.File
import kotlinx.coroutines.withContext
import me.joxquin.notivas.util.AppDispatchers

actual object PlatformFileSystem {
    actual fun readString(filePath: String): String? {
        return try {
            val file = File(filePath)
            if (file.exists() && file.isFile) file.readText() else null
        } catch (_: Exception) {
            null
        }
    }

    actual fun writeString(filePath: String, content: String): Boolean {
        return try {
            val file = File(filePath)
            file.parentFile?.mkdirs()
            file.writeText(content)
            true
        } catch (_: Exception) {
            false
        }
    }

    actual suspend fun deleteFile(filePath: String): Boolean = withContext(AppDispatchers.IO) {
        try {
            val file = File(filePath)
            if (file.exists()) file.delete() else true
        } catch (_: Exception) {
            false
        }
    }

    actual suspend fun readBytes(filePath: String): ByteArray? = withContext(AppDispatchers.IO) {
        try {
            val file = File(filePath)
            if (file.exists() && file.isFile) file.readBytes() else null
        } catch (_: Exception) {
            null
        }
    }

    actual suspend fun writeBytes(filePath: String, content: ByteArray): Boolean = withContext(AppDispatchers.IO) {
        try {
            val file = File(filePath)
            file.parentFile?.mkdirs()
            file.writeBytes(content)
            true
        } catch (_: Exception) {
            false
        }
    }
}
