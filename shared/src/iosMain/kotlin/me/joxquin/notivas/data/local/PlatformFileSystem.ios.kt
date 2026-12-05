package me.joxquin.notivas.data.local

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.withContext
import me.joxquin.notivas.util.AppDispatchers
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile

@OptIn(ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
actual object PlatformFileSystem {
    actual fun readString(filePath: String): String? {
        return try {
            val fileManager = NSFileManager.defaultManager
            if (!fileManager.fileExistsAtPath(filePath)) return null
            val data = NSData.dataWithContentsOfFile(filePath) ?: return null
            NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString()
        } catch (_: Exception) {
            null
        }
    }

    actual fun writeString(filePath: String, content: String): Boolean {
        return try {
            val nsStr = content as NSString
            val data = nsStr.dataUsingEncoding(NSUTF8StringEncoding) ?: return false
            data.writeToFile(filePath, true)
        } catch (_: Exception) {
            false
        }
    }

    actual suspend fun deleteFile(filePath: String): Boolean = withContext(AppDispatchers.IO) {
        try {
            val fileManager = NSFileManager.defaultManager
            if (fileManager.fileExistsAtPath(filePath)) {
                fileManager.removeItemAtPath(filePath, null)
            } else {
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    actual suspend fun readBytes(filePath: String): ByteArray? = withContext(AppDispatchers.IO) {
        try {
            val fileManager = NSFileManager.defaultManager
            if (!fileManager.fileExistsAtPath(filePath)) return@withContext null
            val data = NSData.dataWithContentsOfFile(filePath) ?: return@withContext null
            val length = data.length.toInt()
            if (length == 0) return@withContext ByteArray(0)
            val out = ByteArray(length)
            out.usePinned { pinned ->
                platform.posix.memcpy(pinned.addressOf(0), data.bytes, data.length)
            }
            out
        } catch (_: Throwable) {
            null
        }
    }

    actual suspend fun writeBytes(filePath: String, content: ByteArray): Boolean = withContext(AppDispatchers.IO) {
        try {
            val data = if (content.isEmpty()) {
                NSData.create(bytes = null, length = 0u)
            } else {
                content.usePinned { pinned ->
                    NSData.create(bytes = pinned.addressOf(0), length = content.size.toULong())
                }
            }
            val parent = filePath.substringBeforeLast('/', "")
            if (parent.isNotEmpty()) {
                NSFileManager.defaultManager.createDirectoryAtPath(
                    parent,
                    withIntermediateDirectories = true,
                    attributes = null,
                    error = null
                )
            }
            data.writeToFile(filePath, true)
        } catch (_: Throwable) {
            false
        }
    }
}
