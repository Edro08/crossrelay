package com.edro08.crossrelay.ui.navigation

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.edro08.crossrelay.R
import com.edro08.crossrelay.storage.StorageAccessHelper
import com.edro08.crossrelay.ui.component.FramelessIconButton
import com.edro08.crossrelay.ui.component.RelayIcons
import com.edro08.crossrelay.ui.component.RelayModalSheets
import com.edro08.crossrelay.ui.screen.devices.DevicesScreen
import com.edro08.crossrelay.ui.screen.history.HistoryScreen
import com.edro08.crossrelay.ui.screen.receive.ReceiveScreen
import com.edro08.crossrelay.ui.screen.send.SendScreen
import com.edro08.crossrelay.ui.screen.settings.SettingsScreen
import com.edro08.crossrelay.ui.state.RelayViewModel
import com.edro08.crossrelay.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RelayTab(@param:StringRes val labelRes: Int, val icon: ImageVector) {
    Send(R.string.nav_send, RelayIcons.SendPlane),
    Receive(R.string.nav_receive, RelayIcons.DownloadTray),
    Devices(R.string.nav_devices, RelayIcons.Monitor),
    History(R.string.nav_history, RelayIcons.Clock),
    Settings(R.string.nav_settings, RelayIcons.SettingsSliders)
}

private val DockTabs = listOf(RelayTab.Send, RelayTab.Receive, RelayTab.Devices, RelayTab.History)

