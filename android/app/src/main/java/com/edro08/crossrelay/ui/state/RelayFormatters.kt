package com.edro08.crossrelay.ui.state

import java.util.Locale

/**
 * Pure Kotlin formatting utilities shared across screens, sheets, and unit tests.
 */
object RelayFormatters {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatSpeedBps(bps: Long): String {
        val clamped = bps.coerceAtLeast(0L)
        val mbps = clamped / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB/s", mbps)
    }

    fun formatEta(bytesTransferred: Long, totalBytes: Long, speedBps: Long): String {
        val remaining = (totalBytes - bytesTransferred).coerceAtLeast(0L)
        if (remaining == 0L || speedBps <= 0L) return ""
        val secs = (remaining / speedBps).coerceAtLeast(1L)
        val mins = secs / 60L
        val remSecs = secs % 60L
        return if (mins >= 60L) {
            val hours = mins / 60L
            "${hours}h ${mins % 60L}m"
        } else if (mins > 0L) {
            "${mins}m ${remSecs}s"
        } else {
            "${remSecs}s"
        }
    }

    fun formatShortPosixPath(fullPath: String, externalRoot: String = "/storage/emulated/0"): String {
        val clean = fullPath.trimEnd('/')
        if (clean == externalRoot || clean.isBlank()) return "Raíz"
        val rel = if (clean.startsWith("$externalRoot/")) {
            clean.removePrefix("$externalRoot/")
        } else {
            clean.removePrefix("/")
        }
        return rel.replace("/", " / ").ifBlank { "Raíz" }
    }

    fun parentDisplayPath(fullPath: String, externalRoot: String = "/storage/emulated/0"): String {
        val normalized = fullPath.replace('\\', '/').trimEnd('/')
        val idx = normalized.lastIndexOf('/')
        if (idx <= 0) return "/"
        val parent = normalized.substring(0, idx)
        return if (parent.startsWith(externalRoot)) {
            parent.removePrefix(externalRoot).ifBlank { "/" }
        } else {
            parent
        }
    }
}
