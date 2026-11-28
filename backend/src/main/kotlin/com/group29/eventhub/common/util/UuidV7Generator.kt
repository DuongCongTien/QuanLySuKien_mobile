package com.group29.eventhub.common.util

import java.security.SecureRandom
import java.util.UUID

/**
 * Sinh UUIDv7 (RFC 9562) tăng dần theo thời gian (48-bit Unix epoch millis prefix).
 * Phù hợp làm Clustered Index PK trên SQL Server (UNIQUEIDENTIFIER) để tránh page split / fragmentation.
 */
object UuidV7Generator {
    private val random = SecureRandom()

    fun next(): UUID {
        val value = ByteArray(16)
        random.nextBytes(value)

        val timestamp = System.currentTimeMillis()
        value[0] = ((timestamp ushr 40) and 0xFF).toByte()
        value[1] = ((timestamp ushr 32) and 0xFF).toByte()
        value[2] = ((timestamp ushr 24) and 0xFF).toByte()
        value[3] = ((timestamp ushr 16) and 0xFF).toByte()
        value[4] = ((timestamp ushr 8) and 0xFF).toByte()
        value[5] = (timestamp and 0xFF).toByte()

        // Version 7 (0111)
        value[6] = ((value[6].toInt() and 0x0F) or 0x70).toByte()
        // Variant RFC 4122 (10xx)
        value[8] = ((value[8].toInt() and 0x3F) or 0x80).toByte()

        var msb = 0L
        var lsb = 0L
        for (i in 0 until 8) {
            msb = (msb shl 8) or (value[i].toLong() and 0xFF)
        }
        for (i in 8 until 16) {
            lsb = (lsb shl 8) or (value[i].toLong() and 0xFF)
        }
        return UUID(msb, lsb)
    }
}