@Composable
fun AppNavigation(
    relayViewModel: RelayViewModel,
    sharedPaths: List<String> = emptyList(),
    onManageAllFilesAccess: () -> Unit,
    onManageNotifications: () -> Unit,
    onManageBatteryOptimization: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val state = relayViewModel.state
    val snackbarHostState = remember { SnackbarHostState() }

    val currentTab = relayViewModel.currentTab

    fun refreshPermissionsAndNet() {
        state.refreshLocalNetworkInfo()
        state.hasNotificationPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        state.hasBatteryOptimizationExemption = StorageAccessHelper.isIgnoringBatteryOptimizations(context)
    }

    DisposableEffect(lifecycleOwner) {
        refreshPermissionsAndNet()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissionsAndNet()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = currentTab == RelayTab.Settings) {
        relayViewModel.currentTab = relayViewModel.previousTab
    }

    LaunchedEffect(state.snackbarEvent) {
        val event = state.snackbarEvent ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(message = event.second, duration = SnackbarDuration.Short)
    }

    val filesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            uris.forEach { uri ->
                val resolved = StorageAccessHelper.resolveRealPath(context, uri)
                if (resolved != null) {
                    withContext(Dispatchers.Main) {
                        state.addFilePath(resolved)
                    }
                }
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        uri?.let { StorageAccessHelper.resolveTreePath(it) }?.let { state.addFolderPath(it) }
    }

    LaunchedEffect(sharedPaths) { state.addSharedPaths(sharedPaths) }

    Scaffold(
        containerColor = PitchBlack,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(RelaySpacing.controlRadius))
                        .background(SnackbarBg)
                        .border(1.dp, SnackbarBorder, RoundedCornerShape(RelaySpacing.controlRadius))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "✓",
                        color = EmeraldOnline,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = data.visuals.message,
                        color = PureWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PitchBlack)
                    .statusBarsPadding()
            ) {
                if (currentTab == RelayTab.Settings) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .padding(start = 8.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FramelessIconButton(
                            icon = RelayIcons.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back),
                            onClick = { relayViewModel.currentTab = relayViewModel.previousTab },
                            tint = PureWhite,
                            size = 48.dp,
                            iconSize = 24.dp
                        )
                        Spacer(Modifier.width(4.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_title),
                                color = PureWhite,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val ipPart = state.localIp.ifBlank { "LAN" }
                            val statusText = if (state.controlPort > 0) {
                                "$ipPart · ${stringResource(R.string.status_online_ports, state.activePort)}"
                            } else {
                                stringResource(R.string.status_starting_core)
                            }
                            Text(
                                text = statusText,
                                color = if (state.controlPort > 0) TextMuted else RelayPurpleLight,
                                fontSize = 12.sp,
                                fontFamily = JetBrainsMono,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .padding(start = 16.dp, end = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                color = PureWhite,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp
                            )
                            val ipLabel = state.localIp.ifBlank { "Sin LAN" }
                            val dotColor = if (state.controlPort > 0) EmeraldOnline else WarningAmber
                            val headerSub = buildAnnotatedString {
                                withStyle(SpanStyle(color = dotColor)) { append("●") }
                                withStyle(SpanStyle(color = TextMuted, fontFamily = PlusJakartaSans)) {
                                    append(" ${state.deviceName} · ")
                                }
                                withStyle(SpanStyle(color = TextSecondary, fontFamily = JetBrainsMono)) {
                                    append(ipLabel)
                                }
                            }
                            Text(
                                text = headerSub,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FramelessIconButton(
                            icon = RelayIcons.SettingsSliders,
                            contentDescription = stringResource(R.string.nav_settings),
                            onClick = {
                                relayViewModel.previousTab = currentTab
                                relayViewModel.currentTab = RelayTab.Settings
                                scope.launch { state.refreshFromCore() }
                            },
                            tint = TextSecondary,
                            size = 48.dp,
                            iconSize = 24.dp
                        )
                    }
                }
                HorizontalDivider(color = BorderSubtle, thickness = 1.dp)
            }
        },
        bottomBar = {
            if (currentTab != RelayTab.Settings) {
                FloatingBottomDock(
                    currentTab = currentTab,
                    onSelectTab = { tab ->
                        relayViewModel.currentTab = tab
                        scope.launch { state.refreshFromCore() }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PitchBlack)
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            when (currentTab) {
                RelayTab.Send -> SendScreen(
                    queue = state.queue,
                    outgoingActive = state.outgoingActive,
                    outgoingPaused = state.outgoingPaused,
                    outgoingJustCompleted = state.outgoingJustCompleted,
                    outgoingProgress = state.outgoingProgress,
                    outgoingSpeed = state.outgoingSpeedText,
                    outgoingBytesTransferred = state.outgoingBytesTransferred,
                    outgoingTotalBytes = state.outgoingTotalBytes,
                    outgoingEtaText = state.outgoingEtaText,
                    outgoingCurrentFile = state.outgoingCurrentFile,
                    outgoingTargetName = state.outgoingTargetName,
                    onPickFiles = { filesPicker.launch(arrayOf("*/*")) },
                    onPickFolder = { folderPicker.launch(null) },
                    onRemoveItem = { state.removeQueueItem(it) },
                    onClearQueue = { state.clearQueue() },
                    onOpenSelectPeer = { state.showPeerSheet = true },
                    onTogglePause = { state.togglePause() },
                    onCancelOutgoing = { state.cancelOutgoing() },
                    onNewBatch = { state.resetAfterSendDone() },
                    onViewHistory = { relayViewModel.currentTab = RelayTab.History }
                )
                RelayTab.Receive -> ReceiveScreen(
                    localIp = state.localIp,
                    activePort = state.activePort,
                    incomingActive = state.incomingActive,
                    incomingJustCompleted = state.incomingJustCompleted,
                    incomingProgress = state.incomingProgress,
                    incomingSpeed = state.incomingSpeedText,
                    incomingBytesTransferred = state.incomingBytesTransferred,
                    incomingTotalBytes = state.incomingTotalBytes,
                    incomingEtaText = state.incomingEtaText,
                    incomingCurrentFile = state.incomingCurrentFile,
                    incomingSenderName = state.incomingSenderName,
                    incomingTotalFiles = state.incomingTotalFiles,
                    incomingFiles = state.incomingFiles,
                    onCopyAddress = {
                        val displayIp = state.localIp.ifBlank { "127.0.0.1" }
                        val addr = "$displayIp:${state.activePort}"
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("CrossRelay LAN", addr))
                        state.showSnackbar("IP local copiada: $addr")
                    },
                    onCancelIncoming = { state.cancelIncoming() },
                    onOpenFolder = {
                        if (!StorageAccessHelper.openDownloadFolder(context)) {
                            state.showSnackbar("Descargas en: ${state.downloadDir}")
                        }
                    },
                    onClearView = { state.clearIncomingView() }
                )
                RelayTab.Devices -> DevicesScreen(
                    trustedPeers = state.trustedPeers,
                    onOpenPairRadar = {
                        state.showPairRadarSheet = true
                        scope.launch { state.refreshFromCore() }
                    },
                    onEditPeer = { state.editingPeer = it }
                )
                RelayTab.History -> HistoryScreen(
                    history = state.history,
                    onClearHistory = { state.clearHistory() }
                )
                RelayTab.Settings -> SettingsScreen(
                    localIp = state.localIp,
                    activePort = state.activePort,
                    deviceName = state.deviceName,
                    downloadDir = state.downloadDir,
                    speedLimit = state.speedLimit,
                    visibility = state.visibility,
                    portMode = state.portMode,
                    portRangeInputText = state.portRangeInputText,
                    duplicatePolicy = state.duplicatePolicy,
                    settingsStatus = state.settingsStatus,
                    hasAllFilesAccess = state.hasAllFilesAccess,
                    hasNotificationPermission = state.hasNotificationPermission,
                    hasBatteryOptimizationExemption = state.hasBatteryOptimizationExemption,
                    trustedPeers = state.trustedPeers,
                    onDeviceNameChange = { state.deviceName = it },
                    onSpeedChange = { speed ->
                        state.speedLimit = speed
                        state.persistSettings(speed)
                    },
                    onVisibilityChange = { state.visibility = it },
                    onPortModeChange = { state.updatePortMode(it) },
                    onPortRangeInputChange = { state.updatePortInputText(it) },
                    onDuplicatePolicyChange = { state.duplicatePolicy = it },
                    onOpenFolderPicker = { state.showFolderPickerSheet = true },
                    onManageAllFiles = onManageAllFilesAccess,
                    onManageNotifications = onManageNotifications,
                    onManageBattery = onManageBatteryOptimization,
                    onDiagnosePorts = { state.openDiagnostics() },
                    onUnblockPeer = { peer ->
                        scope.launch {
                            state.client.setPeerBlocked(peer.id, false)
                            state.refreshFromCore()
                            state.showSnackbar("${peer.name} desbloqueado")
                        }
                    },
                    onSave = { state.persistSettings() }
                )
            }
        }
    }

    RelayModalSheets(state = state)
}

@Composable
private fun FloatingBottomDock(
    currentTab: RelayTab,
    onSelectTab: (RelayTab) -> Unit
) {
    val dockShape = RoundedCornerShape(RelaySpacing.dockRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(PitchBlack)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(dockShape)
                .background(ObsidianNav)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockTabs.forEach { tab ->
                val selected = currentTab == tab
                val label = stringResource(tab.labelRes)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(tab) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        RelayPurpleMid.copy(alpha = 0.24f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width / 2f, 0f),
                                    radius = size.width * 0.55f
                                )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .width(40.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                                .background(RelayPurpleLight)
                        )
                    }
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = label,
                        tint = if (selected) RelayPurpleLight else NavIdle,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
