package com.edro08.crossrelay.ui.component

import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edro08.crossrelay.R
import com.edro08.crossrelay.core.PeerItem
import com.edro08.crossrelay.storage.StorageAccessHelper
import com.edro08.crossrelay.ui.state.CrossRelayStateHolder
import com.edro08.crossrelay.ui.state.RelayFormatters
import com.edro08.crossrelay.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RelayBottomSheet(
    onDismissRequest: () -> Unit,
    hostNavBottom: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = SheetSurface,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(
            topStart = RelaySpacing.sheetRadius,
            topEnd = RelaySpacing.sheetRadius
        ),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(32.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(RelaySpacing.pillRadius))
                    .background(Color(0xFF4A4E5E))
            )
        }
    ) {
        val dialogNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        val bottomClearance = maxOf(hostNavBottom, dialogNavBottom, imeBottom) + 20.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = bottomClearance),
            content = content
        )
    }
}

@Composable
private fun SheetHeaderRow(
    title: String,
    subtitle: String? = null,
    subtitleColor: Color = TextMuted,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = PureWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = subtitleColor,
                    fontSize = 13.sp
                )
            }
        }
        FramelessIconButton(
            icon = RelayIcons.Close,
            contentDescription = stringResource(R.string.action_close),
            onClick = onClose,
            tint = TextSubtleIcon,
            size = 40.dp,
            iconSize = 20.dp
        )
    }
}

@Composable
private fun SheetPrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(RelaySpacing.pillRadius))
            .alpha(if (enabled) 1f else 0.45f)
            .background(RelayIndigo)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = PureWhite,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RelayModalSheets(state: CrossRelayStateHolder) {
    val scope = rememberCoroutineScope()
    val hostNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    if (state.showPeerSheet) {
        SendToPeerSheet(state = state, hostNavBottom = hostNavBottom)
    }

    val promptSid = state.incomingPromptSessionId
    if (promptSid != null) {
        IncomingRequestSheet(state = state, sessionId = promptSid, hostNavBottom = hostNavBottom)
    }

    if (state.showPairRadarSheet) {
        PairRadarSheet(state = state, hostNavBottom = hostNavBottom)
    }

    val verifyPeer = state.verifyPinPeer
    if (verifyPeer != null) {
        VerifyPinSheet(state = state, targetPeer = verifyPeer, hostNavBottom = hostNavBottom)
    }

    val incomingPin = state.pinDialogPin
    if (incomingPin != null) {
        IncomingPinSheet(pin = incomingPin, hostNavBottom = hostNavBottom, onClose = { state.pinDialogPin = null })
    }

    val editingPeer = state.editingPeer
    if (editingPeer != null) {
        EditPeerSheet(state = state, peer = editingPeer, hostNavBottom = hostNavBottom)
    }

    if (state.showFolderPickerSheet) {
        FolderPickerSheet(state = state, hostNavBottom = hostNavBottom)
    }

    if (state.showDiagnosticsSheet) {
        DiagnosticsSheet(state = state, hostNavBottom = hostNavBottom)
    }

    LaunchedEffect(state.editingPeer, state.showPeerSheet, state.showPairRadarSheet) {
        if (state.showPeerSheet) {
            scope.launch { state.refreshFromCore() }
        }
    }
}

