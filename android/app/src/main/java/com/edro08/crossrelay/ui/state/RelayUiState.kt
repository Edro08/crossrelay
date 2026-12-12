package com.edro08.crossrelay.ui.state

import androidx.compose.runtime.*
import com.edro08.crossrelay.core.CoreBridge
import com.edro08.crossrelay.core.LocalCoreClient
import com.edro08.crossrelay.core.PeerItem
import com.edro08.crossrelay.core.PortDiagnosticsResponse
import com.edro08.crossrelay.storage.StorageAccessHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class QueueEntry(
    val path: String,
    val name: String,
    val sizeLabel: String,
    val status: String,
    val sizeBytes: Long = 0L,
    val parentPath: String = RelayFormatters.parentDisplayPath(path),
    val isDirectory: Boolean = false
)

data class HistoryEntry(
    val title: String,
    val subtitle: String,
    val direction: String,
    val peerName: String = "",
    val timeLabel: String = "",
    val sizeText: String = "",
    val speedText: String = "",
    val isSuccess: Boolean = true
)

data class IncomingFileEntry(
    val name: String,
    val done: Boolean,
    val relativePath: String = "/",
    val sizeBytes: Long = 0L,
    val isActive: Boolean = false,
    val isDirectory: Boolean = false
)

class CrossRelayStateHolder(
    private val scope: CoroutineScope,
    val client: LocalCoreClient
) {
    var hasAllFilesAccess by mutableStateOf(StorageAccessHelper.hasAllFilesAccess())
    var hasNotificationPermission by mutableStateOf(true)
    var hasBatteryOptimizationExemption by mutableStateOf(true)
    var activePort by mutableIntStateOf(4242)
    var controlPort by mutableIntStateOf(CoreBridge.controlPort)
    var localIp by mutableStateOf(StorageAccessHelper.resolveLocalIpv4Address())

    // Settings
    var deviceName by mutableStateOf("Android-Node")
    var downloadDir by mutableStateOf(StorageAccessHelper.defaultDownloadDirectory())
    var speedLimit by mutableIntStateOf(0)
    var visibility by mutableStateOf("everyone")
    var portMode by mutableStateOf("auto")
    var portRangeStart by mutableIntStateOf(4242)
    var portRangeEnd by mutableIntStateOf(4248)
    var portRangeInputText by mutableStateOf("4242, 4244-4248")
    var duplicatePolicy by mutableStateOf("rename")
    var settingsStatus by mutableStateOf("")

    // Snackbar feedback
    var snackbarEvent by mutableStateOf<Pair<Long, String>?>(null)
        private set
    private var snackbarSeq = 0L

    // Peers
    val discoveredPeers = mutableStateListOf<PeerItem>()
    val trustedPeers = mutableStateListOf<PeerItem>()
    var selectedPeer by mutableStateOf<PeerItem?>(null)
    private val incomingSessionIds = mutableSetOf<String>()

    // Queue & Outgoing Telemetry
    val queue = mutableStateListOf<QueueEntry>()
    val history = mutableStateListOf<HistoryEntry>()
    var outgoingActive by mutableStateOf(false)
    var outgoingPaused by mutableStateOf(false)
    var outgoingJustCompleted by mutableStateOf(false)
    var outgoingProgress by mutableFloatStateOf(0f)
    var outgoingSpeedText by mutableStateOf("0.0 MB/s")
    var outgoingBytesTransferred by mutableLongStateOf(0L)
    var outgoingTotalBytes by mutableLongStateOf(0L)
    var outgoingEtaText by mutableStateOf("")
    var outgoingCurrentFile by mutableStateOf("")
    var outgoingTargetName by mutableStateOf("")
    private var lastOutgoingSpeedBps = 0L

    // Incoming Telemetry
    var incomingActive by mutableStateOf(false)
    var incomingJustCompleted by mutableStateOf(false)
    var incomingProgress by mutableFloatStateOf(0f)
    var incomingSpeedText by mutableStateOf("0.0 MB/s")
    var incomingBytesTransferred by mutableLongStateOf(0L)
    var incomingTotalBytes by mutableLongStateOf(0L)
    var incomingEtaText by mutableStateOf("")
    var incomingCurrentFile by mutableStateOf("")
    var incomingSenderName by mutableStateOf("Equipo remoto")
    var incomingTotalFiles by mutableIntStateOf(0)
    val incomingFiles = mutableStateListOf<IncomingFileEntry>()
    private var lastIncomingSpeedBps = 0L

    // Sheets / Modals
    var showPeerSheet by mutableStateOf(false)
    var showPairRadarSheet by mutableStateOf(false)
    var showFolderPickerSheet by mutableStateOf(false)
    var showCleanSheet by mutableStateOf(false)
    var showDiagnosticsSheet by mutableStateOf(false)
    var editingPeer by mutableStateOf<PeerItem?>(null)
    var diagResult by mutableStateOf<PortDiagnosticsResponse?>(null)
    var probeInput by mutableStateOf("")
    var probeFeedback by mutableStateOf("")

    var pinDialogPin by mutableStateOf<String?>(null)
    var verifyPinPeer by mutableStateOf<PeerItem?>(null)
    var verifyPinInput by mutableStateOf("")
    var incomingPromptSessionId by mutableStateOf<String?>(null)
    var incomingPromptText by mutableStateOf("")
    var incomingPromptSenderName by mutableStateOf("")
    var incomingPromptBatchTitle by mutableStateOf("")
    var incomingPromptTotalBytes by mutableLongStateOf(0L)
    var incomingPromptTotalFiles by mutableIntStateOf(0)

    val speedLabel: String
        get() = when (speedLimit) {
            100 -> "100 MB/s"
            50 -> "50 MB/s"
            10 -> "10 MB/s"
            else -> "Sin límite"
        }

    fun showSnackbar(message: String) {
        if (message.isBlank()) return
        snackbarSeq++
        snackbarEvent = snackbarSeq to message
    }

    fun refreshLocalNetworkInfo() {
        localIp = StorageAccessHelper.resolveLocalIpv4Address()
        hasAllFilesAccess = StorageAccessHelper.hasAllFilesAccess()
    }

    fun addSharedPaths(paths: List<String>) {
        paths.forEach { path ->
            val f = File(path)
            if (!f.exists()) return@forEach
            if (f.isDirectory) {
                addFolderPath(path)
            } else if (queue.none { it.path == path }) {
                val len = f.length()
                queue.add(
                    QueueEntry(
                        path = path,
                        name = f.name,
                        sizeLabel = RelayFormatters.formatBytes(len),
                        status = "En cola",
                        sizeBytes = len,
                        isDirectory = false
                    )
                )
            }
        }
        outgoingJustCompleted = false
    }

    fun addFilePath(path: String) {
        val file = File(path)
        if (queue.none { it.path == path }) {
            val len = file.length()
            queue.add(
                QueueEntry(
                    path = path,
                    name = file.name,
                    sizeLabel = RelayFormatters.formatBytes(len),
                    status = "En cola",
                    sizeBytes = len,
                    isDirectory = false
                )
            )
            outgoingJustCompleted = false
        }
    }

    fun addFolderPath(path: String) {
        val dir = File(path)
        if (queue.none { it.path == path }) {
            queue.add(
                QueueEntry(
                    path = path,
                    name = dir.name.ifBlank { "Carpeta" },
                    sizeLabel = "Carpeta",
                    status = "En cola",
                    sizeBytes = 0L,
                    isDirectory = true
                )
            )
            outgoingJustCompleted = false
            scope.launch {
                val (fileCount, totalBytes) = withContext(Dispatchers.IO) {
                    StorageAccessHelper.calculateDirectoryStats(path)
                }
                val idx = queue.indexOfFirst { it.path == path }
                if (idx >= 0) {
                    val existing = queue[idx]
                    val nextLabel = if (totalBytes > 0L) RelayFormatters.formatBytes(totalBytes) else "Carpeta"
                    val nextName = if (fileCount > 0) "${dir.name} ($fileCount archivos)" else existing.name
                    queue[idx] = existing.copy(
                        name = nextName,
                        sizeLabel = nextLabel,
                        sizeBytes = totalBytes
                    )
                }
            }
        }
    }

    fun removeQueueItem(item: QueueEntry) {
        queue.remove(item)
        showSnackbar(if (queue.isEmpty()) "Cola de envío vacía" else "Elemento quitado de la cola")
    }

    fun clearQueue() {
        if (queue.isNotEmpty()) {
            queue.clear()
            showSnackbar("Cola de envío vacía")
        }
        outgoingJustCompleted = false
    }

    fun resetAfterSendDone() {
        queue.clear()
        outgoingJustCompleted = false
        outgoingProgress = 0f
        outgoingBytesTransferred = 0L
        outgoingTotalBytes = 0L
        outgoingEtaText = ""
        outgoingCurrentFile = ""
    }

    fun clearIncomingView() {
        incomingFiles.clear()
        incomingJustCompleted = false
        incomingProgress = 0f
        incomingBytesTransferred = 0L
        incomingTotalBytes = 0L
        incomingTotalFiles = 0
        incomingEtaText = ""
        incomingCurrentFile = ""
    }

    fun clearHistory() {
        history.clear()
        showSnackbar("Historial limpiado")
    }

    fun updatePortMode(mode: String) {
        portMode = mode
        portRangeInputText = when (mode) {
            "fixed" -> portRangeStart.toString()
            "range" -> "$portRangeStart-${portRangeEnd.coerceAtLeast(portRangeStart)}"
            else -> "4242, 4244-4248"
        }
    }

    fun updatePortInputText(raw: String) {
        portRangeInputText = raw
        if (portMode == "fixed") {
            raw.trim().toIntOrNull()?.takeIf { it in 1024..65535 }?.let {
                portRangeStart = it
            }
        } else if (portMode == "range") {
            val parts = raw.split("-", ",", " ").mapNotNull { it.trim().toIntOrNull() }
            val start = parts.getOrNull(0)?.takeIf { it in 1024..65535 }
            val end = parts.getOrNull(1)?.takeIf { it in 1024..65535 }
            if (start != null) {
                portRangeStart = start
                if (end != null && end >= start) {
                    portRangeEnd = minOf(end, start + 29)
                }
            }
        }
    }

    suspend fun refreshFromCore() {
        refreshLocalNetworkInfo()
        controlPort = CoreBridge.controlPort
        client.getStatus()?.let { status ->
            val ap = status.optInt("activePort", 0)
            if (ap > 0) activePort = ap
            status.optJSONObject("settings")?.let { s ->
                deviceName = s.optString("deviceName", deviceName)
                downloadDir = s.optString("downloadDirectory", downloadDir).ifBlank { downloadDir }
                speedLimit = s.optInt("speedLimit", 0)
                visibility = s.optString("visibility", "everyone")
                val mode = s.optString("portMode", "auto")
                portMode = mode
                portRangeStart = s.optInt("port", 4242)
                portRangeEnd = s.optInt("portRangeEnd", 4248)
                portRangeInputText = when (mode) {
                    "fixed" -> portRangeStart.toString()
                    "range" -> "$portRangeStart-$portRangeEnd"
                    else -> "4242, 4244-4248"
                }
                duplicatePolicy = s.optString("duplicatePolicy", "rename")
            }
        }
        val trusted = client.getTrustedPeers()
        trustedPeers.clear()
        trustedPeers.addAll(trusted)
        if (selectedPeer == null) {
            selectedPeer = trusted.firstOrNull { !it.isBlocked && it.isOnline }
                ?: discoveredPeers.firstOrNull { it.isOnline }
        }
    }

    suspend fun startEventLoop() {
        while (CoreBridge.controlPort <= 0) {
            delay(300)
        }
        while (currentCoroutineContext().isActive) {
            refreshFromCore()
            client.streamEvents { eventType, data ->
                scope.launch { handleSseEvent(eventType, data) }
            }
            delay(2000)
        }
    }

    internal suspend fun handleSseEvent(eventType: String, data: JSONObject) {
        when (eventType) {
            "peer_discovered" -> {
                val id = data.optString("id")
                val trustedIdx = trustedPeers.indexOfFirst { it.id == id }
                val p = PeerItem(
                    id = id,
                    name = data.optString("name", data.optString("ip")),
                    os = data.optString("os", "unknown"),
                    ip = data.optString("ip"),
                    port = data.optInt("port", 4242),
                    fingerprint = data.optString("fingerprint"),
                    isOnline = true,
                    isPaired = trustedIdx >= 0 || data.optBoolean("isPaired", false),
                    isBlocked = if (trustedIdx >= 0) trustedPeers[trustedIdx].isBlocked else false,
                    policy = if (trustedIdx >= 0) trustedPeers[trustedIdx].policy else "AskConfirmation",
                    dedicatedFolder = if (trustedIdx >= 0) trustedPeers[trustedIdx].dedicatedFolder else ""
                )
                if (trustedIdx >= 0) {
                    val existing = trustedPeers[trustedIdx]
                    trustedPeers[trustedIdx] = existing.copy(
                        ip = p.ip.ifBlank { existing.ip },
                        port = if (p.port > 0) p.port else existing.port,
                        fingerprint = p.fingerprint.ifBlank { existing.fingerprint },
                        isOnline = true
                    )
                }
                val idx = discoveredPeers.indexOfFirst { it.id == p.id }
                if (idx >= 0) discoveredPeers[idx] = p else discoveredPeers.add(p)
                if (selectedPeer == null && !p.isBlocked) selectedPeer = p
            }
            "peer_lost", "peer_offline" -> {
                val id = data.optString("id")
                discoveredPeers.removeAll { it.id == id }
                val trustedIdx = trustedPeers.indexOfFirst { it.id == id }
                if (trustedIdx >= 0) {
                    trustedPeers[trustedIdx] = trustedPeers[trustedIdx].copy(isOnline = false)
                }
            }
            "peer_paired" -> {
                val pairedName = data.optString("deviceName", data.optString("name", "Equipo"))
                pinDialogPin = null
                verifyPinPeer = null
                showPairRadarSheet = false
                refreshFromCore()
                showSnackbar("$pairedName vinculado con TLS 1.3")
            }
            "pin_challenge" -> {
                val code = data.optString("pinCode").ifBlank { data.optString("pin") }
                if (code.isNotBlank()) pinDialogPin = code
            }
            "transfer_requested", "incoming_transfer" -> {
                val sid = data.optString("sessionId")
                if (sid.isNotBlank()) incomingSessionIds.add(sid)

                val sender = data.optString("senderName", "Equipo remoto").ifBlank { "Equipo remoto" }
                val totalFiles = data.optInt("totalFiles", data.optInt("fileCount", 1))
                val totalBytes = data.optLong("totalBytes", 0L)
                incomingSenderName = sender
                incomingTotalFiles = totalFiles
                incomingTotalBytes = totalBytes
                incomingBytesTransferred = 0L
                incomingJustCompleted = false

                val filesArr = data.optJSONArray("files")
                val parsedNames = mutableListOf<String>()
                if (filesArr != null) {
                    incomingFiles.clear()
                    val cap = minOf(filesArr.length(), 200)
                    for (i in 0 until cap) {
                        val f = filesArr.optJSONObject(i) ?: continue
                        val name = f.optString("name").ifBlank { "archivo" }
                        parsedNames.add(name)
                        val relPath = RelayFormatters.parentDisplayPath(name)
                        incomingFiles.add(
                            IncomingFileEntry(
                                name = name,
                                done = false,
                                relativePath = relPath,
                                sizeBytes = f.optLong("size", 0L),
                                isActive = i == 0 && !data.optBoolean("requiresConfirmation", true),
                                isDirectory = false
                            )
                        )
                    }
                }

                val firstRoot = parsedNames.firstOrNull()?.substringBefore("/")?.takeIf { it.isNotBlank() }
                incomingPromptBatchTitle = when {
                    parsedNames.firstOrNull()?.contains("/") == true && firstRoot != null -> "$firstRoot/ ($totalFiles archivos)"
                    totalFiles > 1 && firstRoot != null -> "$firstRoot (+${totalFiles - 1})"
                    else -> firstRoot ?: "$totalFiles archivo(s)"
                }

                val requiresConfirm = data.optBoolean("requiresConfirmation", true)
                if (requiresConfirm) {
                    incomingPromptSessionId = sid
                    incomingPromptSenderName = sender
                    incomingPromptTotalFiles = totalFiles
                    incomingPromptTotalBytes = totalBytes
                    incomingPromptText = "$sender quiere enviarte $totalFiles archivo(s)."
                } else {
                    incomingActive = true
                    incomingProgress = 0f
                    incomingSpeedText = "0.0 MB/s"
                    incomingEtaText = ""
                }
            }
            "transfer_progress" -> {
                val sid = data.optString("sessionId")
                val isIncoming = data.optString("direction") == "incoming" ||
                    (sid.isNotBlank() && incomingSessionIds.contains(sid))
                val rec = data.optLong("bytesTransferred", 0L)
                val tot = data.optLong("totalBytes", 1L).coerceAtLeast(1L)
                val bps = data.optLong("speedBps", 0L)
                val mbps = RelayFormatters.formatSpeedBps(bps)
                val eta = RelayFormatters.formatEta(rec, tot, bps)
                val pct = (rec.toFloat() / tot.toFloat()).coerceIn(0f, 1f)
                if (isIncoming) {
                    incomingActive = true
                    incomingJustCompleted = false
                    incomingProgress = pct
                    incomingBytesTransferred = rec
                    incomingTotalBytes = tot
                    incomingSpeedText = mbps
                    incomingEtaText = eta
                    if (bps > 0L) lastIncomingSpeedBps = bps

                    val explicitFile = data.optString("currentFile", data.optString("fileName", ""))
                    if (explicitFile.isNotBlank()) {
                        incomingCurrentFile = explicitFile
                        if (incomingFiles.none { it.name == explicitFile }) {
                            for (i in incomingFiles.indices) {
                                if (!incomingFiles[i].done) incomingFiles[i] = incomingFiles[i].copy(done = true, isActive = false)
                            }
                            if (incomingFiles.size >= 200) incomingFiles.removeAt(0)
                            incomingFiles.add(
                                IncomingFileEntry(
                                    name = explicitFile,
                                    done = false,
                                    relativePath = RelayFormatters.parentDisplayPath(explicitFile),
                                    isActive = true
                                )
                            )
                        } else {
                            for (i in incomingFiles.indices) {
                                val f = incomingFiles[i]
                                incomingFiles[i] = when {
                                    f.name == explicitFile -> f.copy(done = false, isActive = true)
                                    else -> f.copy(isActive = false)
                                }
                            }
                        }
                    } else if (incomingFiles.isNotEmpty() && incomingFiles.any { it.sizeBytes > 0L }) {
                        var cumulative = 0L
                        var foundActive = false
                        for (i in incomingFiles.indices) {
                            val entry = incomingFiles[i]
                            cumulative += entry.sizeBytes.coerceAtLeast(1L)
                            when {
                                rec >= cumulative -> incomingFiles[i] = entry.copy(done = true, isActive = false)
                                !foundActive -> {
                                    foundActive = true
                                    incomingFiles[i] = entry.copy(done = false, isActive = true)
                                    incomingCurrentFile = "${entry.name} · ${RelayFormatters.formatBytes(entry.sizeBytes)}"
                                }
                                else -> incomingFiles[i] = entry.copy(done = false, isActive = false)
                            }
                        }
                    }
                } else {
                    outgoingActive = true
                    outgoingJustCompleted = false
                    outgoingProgress = pct
                    outgoingBytesTransferred = rec
                    outgoingTotalBytes = tot
                    outgoingSpeedText = mbps
                    outgoingEtaText = eta
                    if (bps > 0L) lastOutgoingSpeedBps = bps
                    val explicitFile = data.optString("currentFile", data.optString("fileName", ""))
                    if (explicitFile.isNotBlank()) outgoingCurrentFile = explicitFile
                }
            }
            "transfer_completed" -> {
                val sid = data.optString("sessionId")
                val isIncoming = data.optString("direction") == "incoming" ||
                    (sid.isNotBlank() && incomingSessionIds.remove(sid))
                val ok = data.optBoolean("success", false)
                val nowStr = formatCurrentTime()
                if (isIncoming) {
                    incomingActive = false
                    incomingPromptSessionId = null
                    incomingJustCompleted = ok
                    if (ok) incomingProgress = 1f
                    for (i in incomingFiles.indices) {
                        incomingFiles[i] = incomingFiles[i].copy(done = ok, isActive = false)
                    }
                    val batchTitle = incomingPromptBatchTitle.ifBlank {
                        incomingFiles.firstOrNull()?.name ?: "Recepción LAN"
                    }
                    val sizeStr = if (incomingTotalBytes > 0L) RelayFormatters.formatBytes(incomingTotalBytes) else ""
                    val spdStr = if (lastIncomingSpeedBps > 0L) RelayFormatters.formatSpeedBps(lastIncomingSpeedBps) else incomingSpeedText
                    history.add(
                        0,
                        HistoryEntry(
                            title = batchTitle,
                            subtitle = if (ok) "Completado ✓" else "Cancelado/Error",
                            direction = "↓ Recibido",
                            peerName = incomingSenderName,
                            timeLabel = nowStr,
                            sizeText = sizeStr,
                            speedText = spdStr,
                            isSuccess = ok
                        )
                    )
                    lastIncomingSpeedBps = 0L
                } else {
                    outgoingActive = false
                    outgoingPaused = false
                    outgoingJustCompleted = ok
                    if (ok) outgoingProgress = 1f
                    val batchTitle = when {
                        queue.size > 1 -> "${queue.first().name} (+${queue.size - 1})"
                        queue.size == 1 -> queue.first().name
                        else -> "Envío LAN (${queue.size})"
                    }
                    val totalSize = outgoingTotalBytes.takeIf { it > 0L } ?: queue.sumOf { it.sizeBytes }
                    val sizeStr = if (totalSize > 0L) RelayFormatters.formatBytes(totalSize) else ""
                    val spdStr = if (lastOutgoingSpeedBps > 0L) RelayFormatters.formatSpeedBps(lastOutgoingSpeedBps) else outgoingSpeedText
                    history.add(
                        0,
                        HistoryEntry(
                            title = if (queue.isEmpty() && batchTitle.startsWith("Envío")) "Envío LAN (0)" else batchTitle,
                            subtitle = if (ok) "Completado ✓" else "Cancelado/Error",
                            direction = "↑ Enviado",
                            peerName = outgoingTargetName.ifBlank { selectedPeer?.name ?: "Equipo remoto" },
                            timeLabel = nowStr,
                            sizeText = sizeStr,
                            speedText = spdStr,
                            isSuccess = ok
                        )
                    )
                    lastOutgoingSpeedBps = 0L
                }
            }
        }
    }

    private fun formatCurrentTime(): String =
        runCatching { SimpleDateFormat("Hoy HH:mm", Locale.getDefault()).format(Date()) }.getOrDefault("Ahora")

    fun persistSettings(newSpeed: Int = speedLimit) {
        scope.launch {
            val payload = JSONObject()
                .put("deviceName", deviceName)
                .put("downloadDirectory", downloadDir)
                .put("visibility", visibility)
                .put("speedLimit", newSpeed)
                .put("port", portRangeStart)
                .put("portMode", portMode)
                .put("portRangeEnd", portRangeEnd)
                .put("duplicatePolicy", duplicatePolicy)
            if (client.saveSettings(payload)) {
                speedLimit = newSpeed
                settingsStatus = "✓ Ajustes guardados en Go Core"
                showSnackbar("Configuración aplicada al motor Go")
            }
        }
    }

    fun sendNow(targetPeer: PeerItem? = selectedPeer) {
        val target = targetPeer ?: return
        if (queue.isEmpty()) return
        selectedPeer = target
        outgoingTargetName = target.name
        outgoingTotalBytes = queue.sumOf { it.sizeBytes }
        outgoingBytesTransferred = 0L
        outgoingJustCompleted = false
        outgoingCurrentFile = queue.firstOrNull()?.name.orEmpty()
        scope.launch {
            outgoingActive = true
            outgoingProgress = 0f
            client.sendFiles(target, queue.map { it.path })
        }
    }

    fun togglePause() {
        scope.launch {
            val next = !outgoingPaused
            if (client.setTransferPaused(next)) outgoingPaused = next
        }
    }

    fun cancelOutgoing() {
        scope.launch {
            client.cancelOutgoing()
            outgoingActive = false
            outgoingPaused = false
            showSnackbar("Envío cancelado")
        }
    }

    fun cancelIncoming() {
        scope.launch {
            client.cancelIncoming()
            incomingActive = false
            showSnackbar("Recepción cancelada")
        }
    }

    fun openDiagnostics() {
        showDiagnosticsSheet = true
        scope.launch {
            diagResult = client.diagnosePorts(listOf(4242, 4244, 4245, 4246, 4247, 4248))
        }
    }

    fun probeManualPeer(rawAddress: String = probeInput, autoInitiatePair: Boolean = false) {
        scope.launch {
            val parts = rawAddress.trim().split(":")
            val ip = parts.getOrNull(0) ?: ""
            val port = parts.getOrNull(1)?.toIntOrNull() ?: 0
            if (ip.isBlank()) return@launch
            val found = client.probePeer(ip, port)
            if (found != null) {
                selectedPeer = found
                if (discoveredPeers.none { it.id == found.id }) discoveredPeers.add(found)
                probeFeedback = "✓ Conectado a ${found.name}"
                showPeerSheet = false
                if (autoInitiatePair) {
                    if (client.initiatePairing(found)) {
                        verifyPinPeer = found
                        verifyPinInput = ""
                        showPairRadarSheet = false
                    }
                }
            } else {
                probeFeedback = "✕ No se pudo contactar a $rawAddress"
            }
        }
    }
}
