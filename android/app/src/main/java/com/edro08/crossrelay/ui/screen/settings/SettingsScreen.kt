package com.edro08.crossrelay.ui.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edro08.crossrelay.R
import com.edro08.crossrelay.core.PeerItem
import com.edro08.crossrelay.storage.StorageAccessHelper
import com.edro08.crossrelay.ui.component.*
import com.edro08.crossrelay.ui.state.RelayFormatters
import com.edro08.crossrelay.ui.theme.*

@Composable
fun SettingsScreen(
    localIp: String,
    activePort: Int,
    deviceName: String,
    downloadDir: String,
    speedLimit: Int,
    visibility: String,
    portMode: String,
    portRangeInputText: String,
    duplicatePolicy: String,
    settingsStatus: String,
    hasAllFilesAccess: Boolean,
    hasNotificationPermission: Boolean,
    hasBatteryOptimizationExemption: Boolean,
    trustedPeers: List<PeerItem>,
    onDeviceNameChange: (String) -> Unit,
    onSpeedChange: (Int) -> Unit,
    onVisibilityChange: (String) -> Unit,
    onPortModeChange: (String) -> Unit,
    onPortRangeInputChange: (String) -> Unit,
    onDuplicatePolicyChange: (String) -> Unit,
    onOpenFolderPicker: () -> Unit,
    onManageAllFiles: () -> Unit,
    onManageNotifications: () -> Unit,
    onManageBattery: () -> Unit,
    onDiagnosePorts: () -> Unit,
    onUnblockPeer: (PeerItem) -> Unit,
    onSave: () -> Unit
) {
    val externalRoot = remember { StorageAccessHelper.externalStorageRoot() }
    val freeBytes = remember(downloadDir) { StorageAccessHelper.getAvailableStorageBytes(downloadDir) }
    val freeLabel = remember(freeBytes) {
        if (freeBytes > 0L) RelayFormatters.formatBytes(freeBytes) else "--"
    }
    val blockedPeers = remember(trustedPeers) { trustedPeers.filter { it.isBlocked } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // Section 1: System Permissions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            SettingsSectionHeader(overline = stringResource(R.string.settings_perms_title))
            Spacer(Modifier.height(6.dp))
            PermissionSettingRow(
                title = stringResource(R.string.settings_perm_storage_title),
                pendingText = stringResource(R.string.settings_perm_storage_pending),
                granted = hasAllFilesAccess,
                onManage = onManageAllFiles
            )
            HorizontalDivider(color = DividerHairline, thickness = 1.dp)
            PermissionSettingRow(
                title = stringResource(R.string.settings_perm_notif_title),
                pendingText = "Activa notificaciones para progreso en segundo plano",
                granted = hasNotificationPermission,
                onManage = onManageNotifications
            )
            HorizontalDivider(color = DividerHairline, thickness = 1.dp)
            PermissionSettingRow(
                title = stringResource(R.string.settings_perm_battery_title),
                pendingText = stringResource(R.string.settings_perm_battery_pending),
                granted = hasBatteryOptimizationExemption,
                onManage = onManageBattery
            )
        }
        HorizontalDivider(color = DividerHairline, thickness = 1.dp)

        // Section 2: Throttling
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsSectionHeader(overline = stringResource(R.string.settings_throttling_title))
            val speedOptions = listOf(
                "0" to stringResource(R.string.settings_speed_unlimited_full),
                "100" to stringResource(R.string.settings_speed_100),
                "50" to stringResource(R.string.settings_speed_50),
                "10" to stringResource(R.string.settings_speed_10)
            )
            val currentSpeedStr = speedLimit.toString()
            val selectedSpeedLabel = speedOptions.firstOrNull { it.first == currentSpeedStr }?.second
                ?: speedOptions.first().second
            RelayDropdown(
                selectedLabel = selectedSpeedLabel,
                options = speedOptions,
                selectedValue = currentSpeedStr,
                onSelect = { onSpeedChange(it.toIntOrNull() ?: 0) }
            )
        }
        HorizontalDivider(color = DividerHairline, thickness = 1.dp)

        // Section 3: Identity & Network
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsSectionHeader(overline = stringResource(R.string.settings_identity_network_title))
                val ipText = localIp.ifBlank { "LAN" }
                Text(
                    text = "● $ipText:$activePort",
                    color = EmeraldOnline,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_device_name_label),
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = deviceName,
                    onValueChange = onDeviceNameChange,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    shape = RoundedCornerShape(RelaySpacing.controlRadius),
                    colors = relayOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val visOptions = listOf(
                "everyone" to stringResource(R.string.settings_vis_all),
                "paired" to stringResource(R.string.settings_vis_paired),
                "hidden" to stringResource(R.string.settings_vis_hidden)
            )
            RelayDropdown(
                label = stringResource(R.string.settings_mdns_label),
                selectedLabel = visOptions.firstOrNull { it.first == visibility }?.second ?: visOptions.first().second,
                options = visOptions,
                selectedValue = visibility,
                onSelect = onVisibilityChange
            )

            val portOptions = listOf(
                "auto" to stringResource(R.string.settings_port_auto),
                "fixed" to stringResource(R.string.settings_port_fixed),
                "range" to stringResource(R.string.settings_port_range)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                RelayDropdown(
                    label = stringResource(R.string.settings_port_policy_label),
                    selectedLabel = portOptions.firstOrNull { it.first == portMode }?.second ?: portOptions.first().second,
                    options = portOptions,
                    selectedValue = portMode,
                    onSelect = onPortModeChange,
                    modifier = Modifier.weight(1f)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_port_range_label),
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    val isAuto = portMode == "auto"
                    OutlinedTextField(
                        value = portRangeInputText,
                        onValueChange = onPortRangeInputChange,
                        readOnly = isAuto,
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = JetBrainsMono,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        shape = RoundedCornerShape(RelaySpacing.controlRadius),
                        colors = relayOutlinedTextFieldColors(
                            containerColor = if (isAuto) ReadonlyInputBg else ObsidianInput,
                            unfocusedBorderColor = if (isAuto) BorderReadonly else BorderFocus,
                            focusedTextColor = if (isAuto) TextMuted else RelayPurpleLight,
                            unfocusedTextColor = if (isAuto) TextMuted else RelayPurpleLight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    )
                }
            }

            PurpleTintedPillButton(
                text = stringResource(R.string.settings_diagnose_ports),
                onClick = onDiagnosePorts,
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp
            )
        }
        HorizontalDivider(color = DividerHairline, thickness = 1.dp)

        // Section 4: Storage & Files
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsSectionHeader(overline = stringResource(R.string.settings_files_title))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_global_folder_label),
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.action_change),
                        color = RelayPurpleLight,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(RelaySpacing.pillRadius))
                            .clickable(onClick = onOpenFolderPicker)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(RelaySpacing.controlRadius))
                        .background(ObsidianInput)
                        .border(1.dp, BorderInput, RoundedCornerShape(RelaySpacing.controlRadius))
                        .clickable(onClick = onOpenFolderPicker)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = RelayIcons.Folder,
                                contentDescription = null,
                                tint = TileFolderTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = RelayFormatters.formatShortPosixPath(downloadDir, externalRoot),
                                color = PureWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        RectangularStatusBadge(
                            text = stringResource(R.string.settings_free_space, freeLabel),
                            tone = StatusTone.Success,
                            mono = true
                        )
                    }
                    Text(
                        text = downloadDir,
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMono,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val dupOptions = listOf(
                "rename" to stringResource(R.string.settings_dup_rename),
                "overwrite" to stringResource(R.string.settings_dup_overwrite),
                "skip" to stringResource(R.string.settings_dup_skip)
            )
            RelayDropdown(
                label = stringResource(R.string.settings_duplicates_label),
                selectedLabel = dupOptions.firstOrNull { it.first == duplicatePolicy }?.second ?: dupOptions.first().second,
                options = dupOptions,
                selectedValue = duplicatePolicy,
                onSelect = onDuplicatePolicyChange
            )
        }
        HorizontalDivider(color = DividerHairline, thickness = 1.dp)

        // Section 5: Blocked Peers
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsSectionHeader(overline = stringResource(R.string.settings_blocked_title))
                val countLabel = if (blockedPeers.size == 1) {
                    stringResource(R.string.settings_blocked_count_one)
                } else {
                    stringResource(R.string.settings_blocked_count_many, blockedPeers.size)
                }
                Text(
                    text = countLabel,
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMono
                )
            }

            if (blockedPeers.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_blocked_empty),
                    color = TextMuted,
                    fontSize = 14.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    blockedPeers.forEach { peer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(RelaySpacing.controlRadius))
                                .background(IdleChipBg)
                                .border(1.dp, RoseDangerBorder, RoundedCornerShape(RelaySpacing.controlRadius))
                                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = peer.name,
                                color = RoseDangerText,
                                fontSize = 14.sp,
                                fontFamily = JetBrainsMono,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            TonalPillButton(
                                text = stringResource(R.string.action_unblock),
                                onClick = { onUnblockPeer(peer) },
                                height = 40.dp
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = DividerHairline, thickness = 1.dp)

        // Global Save CTA
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrimaryGradientPillButton(
                text = stringResource(R.string.action_save_settings),
                onClick = onSave,
                modifier = Modifier.fillMaxWidth()
            )
            if (settingsStatus.isNotBlank()) {
                Text(
                    text = settingsStatus,
                    color = EmeraldOnline,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMono
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PermissionSettingRow(
    title: String,
    pendingText: String,
    granted: Boolean,
    onManage: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onManage)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = PureWhite,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!granted) {
                Text(
                    text = pendingText,
                    color = AmberStatus,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RectangularStatusBadge(
                text = stringResource(
                    if (granted) R.string.settings_perm_active else R.string.settings_perm_inactive
                ),
                tone = if (granted) StatusTone.Success else StatusTone.Warning,
                mono = true
            )
            Icon(
                imageVector = RelayIcons.ChevronRight,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
