package com.edro08.crossrelay.storage

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface

object StorageAccessHelper {
    fun hasAllFilesAccess(): Boolean = Environment.isExternalStorageManager()

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun buildAllFilesAccessIntent(context: Context): Intent {
        return Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildBatteryOptimizationIntent(context: Context): Intent {
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun externalStorageRoot(): String =
        Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"

    fun defaultDownloadDirectory(): String {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val target = File(downloads, "CrossRelay")
        if (hasAllFilesAccess() && !target.exists()) {
            target.mkdirs()
        }
        return target.absolutePath
    }

    fun getAvailableStorageBytes(path: String): Long {
        var dir: File? = File(path)
        while (dir != null && !dir.exists()) {
            dir = dir.parentFile
        }
        val probe = dir ?: Environment.getExternalStorageDirectory()
        return runCatching { StatFs(probe.absolutePath).availableBytes }.getOrDefault(0L)
    }

    fun listSubdirectories(dirPath: String): List<String> {
        val dir = File(dirPath)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.asSequence()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.map { it.name }
            ?.sortedBy { it.lowercase() }
            ?.toList()
            ?: emptyList()
    }

    fun createSubdirectory(parentPath: String, rawName: String): File? {
        val cleanName = rawName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
        if (cleanName.isBlank()) return null
        val target = File(parentPath, cleanName)
        return if (target.exists() && target.isDirectory) {
            target
        } else if (target.mkdirs()) {
            target
        } else {
            null
        }
    }

    fun calculateDirectoryStats(dirPath: String): Pair<Int, Long> {
        val root = File(dirPath)
        if (!root.exists() || !root.isDirectory) return 0 to 0L
        var count = 0
        var total = 0L
        root.walkTopDown().forEach { entry ->
            if (entry.isFile && entry.canRead()) {
                count++
                total += entry.length()
            }
        }
        return count to total
    }

    fun resolveLocalIpv4Address(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = interfaces
                .filter { runCatching { it.isUp && !it.isLoopback && !it.isVirtual }.getOrDefault(false) }
                .flatMap { iface ->
                    iface.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                        .map { iface.name.lowercase() to (it.hostAddress ?: "") }
                }
                .filter { it.second.isNotBlank() }

            candidates.firstOrNull { (name, _) ->
                name.startsWith("wlan") || name.startsWith("eth")
            }?.second ?: candidates.firstOrNull()?.second ?: ""
        }.getOrDefault("")
    }

    fun openDownloadFolder(context: Context): Boolean {
        val viewDownloads = Intent("android.intent.action.VIEW_DOWNLOADS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(viewDownloads) }.isSuccess) return true
        val fallback = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallback) }.isSuccess
    }

    fun scanReceivedFiles(context: Context, paths: List<String>) {
        if (paths.isEmpty()) return
        MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
    }

    fun resolveRealPath(context: Context, uri: Uri): String? {
        if ("file".equals(uri.scheme, ignoreCase = true)) {
            return uri.path?.takeIf { File(it).canRead() }
        }

        val authority = uri.authority ?: ""
        if (DocumentsContract.isDocumentUri(context, uri)) {
            val docId = DocumentsContract.getDocumentId(uri)
            when (authority) {
                "com.android.externalstorage.documents" -> {
                    val parts = docId.split(":", limit = 2)
                    if (parts.size == 2) {
                        val type = parts[0]
                        val rel = parts[1]
                        val candidate = if ("primary".equals(type, ignoreCase = true)) {
                            "${Environment.getExternalStorageDirectory().absolutePath}/$rel"
                        } else {
                            "/storage/$type/$rel"
                        }
                        if (File(candidate).canRead()) return candidate
                    }
                }
                "com.android.providers.media.documents" -> {
                    val parts = docId.split(":", limit = 2)
                    if (parts.size == 2) {
                        val contentUri = when (parts[0]) {
                            "image" -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                            "video" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                            "audio" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                            else -> MediaStore.Files.getContentUri("external")
                        }
                        queryDataColumn(context, contentUri, "_id=?", arrayOf(parts[1]))?.let { path ->
                            if (File(path).canRead()) return path
                        }
                    }
                }
                "com.android.providers.downloads.documents" -> {
                    if (docId.startsWith("raw:")) {
                        val rawPath = docId.removePrefix("raw:")
                        if (File(rawPath).canRead()) return rawPath
                    }
                    val idPart = docId.substringAfter(":", docId)
                    queryDataColumn(context, MediaStore.Downloads.EXTERNAL_CONTENT_URI, "_id=?", arrayOf(idPart))?.let { path ->
                        if (File(path).canRead()) return path
                    }
                }
            }
        }

        // Direct MediaStore _data lookup for generic content:// URIs
        queryDataColumn(context, uri, null, null)?.let { path ->
            if (File(path).canRead()) return path
        }

        // Universal fallback: stage content stream to app cache so Go Core can os.Open() it
        return stageUriToCache(context, uri)
    }

    fun resolveTreePath(uri: Uri): String? {
        if (uri.authority == "com.android.externalstorage.documents") {
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val parts = docId.split(":", limit = 2)
            if (parts.size == 2 && "primary".equals(parts[0], ignoreCase = true)) {
                return "${Environment.getExternalStorageDirectory().absolutePath}/${parts[1]}".trimEnd('/')
            }
        }
        return uri.path
    }

    private fun queryDataColumn(
        context: Context,
        uri: Uri,
        selection: String?,
        selectionArgs: Array<String>?
    ): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf("_data"), selection, selectionArgs, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex("_data")
                    if (idx >= 0) {
                        val p = cursor.getString(idx)
                        if (!p.isNullOrBlank() && File(p).exists()) return p
                    }
                }
            }
            null
        }.getOrNull()
    }

    private fun stageUriToCache(context: Context, uri: Uri): String? {
        val rawName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()

        val safeName = (rawName?.takeIf { it.isNotBlank() } ?: "archivo_${System.currentTimeMillis()}")
            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
        val stageDir = File(context.cacheDir, "staged_uploads/${System.currentTimeMillis()}").apply { mkdirs() }
        val targetFile = File(stageDir, safeName)

        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 256 * 1024)
                }
            } ?: return null
            if (targetFile.exists()) targetFile.absolutePath else null
        }.getOrNull()
    }
}
