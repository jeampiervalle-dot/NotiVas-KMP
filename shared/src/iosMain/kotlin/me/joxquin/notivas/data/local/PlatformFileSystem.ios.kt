package me.joxquin.notivas.data.local

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.addressOf
import platform.Foundation.dataUsingEncoding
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

    actual fun deleteFile(filePath: String): Boolean {
        return try {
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

    actual fun readBytes(filePath: String): ByteArray? {
        return try {
            val fileManager = NSFileManager.defaultManager
            if (!fileManager.fileExistsAtPath(filePath)) return null
            val data = NSData.dataWithContentsOfFile(filePath) ?: return null
            val length = data.length.toInt()
            if (length == 0) return ByteArray(0)
            val out = ByteArray(length)
            out.usePinned { pinned ->
                platform.posix.memcpy(pinned.addressOf(0), data.bytes, data.length)
            }
            out
        } catch (_: Throwable) {
            null
        }
    }

    actual fun writeBytes(filePath: String, content: ByteArray): Boolean {
        return try {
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
