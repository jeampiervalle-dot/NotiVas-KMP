package me.joxquin.notivas.data.local

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.js.Promise
import kotlinx.browser.localStorage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private const val DB_NAME = "notivas-files"
private const val STORE_NAME = "files"
private const val DB_VERSION = 1

@OptIn(ExperimentalEncodingApi::class)
actual object PlatformFileSystem {
    actual fun readString(filePath: String): String? {
        return try {
            localStorage.getItem(filePath)
        } catch (_: Throwable) {
            null
        }
    }

    actual fun writeString(filePath: String, content: String): Boolean {
        return try {
            localStorage.setItem(filePath, content)
            true
        } catch (_: Throwable) {
            false
        }
    }

    actual suspend fun deleteFile(filePath: String): Boolean {
        return try {
            idbDelete(filePath).awaitUnit()
            true
        } catch (_: Throwable) {
            try {
                localStorage.removeItem(filePath)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    actual suspend fun readBytes(filePath: String): ByteArray? {
        return try {
            val value = idbGet(filePath).awaitString() ?: return null
            Base64.Default.decode(value)
        } catch (_: Throwable) {
            null
        }
    }

    actual suspend fun writeBytes(filePath: String, content: ByteArray): Boolean {
        return try {
            val encoded = Base64.Default.encode(content)
            idbPut(filePath, encoded).awaitUnit()
            true
        } catch (_: Throwable) {
            false
        }
    }
}

private fun idbOpen(): Promise<JsAny> = js(
    """{
        return new Promise((resolve, reject) => {
            const req = indexedDB.open('notivas-files', 1);
            req.onupgradeneeded = () => {
                const db = req.result;
                if (!db.objectStoreNames.contains('files')) db.createObjectStore('files');
            };
            req.onsuccess = () => resolve(req.result);
            req.onerror = () => reject(req.error || new Error('idb open error'));
        });
    }"""
)

private fun idbPut(key: String, value: String): Promise<JsAny?> = js(
    """{
        return new Promise((resolve, reject) => {
            const openReq = indexedDB.open('notivas-files', 1);
            openReq.onupgradeneeded = () => {
                const db = openReq.result;
                if (!db.objectStoreNames.contains('files')) db.createObjectStore('files');
            };
            openReq.onerror = () => reject(openReq.error || new Error('idb open error'));
            openReq.onsuccess = () => {
                const db = openReq.result;
                const tx = db.transaction('files', 'readwrite');
                tx.objectStore('files').put(value, key);
                tx.oncomplete = () => { db.close(); resolve(null); };
                tx.onerror = () => { const err = tx.error; db.close(); reject(err || new Error('idb put error')); };
                tx.onabort = () => { const err = tx.error; db.close(); reject(err || new Error('idb put abort')); };
            };
        });
    }"""
)

private fun idbGet(key: String): Promise<JsAny?> = js(
    """{
        return new Promise((resolve, reject) => {
            const openReq = indexedDB.open('notivas-files', 1);
            openReq.onupgradeneeded = () => {
                const db = openReq.result;
                if (!db.objectStoreNames.contains('files')) db.createObjectStore('files');
            };
            openReq.onerror = () => reject(openReq.error || new Error('idb open error'));
            openReq.onsuccess = () => {
                const db = openReq.result;
                const tx = db.transaction('files', 'readonly');
                const req = tx.objectStore('files').get(key);
                req.onsuccess = () => { const v = req.result; db.close(); resolve(v == null ? null : v); };
                req.onerror = () => { const err = req.error; db.close(); reject(err || new Error('idb get error')); };
            };
        });
    }"""
)

private fun idbDelete(key: String): Promise<JsAny?> = js(
    """{
        return new Promise((resolve, reject) => {
            const openReq = indexedDB.open('notivas-files', 1);
            openReq.onupgradeneeded = () => {
                const db = openReq.result;
                if (!db.objectStoreNames.contains('files')) db.createObjectStore('files');
            };
            openReq.onerror = () => reject(openReq.error || new Error('idb open error'));
            openReq.onsuccess = () => {
                const db = openReq.result;
                const tx = db.transaction('files', 'readwrite');
                tx.objectStore('files').delete(key);
                tx.oncomplete = () => { db.close(); resolve(null); };
                tx.onerror = () => { const err = tx.error; db.close(); reject(err || new Error('idb delete error')); };
                tx.onabort = () => { const err = tx.error; db.close(); reject(err || new Error('idb delete abort')); };
            };
        });
    }"""
)

private fun jsToString(value: JsAny?): String? = js("value == null ? null : String(value)")

private suspend fun <T : JsAny?> Promise<T>.awaitJs(): T = suspendCancellableCoroutine { cont ->
    this.then(
        onFulfilled = { value -> cont.resume(value); null },
        onRejected = { error -> cont.cancel(Throwable(error?.toString() ?: "Promise rejected")); null }
    )
}

private suspend fun Promise<JsAny?>.awaitUnit() {
    awaitJs()
}

private suspend fun Promise<JsAny?>.awaitString(): String? {
    val value = awaitJs()
    return jsToString(value)
}
