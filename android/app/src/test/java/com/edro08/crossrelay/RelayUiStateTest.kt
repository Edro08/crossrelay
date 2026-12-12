package com.edro08.crossrelay

import com.edro08.crossrelay.core.LocalCoreClient
import com.edro08.crossrelay.core.PeerItem
import com.edro08.crossrelay.ui.state.CrossRelayStateHolder
import com.edro08.crossrelay.ui.state.RelayFormatters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class RelayUiStateTest {
    private fun newState(): CrossRelayStateHolder {
        val scope = TestScope(UnconfinedTestDispatcher())
        return CrossRelayStateHolder(scope, LocalCoreClient { 0 })
    }

    private fun trustedPeer(id: String = "win-1", online: Boolean = false) = PeerItem(
        id = id,
        name = "EDRO08",
        os = "windows",
        ip = "192.168.0.2",
        port = 4242,
        fingerprint = "sha256:old",
        isOnline = online,
        isPaired = true,
        isBlocked = false,
        policy = "AskConfirmation",
        dedicatedFolder = ""
    )

    @Test
    fun pinChallenge_readsPinCodeAndIgnoresBlank() = runTest {
        val state = newState()

        state.handleSseEvent("pin_challenge", JSONObject().put("pinCode", ""))
        assertNull(state.pinDialogPin)

        state.handleSseEvent("pin_challenge", JSONObject().put("pinCode", "482910"))
        assertEquals("482910", state.pinDialogPin)

        state.pinDialogPin = null
        state.handleSseEvent("pin_challenge", JSONObject().put("pin", "998877"))
        assertEquals("998877", state.pinDialogPin)
    }

    @Test
    fun peerDiscoveredAndLost_syncTrustedPeersAndDiscoveredPeers() = runTest {
        val state = newState()
        state.trustedPeers.add(trustedPeer(id = "win-1", online = false))

        state.handleSseEvent(
            "peer_discovered",
            JSONObject()
                .put("id", "win-1")
                .put("name", "EDRO08")
                .put("os", "windows")
                .put("ip", "192.168.0.14")
                .put("port", 4242)
                .put("fingerprint", "sha256:new")
                .put("isPaired", false)
        )

        assertTrue(state.trustedPeers[0].isOnline)
        assertEquals("192.168.0.14", state.trustedPeers[0].ip)
        assertEquals("sha256:new", state.trustedPeers[0].fingerprint)
        assertEquals(1, state.discoveredPeers.size)
        assertTrue(state.discoveredPeers[0].isPaired)
        assertEquals("win-1", state.selectedPeer?.id)

        state.handleSseEvent("peer_lost", JSONObject().put("id", "win-1"))
        assertTrue(state.discoveredPeers.isEmpty())
        assertFalse(state.trustedPeers[0].isOnline)
    }

    @Test
    fun incomingTransfer_autoAccept_capsPreviewAt200AndRoutesProgressToIncomingOnly() = runTest {
        val state = newState()
        val files = JSONArray().apply {
            for (i in 1..350) {
                put(JSONObject().put("name", "file_$i.bin"))
            }
        }

        state.handleSseEvent(
            "transfer_requested",
            JSONObject()
                .put("sessionId", "sess-in-1")
                .put("senderName", "EDRO08")
                .put("totalFiles", 350)
                .put("requiresConfirmation", false)
                .put("files", files)
        )

        assertTrue(state.incomingActive)
        assertNull(state.incomingPromptSessionId)
        assertEquals(200, state.incomingFiles.size)
        assertEquals("file_1.bin", state.incomingFiles.first().name)
        assertEquals("file_200.bin", state.incomingFiles.last().name)

        state.handleSseEvent(
            "transfer_progress",
            JSONObject()
                .put("sessionId", "sess-in-1")
                .put("bytesTransferred", 500L)
                .put("totalBytes", 1000L)
                .put("speedBps", 10 * 1024L * 1024L)
        )

        assertFalse(state.outgoingActive)
        assertEquals(0f, state.outgoingProgress, 0.001f)
        assertTrue(state.incomingActive)
        assertEquals(0.5f, state.incomingProgress, 0.001f)
        assertTrue(state.incomingSpeedText.contains("10"))

        state.handleSseEvent(
            "transfer_completed",
            JSONObject()
                .put("sessionId", "sess-in-1")
                .put("success", true)
        )

        assertFalse(state.incomingActive)
        assertTrue(state.incomingFiles.all { it.done })
        assertEquals("↓ Recibido", state.history.first().direction)
        assertEquals("Completado ✓", state.history.first().subtitle)
    }

    @Test
    fun incomingTransfer_requiresConfirmation_promptsAndCompletesProperly() = runTest {
        val state = newState()

        state.handleSseEvent(
            "transfer_requested",
            JSONObject()
                .put("sessionId", "sess-ask-1")
                .put("senderName", "Edro-Arch")
                .put("totalFiles", 3)
                .put("requiresConfirmation", true)
        )

        assertEquals("sess-ask-1", state.incomingPromptSessionId)
        assertTrue(state.incomingPromptText.contains("Edro-Arch"))
        assertTrue(state.incomingPromptText.contains("3"))

        state.handleSseEvent(
            "transfer_completed",
            JSONObject()
                .put("sessionId", "sess-ask-1")
                .put("success", false)
        )

        assertNull(state.incomingPromptSessionId)
        assertFalse(state.incomingActive)
        assertEquals("Cancelado/Error", state.history.first().subtitle)
    }

    @Test
    fun outgoingTransfer_updatesOutgoingTelemetryAndHistory() = runTest {
        val state = newState()

        state.handleSseEvent(
            "transfer_progress",
            JSONObject()
                .put("sessionId", "sess-out-1")
                .put("bytesTransferred", 250L)
                .put("totalBytes", 1000L)
                .put("speedBps", 50 * 1024L * 1024L)
        )

        assertTrue(state.outgoingActive)
        assertEquals(0.25f, state.outgoingProgress, 0.001f)
        assertFalse(state.incomingActive)

        state.handleSseEvent(
            "transfer_completed",
            JSONObject()
                .put("sessionId", "sess-out-1")
                .put("success", true)
        )

        assertFalse(state.outgoingActive)
        assertFalse(state.outgoingPaused)
        assertEquals("↑ Enviado", state.history.first().direction)
    }

    @Test
    fun queueAndSpeedLabel_deduplicateEntriesAndFormatLabels() {
        val state = newState()
        val tempFile = File.createTempFile("crossrelay_test_", ".bin").apply {
            writeBytes(ByteArray(2048))
            deleteOnExit()
        }
        val tempDir = createTempDir(prefix = "crossrelay_dir_").apply { deleteOnExit() }

        state.addFilePath(tempFile.absolutePath)
        state.addFilePath(tempFile.absolutePath)
        state.addFolderPath(tempDir.absolutePath)
        state.addFolderPath(tempDir.absolutePath)
        state.addSharedPaths(listOf(tempFile.absolutePath, "/nonexistent/path/missing.txt"))

        assertEquals(2, state.queue.size)
        assertEquals("Carpeta", state.queue[1].sizeLabel)

        state.speedLimit = 0
        assertEquals("Sin límite", state.speedLabel)
        state.speedLimit = 100
        assertEquals("100 MB/s", state.speedLabel)
        state.speedLimit = 50
        assertEquals("50 MB/s", state.speedLabel)
        state.speedLimit = 10
        assertEquals("10 MB/s", state.speedLabel)
    }

    @Test
    fun relayFormatters_formatBytesSpeedEtaAndPosixPaths() {
        assertEquals("0 B", RelayFormatters.formatBytes(0L))
        assertEquals("512 B", RelayFormatters.formatBytes(512L))
        assertEquals("2 KB", RelayFormatters.formatBytes(2048L))
        assertEquals("1.5 MB", RelayFormatters.formatBytes(1536L * 1024L))
        assertEquals("2.00 GB", RelayFormatters.formatBytes(2L * 1024L * 1024L * 1024L))

        assertEquals("0.0 MB/s", RelayFormatters.formatSpeedBps(-100L))
        assertEquals("10.0 MB/s", RelayFormatters.formatSpeedBps(10L * 1024L * 1024L))

        assertEquals("", RelayFormatters.formatEta(1000L, 1000L, 1024L))
        assertEquals("", RelayFormatters.formatEta(0L, 1000L, 0L))
        assertEquals("45s", RelayFormatters.formatEta(55L, 100L, 1L))
        assertEquals("2m 5s", RelayFormatters.formatEta(0L, 125L, 1L))
        assertEquals("1h 1m", RelayFormatters.formatEta(0L, 3660L, 1L))

        assertEquals("Raíz", RelayFormatters.formatShortPosixPath("/storage/emulated/0"))
        assertEquals("Download / CrossRelay", RelayFormatters.formatShortPosixPath("/storage/emulated/0/Download/CrossRelay"))
        assertEquals("/Download", RelayFormatters.parentDisplayPath("/storage/emulated/0/Download/video.mp4"))
        assertEquals("/", RelayFormatters.parentDisplayPath("archivo.txt"))
    }

    @Test
    fun portModeAndRange_parseAndClampToMax30Ports() {
        val state = newState()

        state.updatePortMode("auto")
        assertEquals("auto", state.portMode)
        assertEquals("4242, 4244-4248", state.portRangeInputText)

        state.updatePortMode("fixed")
        assertEquals("4242", state.portRangeInputText)
        state.updatePortInputText("5050")
        assertEquals(5050, state.portRangeStart)

        state.updatePortMode("range")
        state.updatePortInputText("4500-4600")
        assertEquals(4500, state.portRangeStart)
        assertEquals(4529, state.portRangeEnd)
    }

    @Test
    fun queueAndHistoryControls_clearResetAndEmitSnackbars() {
        val state = newState()
        val f1 = File.createTempFile("cr_q1_", ".txt").apply {
            writeBytes(ByteArray(128))
            deleteOnExit()
        }
        val f2 = File.createTempFile("cr_q2_", ".txt").apply {
            writeBytes(ByteArray(256))
            deleteOnExit()
        }

        state.addFilePath(f1.absolutePath)
        state.addFilePath(f2.absolutePath)
        assertEquals(2, state.queue.size)

        val firstSeq = state.snackbarEvent?.first ?: 0L
        state.removeQueueItem(state.queue.first())
        assertEquals(1, state.queue.size)
        val seqAfterRemove = state.snackbarEvent!!.first
        assertTrue(seqAfterRemove > firstSeq)

        state.clearQueue()
        assertTrue(state.queue.isEmpty())
        assertTrue(state.snackbarEvent!!.first > seqAfterRemove)

        state.outgoingJustCompleted = true
        state.outgoingProgress = 1f
        state.outgoingBytesTransferred = 512L
        state.outgoingTotalBytes = 512L
        state.outgoingEtaText = "2s"
        state.outgoingCurrentFile = "done.bin"
        state.addFilePath(f1.absolutePath)
        state.resetAfterSendDone()
        assertTrue(state.queue.isEmpty())
        assertFalse(state.outgoingJustCompleted)
        assertEquals(0f, state.outgoingProgress, 0.001f)
        assertEquals(0L, state.outgoingBytesTransferred)

        state.incomingJustCompleted = true
        state.incomingTotalFiles = 2
        state.clearIncomingView()
        assertFalse(state.incomingJustCompleted)
        assertEquals(0, state.incomingTotalFiles)
        assertTrue(state.incomingFiles.isEmpty())

        state.history.add(
            com.edro08.crossrelay.ui.state.HistoryEntry(
                title = "lote.zip",
                subtitle = "Completado ✓",
                direction = "↑ Enviado",
                peerName = "EDRO08",
                timeLabel = "Hoy 10:00",
                sizeText = "1.0 MB",
                speedText = "50.0 MB/s",
                isSuccess = true
            )
        )
        assertEquals(1, state.history.size)
        state.clearHistory()
        assertTrue(state.history.isEmpty())
    }

    @Test
    fun sseTelemetry_populatesBatchTitleEtaAndEnrichedHistory() = runTest {
        val state = newState()
        val files = JSONArray()
            .put(JSONObject().put("name", "Extras/archive_01.tar").put("size", 10L * 1024L * 1024L))
            .put(JSONObject().put("name", "Extras/raw/frame.raw").put("size", 20L * 1024L * 1024L))

        state.handleSseEvent(
            "transfer_requested",
            JSONObject()
                .put("sessionId", "sess-rich-1")
                .put("senderName", "Edro-Arch")
                .put("totalFiles", 2)
                .put("totalBytes", 30L * 1024L * 1024L)
                .put("requiresConfirmation", true)
                .put("files", files)
        )

        assertEquals("Extras/ (2 archivos)", state.incomingPromptBatchTitle)
        assertEquals(30L * 1024L * 1024L, state.incomingPromptTotalBytes)
        assertEquals(2, state.incomingPromptTotalFiles)
        assertEquals("Edro-Arch", state.incomingPromptSenderName)

        state.handleSseEvent(
            "transfer_progress",
            JSONObject()
                .put("sessionId", "sess-rich-1")
                .put("bytesTransferred", 10L * 1024L * 1024L)
                .put("totalBytes", 30L * 1024L * 1024L)
                .put("speedBps", 10L * 1024L * 1024L)
        )
        assertEquals("2s", state.incomingEtaText)

        state.handleSseEvent(
            "transfer_completed",
            JSONObject()
                .put("sessionId", "sess-rich-1")
                .put("success", true)
        )
        val recEntry = state.history.first()
        assertEquals("Edro-Arch", recEntry.peerName)
        assertEquals("30.0 MB", recEntry.sizeText)
        assertEquals("10.0 MB/s", recEntry.speedText)
        assertTrue(recEntry.isSuccess)

        state.outgoingTargetName = "EDRO08"
        state.handleSseEvent(
            "transfer_progress",
            JSONObject()
                .put("sessionId", "sess-rich-out")
                .put("bytesTransferred", 5L * 1024L * 1024L)
                .put("totalBytes", 25L * 1024L * 1024L)
                .put("speedBps", 5L * 1024L * 1024L)
        )
        assertEquals("4s", state.outgoingEtaText)
    }
}
