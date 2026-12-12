package com.edro08.crossrelay.ui.screen.devices

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edro08.crossrelay.R
import com.edro08.crossrelay.core.PeerItem
import com.edro08.crossrelay.ui.component.*
import com.edro08.crossrelay.ui.theme.*

@Composable
fun DevicesScreen(
    trustedPeers: List<PeerItem>,
    onOpenPairRadar: () -> Unit,
    onEditPeer: (PeerItem) -> Unit
) {
    val activeTrusted = trustedPeers.filter { !it.isBlocked }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            PrimaryGradientPillButton(
                text = stringResource(R.string.devices_pair_new),
                onClick = onOpenPairRadar,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = RelayIcons.Plus
            )
        }
        HorizontalDivider(color = BorderSubtle, thickness = 1.dp)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (activeTrusted.isEmpty()) {
                CardlessEmptyState(
                    icon = RelayIcons.Monitor,
                    iconBg = IconTileBg,
                    iconBorder = IconTileBorder,
                    iconTint = RelayPurpleLight,
                    title = stringResource(R.string.devices_trusted_empty_title),
                    subtitle = stringResource(R.string.devices_trusted_empty_subtitle),
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(activeTrusted, key = { it.id }) { peer ->
                        val osBadgeLabel = formatPeerOsBadge(peer.os)
                        val isAuto = peer.policy.equals("AutoAccept", ignoreCase = true)
                        val policyLabel = stringResource(
                            if (isAuto) R.string.devices_policy_auto else R.string.devices_policy_ask
                        )
                        val endpoint = if (peer.ip.isNotBlank()) "${peer.ip}:${peer.port}" else "LAN"
                        val statusText = if (peer.isOnline) {
                            "● En línea · $endpoint"
                        } else {
                            "● Desconectado · $endpoint"
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                PeerOsIconTile(os = peer.os, isOnline = peer.isOnline)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = peer.name,
                                            color = PureWhite,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        RectangularStatusBadge(
                                            text = osBadgeLabel,
                                            tone = if (peer.isOnline) StatusTone.Active else StatusTone.Idle,
                                            mono = true
                                        )
                                    }
                                    Text(
                                        text = statusText,
                                        color = if (peer.isOnline) EmeraldOnline else TextMuted,
                                        fontSize = 12.sp,
                                        fontFamily = JetBrainsMono,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = stringResource(R.string.devices_receive_policy_prefix),
                                            color = TextMuted,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = policyLabel,
                                            color = if (isAuto) EmeraldOnline else TextBright,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                FramelessIconButton(
                                    icon = RelayIcons.EditPencil,
                                    contentDescription = peer.name,
                                    onClick = { onEditPeer(peer) },
                                    tint = TextSecondary,
                                    size = 44.dp,
                                    iconSize = 18.dp
                                )
                            }
                            HorizontalDivider(color = DividerHairline, thickness = 1.dp)
                        }
                    }
                }
            }
        }
    }
}

private fun formatPeerOsBadge(rawOs: String): String {
    val norm = rawOs.trim().lowercase()
    return when {
        norm.contains("win") -> "WINDOWS"
        norm.contains("linux") || norm.contains("arch") -> "LINUX"
        norm.contains("android") -> "ANDROID"
        norm.contains("mac") || norm.contains("darwin") -> "MACOS"
        norm.isBlank() || norm == "unknown" -> "LAN"
        else -> rawOs.trim().uppercase()
    }
}
