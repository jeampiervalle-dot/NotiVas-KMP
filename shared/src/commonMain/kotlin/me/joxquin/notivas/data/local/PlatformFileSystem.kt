package me.joxquin.notivas.data.local

expect object PlatformFileSystem {
    fun readString(filePath: String): String?
    fun writeString(filePath: String, content: String): Boolean
    fun deleteFile(filePath: String): Boolean

    /** Lee bytes crudos (p. ej. un PDF). Null si no existe o no se puede leer. */
    fun readBytes(filePath: String): ByteArray?

    /** Escribe bytes crudos creando directorios padre. Null path -> false. */
    fun writeBytes(filePath: String, content: ByteArray): Boolean
}