@Composable
private fun DiagnosticsSheet(state: CrossRelayStateHolder, hostNavBottom: Dp) {
    RelayBottomSheet(
        onDismissRequest = { state.showDiagnosticsSheet = false },
        hostNavBottom = hostNavBottom
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SheetHeaderRow(
                title = stringResource(R.string.settings_diag_sheet_title),
                onClose = { state.showDiagnosticsSheet = false }
            )
            val diag = state.diagResult
            if (diag == null) {
                Text(
                    text = stringResource(R.string.settings_diag_querying),
                    color = TextMuted,
                    fontSize = 13.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    diag.ports.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { entry ->
                                val isActive = entry.state == "active"
                                val isFree = entry.state == "free"
                                val label = when (entry.state) {
                                    "active" -> stringResource(R.string.settings_diag_active)
                                    "free" -> stringResource(R.string.settings_diag_free)
                                    else -> stringResource(R.string.settings_diag_occupied)
                                }
                                val bg = if (isActive) BadgeSuccessBg else SheetBoxBg
                                val border = if (isActive) BadgeSuccessBorder else IdleTileBorder
                                val portColor = if (isActive) EmeraldOnline else TextSecondary
                                val stateColor = when {
                                    isActive || isFree -> EmeraldOnline
                                    else -> AmberStatus
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(RelaySpacing.controlRadius))
                                        .background(bg)
                                        .border(1.dp, border, RoundedCornerShape(RelaySpacing.controlRadius))
                                        .padding(vertical = 12.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = ":${entry.port}",
                                        color = portColor,
                                        fontSize = 14.sp,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = label,
                                        color = stateColor,
                                        fontSize = 11.sp,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                Text(
                    text = if (state.controlPort > 0) {
                        stringResource(R.string.settings_diag_core_running, state.controlPort)
                    } else {
                        stringResource(R.string.settings_diag_core_standby)
                    },
                    color = if (state.controlPort > 0) EmeraldOnline else TextMuted,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMono
                )
            }
            TonalPillButton(
                text = stringResource(R.string.action_close),
                onClick = { state.showDiagnosticsSheet = false },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SendToPeerSheet(state: CrossRelayStateHolder, hostNavBottom: Dp) {
    val mergedPeers = remember(state.trustedPeers.toList(), state.discoveredPeers.toList()) {
        val byId = linkedMapOf<String, PeerItem>()
        state.trustedPeers.filter { !it.isBlocked }.forEach { byId[it.id] = it }
        state.discoveredPeers.forEach { d ->
            val existing = byId[d.id]
            if (existing != null) {
                byId[d.id] = existing.copy(
                    ip = d.ip.ifBlank { existing.ip },
                    port = if (d.port > 0) d.port else existing.port,
                    isOnline = existing.isOnline || d.isOnline
                )
            } else {
                byId[d.id] = d
            }
        }
        byId.values.sortedByDescending { it.isOnline }
    }
    val batchBytes = remember(state.queue.toList()) { state.queue.sumOf { it.sizeBytes } }
    val batchLabel = remember(batchBytes, state.queue.size) {
        if (batchBytes > 0L) RelayFormatters.formatBytes(batchBytes) else "${state.queue.size}"
    }

    RelayBottomSheet(
        onDismissRequest = { state.showPeerSheet = false },
        hostNavBottom = hostNavBottom
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeaderRow(
                title = stringResource(R.string.send_sheet_select_peer, batchLabel),
                onClose = { state.showPeerSheet = false }
            )

            if (mergedPeers.isEmpty()) {
                Text(
                    text = stringResource(R.string.send_sheet_no_peers),
                    color = TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    mergedPeers.forEach { peer ->
                        val endpoint = if (peer.ip.isNotBlank()) "${peer.ip}:${peer.port}" else peer.os
                        val onlineDotText = if (peer.isOnline) "● En línea · $endpoint" else "● Desconectado · $endpoint"
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .then(
                                        if (peer.isOnline) {
                                            Modifier.clickable {
                                                state.sendNow(peer)
                                                state.showPeerSheet = false
                                            }
                                        } else Modifier
                                    )
                                    .alpha(if (peer.isOnline) 1f else 0.6f)
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = peer.name,
                                        color = PureWhite,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = onlineDotText,
                                        color = if (peer.isOnline) EmeraldOnline else TextMuted,
                                        fontSize = 12.sp,
                                        fontFamily = JetBrainsMono,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                if (peer.isOnline) {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .clip(RoundedCornerShape(RelaySpacing.pillRadius))
                                            .background(RelayIndigo)
                                            .padding(horizontal = 20.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stringResource(R.string.send_action_send),
                                            color = PureWhite,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .clip(RoundedCornerShape(RelaySpacing.pillRadius))
                                            .background(OfflinePillBg)
                                            .padding(horizontal = 18.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stringResource(R.string.send_status_offline),
                                            color = TextMuted,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = SheetInnerDivider, thickness = 1.dp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.probeInput,
                    onValueChange = { state.probeInput = it },
                    placeholder = { Text(stringResource(R.string.send_sheet_ip_placeholder), fontSize = 14.sp) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontFamily = JetBrainsMono, fontSize = 14.sp),
                    shape = RoundedCornerShape(RelaySpacing.controlRadius),
                    colors = relayOutlinedTextFieldColors(
                        containerColor = SheetBoxBg,
                        unfocusedBorderColor = IdleTileBorder
                    ),
                    modifier = Modifier.weight(1f)
                )
                TonalPillButton(
                    text = stringResource(R.string.action_probe),
                    onClick = { state.probeManualPeer() },
                    height = 50.dp
                )
            }
            if (state.probeFeedback.isNotBlank()) {
                Text(
                    text = state.probeFeedback,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMono
                )
            }
            TonalPillButton(
                text = stringResource(R.string.action_cancel),
                onClick = { state.showPeerSheet = false },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun IncomingRequestSheet(state: CrossRelayStateHolder, sessionId: String, hostNavBottom: Dp) {
    val scope = rememberCoroutineScope()
    val sender = state.incomingPromptSenderName.ifBlank { state.incomingSenderName }
    val freeSpace by produceState(initialValue = 0L, state.downloadDir, sessionId) {
        value = withContext(Dispatchers.IO) {
            StorageAccessHelper.getAvailableStorageBytes(state.downloadDir)
        }
    }
    val hasFolderStructure = state.incomingFiles.any { it.name.contains("/") }

    RelayBottomSheet(
        onDismissRequest = {
            state.incomingPromptSessionId = null
            scope.launch { state.client.respondTransfer(sessionId, false) }
        },
        hostNavBottom = hostNavBottom
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SheetHeaderRow(
                title = stringResource(R.string.receive_incoming_request_title),
                subtitle = stringResource(R.string.receive_incoming_request_sub, sender),
                subtitleColor = RelayPurpleLight,
                onClose = {
                    state.incomingPromptSessionId = null
                    state.incomingFiles.clear()
                    scope.launch { state.client.respondTransfer(sessionId, false) }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SheetBoxBg)
                    .border(1.dp, IdleTileBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KindIconTile(isDirectory = hasFolderStructure)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = state.incomingPromptBatchTitle.ifBlank {
                                "${state.incomingPromptTotalFiles} archivo(s)"
                            },
                            color = PureWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sizeStr = if (state.incomingPromptTotalBytes > 0L) {
                            RelayFormatters.formatBytes(state.incomingPromptTotalBytes)
                        } else {
                            "${state.incomingPromptTotalFiles} ítems"
                        }
                        val sizeLine = buildAnnotatedString {
                            withStyle(SpanStyle(color = TextSecondary)) {
                                append(stringResource(R.string.receive_incoming_total_size))
                            }
                            withStyle(SpanStyle(color = PureWhite, fontWeight = FontWeight.Bold)) {
                                append(sizeStr)
                            }
                        }
                        Text(
                            text = sizeLine,
                            fontSize = 12.sp,
                            fontFamily = JetBrainsMono
                        )
                    }
                }
                HorizontalDivider(color = SheetInnerDivider, thickness = 1.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.receive_incoming_free_space),
                        color = TextMuted,
                        fontSize = 12.sp,
                        fontFamily = JetBrainsMono
                    )
                    val freeLabel = if (freeSpace > 0L) RelayFormatters.formatBytes(freeSpace) else "--"
                    Text(
                        text = stringResource(R.string.receive_incoming_available, freeLabel),
                        color = EmeraldOnline,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = JetBrainsMono
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DangerPillButton(
                    text = stringResource(R.string.action_reject),
                    onClick = {
                        state.incomingPromptSessionId = null
                        state.incomingFiles.clear()
                        scope.launch { state.client.respondTransfer(sessionId, false) }
                    },
                    modifier = Modifier.weight(1f),
                    height = 48.dp
                )
                SheetPrimaryPillButton(
                    text = stringResource(R.string.receive_accept_batch),
                    onClick = {
                        state.incomingPromptSessionId = null
                        state.incomingActive = true
                        scope.launch { state.client.respondTransfer(sessionId, true) }
                    },
                    modifier = Modifier.weight(1f),
                    height = 48.dp
                )
            }
        }
    }
}

@Composable
private fun PairRadarSheet(state: CrossRelayStateHolder, hostNavBottom: Dp) {
    val scope = rememberCoroutineScope()
    var manualIp by remember { mutableStateOf("") }
    val unpaired = remember(state.discoveredPeers.toList(), state.trustedPeers.toList()) {
        state.discoveredPeers.filter { d -> state.trustedPeers.none { t -> t.id == d.id } }
    }

    RelayBottomSheet(
        onDismissRequest = { state.showPairRadarSheet = false },
        hostNavBottom = hostNavBottom
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (unpaired.isEmpty()) {
                SheetHeaderRow(
                    title = stringResource(R.string.devices_pairing_title),
                    subtitle = stringResource(R.string.devices_pairing_step1_search),
                    subtitleColor = TextMuted,
                    onClose = { state.showPairRadarSheet = false }
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SheetBoxBg)
                        .border(1.dp, SheetBoxBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RelayRadarPulse()
                    Text(
                        text = stringResource(R.string.devices_radar_searching),
                        color = PureWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.devices_radar_hint),
                        color = TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(RelaySpacing.pillRadius))
                            .background(RadarBadgeBg)
                            .border(1.dp, IdleTileBorder, RoundedCornerShape(RelaySpacing.pillRadius))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(EmeraldOnline)
                        )
                        Text(
                            text = stringResource(R.string.devices_radar_badge),
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontFamily = JetBrainsMono
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.devices_found_title),
                            color = PureWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.devices_found_sub),
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(RelaySpacing.pillRadius))
                            .clickable { scope.launch { state.refreshFromCore() } }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = RelayIcons.Refresh,
                            contentDescription = null,
                            tint = RelayPurpleLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.devices_rescan),
                            color = RelayPurpleLight,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SheetBoxBg)
                        .border(1.dp, SheetBoxBorder, RoundedCornerShape(16.dp))
                ) {
                    unpaired.forEachIndexed { idx, peer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PeerOsIconTile(os = peer.os, isOnline = true, purpleVariant = true)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = peer.name,
                                    color = PureWhite,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${peer.os.uppercase()} · ${peer.ip}:${peer.port}",
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    fontFamily = JetBrainsMono,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SheetPrimaryPillButton(
                                text = stringResource(R.string.devices_request_pin),
                                onClick = {
                                    scope.launch {
                                        if (state.client.initiatePairing(peer)) {
                                            state.verifyPinPeer = peer
                                            state.verifyPinInput = ""
                                            state.showPairRadarSheet = false
                                        } else {
                                            state.showSnackbar("No se pudo solicitar el PIN")
                                        }
                                    }
                                },
                                height = 44.dp
                            )
                        }
                        if (idx < unpaired.lastIndex) {
                            HorizontalDivider(color = SheetInnerDivider, thickness = 1.dp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = manualIp,
                    onValueChange = { manualIp = it },
                    placeholder = { Text(stringResource(R.string.devices_manual_ip_hint), fontSize = 14.sp) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontFamily = JetBrainsMono, fontSize = 14.sp),
                    shape = RoundedCornerShape(RelaySpacing.controlRadius),
                    colors = relayOutlinedTextFieldColors(
                        containerColor = SheetBoxBg,
                        unfocusedBorderColor = IdleTileBorder
                    ),
                    modifier = Modifier.weight(1f)
                )
                if (unpaired.isEmpty()) {
                    SheetPrimaryPillButton(
                        text = stringResource(R.string.action_probe),
                        onClick = { state.probeManualPeer(manualIp, autoInitiatePair = true) },
                        height = 50.dp
                    )
                } else {
                    TonalPillButton(
                        text = stringResource(R.string.action_probe),
                        onClick = { state.probeManualPeer(manualIp, autoInitiatePair = true) },
                        height = 50.dp
                    )
                }
            }

            TonalPillButton(
                text = stringResource(R.string.action_cancel),
                onClick = { state.showPairRadarSheet = false },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun VerifyPinSheet(state: CrossRelayStateHolder, targetPeer: PeerItem, hostNavBottom: Dp) {
    val scope = rememberCoroutineScope()
    RelayBottomSheet(
        onDismissRequest = { state.verifyPinPeer = null },
        hostNavBottom = hostNavBottom
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SheetHeaderRow(
                title = stringResource(R.string.devices_pair_with, targetPeer.name),
                subtitle = stringResource(R.string.devices_pairing_step2_sub),
                subtitleColor = RelayPurpleLight,
                onClose = { state.verifyPinPeer = null }
            )

            OutlinedTextField(
                value = state.verifyPinInput,
                onValueChange = { raw ->
                    state.verifyPinInput = raw.filter { it.isDigit() }.take(6)
                },
                placeholder = {
                    Text(
                        text = "000 000",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontFamily = JetBrainsMono,
                        fontSize = 28.sp,
                        color = Color(0xFF3B3E4D)
                    )
                },
                textStyle = LocalTextStyle.current.copy(
                    fontFamily = JetBrainsMono,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = RelayPurpleLight,
                    textAlign = TextAlign.Center,
                    letterSpacing = 8.sp
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                colors = relayOutlinedTextFieldColors(
                    containerColor = SheetBoxBg,
                    unfocusedBorderColor = PinBorder,
                    focusedTextColor = RelayPurpleLight,
                    unfocusedTextColor = RelayPurpleLight
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = stringResource(R.string.devices_pin_instructions, targetPeer.name),
                color = TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TonalPillButton(
                    text = stringResource(R.string.devices_back),
                    onClick = {
                        state.verifyPinPeer = null
                        state.showPairRadarSheet = true
                    },
                    modifier = Modifier.weight(1f),
                    height = 48.dp
                )
                SheetPrimaryPillButton(
                    text = stringResource(R.string.devices_verify_and_pair),
                    enabled = state.verifyPinInput.length == 6,
                    onClick = {
                        scope.launch {
                            val ok = state.client.verifyPairing(targetPeer, state.verifyPinInput)
                            if (ok) {
                                state.verifyPinPeer = null
                                state.refreshFromCore()
                                state.showSnackbar("${targetPeer.name} vinculado con TLS 1.3")
                            } else {
                                state.showSnackbar("PIN inválido o expirado")
                            }
                        }
                    },
                    modifier = Modifier.weight(1.3f),
                    height = 48.dp
                )
            }
        }
    }
}

@Composable
private fun IncomingPinSheet(pin: String, hostNavBottom: Dp, onClose: () -> Unit) {
    RelayBottomSheet(onDismissRequest = onClose, hostNavBottom = hostNavBottom) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeaderRow(
                title = stringResource(R.string.devices_pin_incoming_title),
                onClose = onClose
            )
            Text(
                text = stringResource(R.string.devices_pin_incoming_sub),
                color = TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SheetBoxBg)
                    .border(1.dp, BorderFocus, RoundedCornerShape(16.dp))
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pin,
                    color = RelayPurpleLight,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMono,
                    letterSpacing = 8.sp
                )
            }
            Text(
                text = stringResource(R.string.devices_pairing_expiry),
                color = TextMuted,
                fontSize = 12.sp
            )
            TonalPillButton(
                text = stringResource(R.string.action_close),
                onClick = onClose,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun EditPeerSheet(state: CrossRelayStateHolder, peer: PeerItem, hostNavBottom: Dp) {
    val scope = rememberCoroutineScope()
    var alias by remember(peer.id) { mutableStateOf(peer.name) }
    var folder by remember(peer.id) { mutableStateOf(peer.dedicatedFolder) }
    var policy by remember(peer.id) { mutableStateOf(peer.policy) }
    var confirmUnlink by remember(peer.id) { mutableStateOf(false) }

    RelayBottomSheet(
        onDismissRequest = { state.editingPeer = null },
        hostNavBottom = hostNavBottom
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val endpoint = if (peer.ip.isNotBlank()) "${peer.ip}:${peer.port}" else "LAN"
            SheetHeaderRow(
                title = stringResource(R.string.devices_edit_title, peer.name),
                subtitle = "${peer.os.uppercase()} · $endpoint",
                subtitleColor = TextMuted,
                onClose = { state.editingPeer = null }
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.devices_edit_alias),
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    singleLine = true,
                    shape = RoundedCornerShape(RelaySpacing.controlRadius),
                    colors = relayOutlinedTextFieldColors(
                        containerColor = SheetBoxBg,
                        unfocusedBorderColor = IdleTileBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.devices_edit_folder),
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = folder,
                    onValueChange = { folder = it },
                    placeholder = { Text("/storage/emulated/0/Download/CrossRelay", fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontFamily = JetBrainsMono, fontSize = 13.sp),
                    shape = RoundedCornerShape(RelaySpacing.controlRadius),
                    colors = relayOutlinedTextFieldColors(
                        containerColor = SheetBoxBg,
                        unfocusedBorderColor = IdleTileBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.devices_edit_policy_label),
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PolicySegmentOption(
                        label = stringResource(R.string.devices_policy_ask),
                        selected = !policy.equals("AutoAccept", ignoreCase = true),
                        onClick = { policy = "AskConfirmation" },
                        modifier = Modifier.weight(1f)
                    )
                    PolicySegmentOption(
                        label = stringResource(R.string.devices_policy_auto),
                        selected = policy.equals("AutoAccept", ignoreCase = true),
                        onClick = { policy = "AutoAccept" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = SheetBoxBorder, thickness = 1.dp)

            WarningPillButton(
                text = stringResource(if (peer.isBlocked) R.string.action_unblock else R.string.action_block),
                onClick = {
                    scope.launch {
                        state.client.setPeerBlocked(peer.id, !peer.isBlocked)
                        state.editingPeer = null
                        state.refreshFromCore()
                        state.showSnackbar(
                            if (peer.isBlocked) "${peer.name} desbloqueado" else "${peer.name} añadido a nodos bloqueados"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                height = 46.dp
            )

            TonalPillButton(
                text = if (confirmUnlink) {
                    "Confirmar desvinculación de ${peer.name}"
                } else {
                    stringResource(R.string.devices_unlink_delete)
                },
                onClick = {
                    if (!confirmUnlink) {
                        confirmUnlink = true
                    } else {
                        scope.launch {
                            state.client.deleteTrustedPeer(peer.id)
                            state.editingPeer = null
                            state.refreshFromCore()
                            state.showSnackbar("${peer.name} desvinculado")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                height = 46.dp,
                bg = DangerUnlinkBg,
                border = DangerUnlinkBorder,
                textColor = DangerUnlinkText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TonalPillButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { state.editingPeer = null },
                    modifier = Modifier.weight(1f),
                    height = 48.dp
                )
                SheetPrimaryPillButton(
                    text = stringResource(R.string.action_save),
                    onClick = {
                        scope.launch {
                            state.client.updateTrustedPeer(
                                peer.id,
                                alias.trim().ifBlank { peer.name },
                                policy,
                                folder.trim()
                            )
                            state.editingPeer = null
                            state.refreshFromCore()
                            state.showSnackbar("Vínculo actualizado")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    height = 48.dp
                )
            }
        }
    }
}

@Composable
private fun PolicySegmentOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(RelaySpacing.controlRadius)
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(shape)
            .background(if (selected) RelayPurpleBg else SheetBoxBg)
            .border(1.dp, if (selected) BorderFocus else IdleTileBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (selected) {
            Icon(
                imageVector = RelayIcons.Check,
                contentDescription = null,
                tint = PureWhite,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = if (selected) PureWhite else TextSecondary,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun FolderPickerSheet(state: CrossRelayStateHolder, hostNavBottom: Dp) {
    val scope = rememberCoroutineScope()
    val rootPath = remember { StorageAccessHelper.externalStorageRoot() }
    val downloadsPath = remember {
        runCatching {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath
        }.getOrDefault("$rootPath/Download")
    }
    val crossRelayPath = remember { StorageAccessHelper.defaultDownloadDirectory() }

    var browsingDir by remember(state.downloadDir) {
        mutableStateOf(state.downloadDir.ifBlank { crossRelayPath })
    }
    var subfolders by remember { mutableStateOf<List<String>>(emptyList()) }
    var creatingNew by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var refreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(browsingDir, refreshTick) {
        subfolders = withContext(Dispatchers.IO) {
            StorageAccessHelper.listSubdirectories(browsingDir)
        }
    }

    val createdTemplate = stringResource(R.string.settings_folder_created_toast, "%1\$s")
    val createErrText = stringResource(R.string.settings_folder_create_error)
    val selectedToast = stringResource(R.string.settings_folder_selected_toast)

    RelayBottomSheet(
        onDismissRequest = { state.showFolderPickerSheet = false },
        hostNavBottom = hostNavBottom
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetHeaderRow(
                title = stringResource(R.string.settings_folder_picker_title),
                subtitle = stringResource(R.string.settings_folder_picker_sub),
                subtitleColor = EmeraldOnline,
                onClose = { state.showFolderPickerSheet = false }
            )

            // Quick POSIX root shortcuts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val quickLocations = listOf(
                    stringResource(R.string.settings_folder_root_chip) to rootPath,
                    stringResource(R.string.settings_folder_downloads_chip) to downloadsPath,
                    stringResource(R.string.settings_folder_crossrelay_chip) to crossRelayPath
                )
                quickLocations.forEach { (chipLabel, chipPath) ->
                    val isCurrent = browsingDir.trimEnd('/') == chipPath.trimEnd('/')
                    Row(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(RelaySpacing.controlRadius))
                            .background(if (isCurrent) RelayPurpleBg else SheetBoxBg)
                            .border(
                                1.dp,
                                if (isCurrent) BorderFocus else IdleTileBorder,
                                RoundedCornerShape(RelaySpacing.controlRadius)
                            )
                            .clickable { browsingDir = chipPath }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isCurrent) {
                            Icon(
                                imageVector = RelayIcons.Check,
                                contentDescription = null,
                                tint = RelayPurpleLight,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = chipLabel,
                            color = if (isCurrent) PureWhite else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
                val parent = File(browsingDir).parentFile?.absolutePath
                if (browsingDir.trimEnd('/') != rootPath.trimEnd('/') && parent != null && parent.length >= rootPath.length) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(RelaySpacing.controlRadius))
                            .background(SheetBoxBg)
                            .border(1.dp, IdleTileBorder, RoundedCornerShape(RelaySpacing.controlRadius))
                            .clickable { browsingDir = parent }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("↑ ..", color = TextSecondary, fontSize = 12.sp, fontFamily = JetBrainsMono)
                    }
                }
            }

            // Live POSIX path box + inline + Nueva carpeta toggle
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(RelaySpacing.controlRadius))
                    .background(SheetBoxBg)
                    .border(1.dp, IdleTileBorder, RoundedCornerShape(RelaySpacing.controlRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RUTA POSIX SELECCIONADA",
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = if (creatingNew) "Cancelar nueva" else stringResource(R.string.settings_folder_new_btn),
                        color = RelayPurpleLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { creatingNew = !creatingNew }
                    )
                }
                Text(
                    text = browsingDir,
                    color = TextBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = JetBrainsMono,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (creatingNew) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        placeholder = { Text(stringResource(R.string.settings_folder_new_placeholder), fontSize = 14.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(RelaySpacing.controlRadius),
                        colors = relayOutlinedTextFieldColors(
                            containerColor = SheetBoxBg,
                            unfocusedBorderColor = IdleTileBorder
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    SheetPrimaryPillButton(
                        text = stringResource(R.string.settings_folder_create),
                        onClick = {
                            val name = newFolderName.trim()
                            if (name.isBlank()) return@SheetPrimaryPillButton
                            scope.launch {
                                val created = withContext(Dispatchers.IO) {
                                    StorageAccessHelper.createSubdirectory(browsingDir, name)
                                }
                                if (created != null) {
                                    browsingDir = created.absolutePath
                                    newFolderName = ""
                                    creatingNew = false
                                    refreshTick++
                                    state.showSnackbar(String.format(createdTemplate, created.name))
                                } else {
                                    state.showSnackbar(createErrText)
                                }
                            }
                        },
                        height = 50.dp
                    )
                }
            }

            if (subfolders.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_folder_empty_subfolders),
                    color = TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SheetBoxBg)
                        .border(1.dp, SheetBoxBorder, RoundedCornerShape(16.dp))
                        .verticalScroll(rememberScrollState())
                ) {
                    subfolders.forEach { name ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    browsingDir = File(browsingDir, name).absolutePath
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RelayIconTile(
                                bg = IdleTileBg,
                                border = IdleTileBorder,
                                tint = TileFolderTint,
                                icon = RelayIcons.Folder,
                                size = 36.dp,
                                iconSize = 18.dp,
                                cornerRadius = 8.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    color = TextBright,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = File(browsingDir, name).absolutePath,
                                    color = TextMuted,
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMono,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HorizontalDivider(color = SheetInnerDivider, thickness = 1.dp)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TonalPillButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { state.showFolderPickerSheet = false },
                    modifier = Modifier.weight(1f),
                    height = 48.dp
                )
                SheetPrimaryPillButton(
                    text = stringResource(R.string.settings_folder_use_this),
                    onClick = {
                        state.downloadDir = browsingDir
                        state.showFolderPickerSheet = false
                        state.showSnackbar(selectedToast)
                    },
                    modifier = Modifier.weight(1.2f),
                    height = 48.dp
                )
            }
        }
    }
}
