package com.edro08.crossrelay.ui.screen.receive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edro08.crossrelay.R
import com.edro08.crossrelay.ui.component.*
import com.edro08.crossrelay.ui.state.IncomingFileEntry
import com.edro08.crossrelay.ui.state.RelayFormatters
import com.edro08.crossrelay.ui.theme.*

@Composable
fun ReceiveScreen(
    localIp: String,
    activePort: Int,
    incomingActive: Boolean,
    incomingJustCompleted: Boolean,
    incomingProgress: Float,
    incomingSpeed: String,
    incomingBytesTransferred: Long,
    incomingTotalBytes: Long,
    incomingEtaText: String,
    incomingCurrentFile: String,
    incomingSenderName: String,
    incomingTotalFiles: Int,
    incomingFiles: List<IncomingFileEntry>,
    onCopyAddress: () -> Unit,
    onCancelIncoming: () -> Unit,
    onOpenFolder: () -> Unit,
    onClearView: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (incomingFiles.isEmpty() && !incomingActive && !incomingJustCompleted) {
                CardlessEmptyState(
                    icon = RelayIcons.DownloadTray,
                    iconBg = TileRecvBg,
                    iconBorder = TileFileBorder,
                    iconTint = TileRecvArrowTint,
                    title = stringResource(R.string.receive_ready_title),
                    subtitle = stringResource(R.string.receive_ready_subtitle),
                    modifier = Modifier.align(Alignment.Center),
                    actionSlot = {
                        val displayIp = localIp.ifBlank { "127.0.0.1" }
                        Row(
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(RelaySpacing.pillRadius))
                                .background(IdleChipBg)
                                .border(1.dp, BorderInput, RoundedCornerShape(RelaySpacing.pillRadius))
                                .clickable(onClick = onCopyAddress)
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldOnline)
                            )
                            Text(
                                text = stringResource(R.string.receive_copy_ip, displayIp, activePort),
                                color = RelayPurpleLight,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = JetBrainsMono
                            )
                        }
                    }
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(incomingFiles) { entry ->
                        val (badgeText, badgeTone) = when {
                            entry.done -> stringResource(R.string.receive_status_verified) to StatusTone.Success
                            entry.isActive -> stringResource(R.string.receive_status_receiving) to StatusTone.Active
                            else -> stringResource(R.string.receive_status_waiting) to StatusTone.Idle
                        }
                        val kindLabel = stringResource(
                            if (entry.isDirectory) R.string.send_kind_folder else R.string.send_kind_file
                        )
                        UnifiedRowItem(
                            leading = { KindIconTile(entry.isDirectory) },
                            title = entry.name,
                            subtitle = {
                                val meta = buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            color = TextBright,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = PlusJakartaSans
                                        )
                                    ) {
                                        append(kindLabel)
                                    }
                                    withStyle(SpanStyle(color = TextMuted)) { append(" • ") }
                                    withStyle(SpanStyle(color = TextMuted, fontFamily = JetBrainsMono)) {
                                        append(entry.relativePath)
                                    }
                                }
                                Text(
                                    text = meta,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailing = {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (entry.sizeBytes > 0L) {
                                        Text(
                                            text = RelayFormatters.formatBytes(entry.sizeBytes),
                                            color = TextBright,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = JetBrainsMono
                                        )
                                    }
                                    RectangularStatusBadge(text = badgeText, tone = badgeTone)
                                }
                            }
                        )
                    }
                    if (incomingTotalFiles > incomingFiles.size) {
                        item {
                            Text(
                                text = stringResource(R.string.receive_capped_footer, incomingTotalFiles),
                                color = TextMuted,
                                fontSize = 12.sp,
                                fontFamily = JetBrainsMono,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        val sender = incomingSenderName.ifBlank { "Equipo remoto" }
        val transferredStr = RelayFormatters.formatBytes(incomingBytesTransferred)
        val totalStr = if (incomingTotalBytes > 0L) RelayFormatters.formatBytes(incomingTotalBytes) else "--"
        when {
            incomingActive -> {
                DockedTransferFooter(
                    progress = incomingProgress,
                    isCompleted = false,
                    title = stringResource(R.string.receive_from_peer, sender),
                    badgeText = stringResource(R.string.receive_status_receiving),
                    badgeTone = StatusTone.Active,
                    badgeDot = false,
                    metricsText = "$transferredStr de $totalStr",
                    speedText = incomingSpeed,
                    etaText = incomingEtaText,
                    currentFileText = incomingCurrentFile,
                    actions = {
                        DangerPillButton(
                            text = stringResource(R.string.receive_cancel),
                            onClick = onCancelIncoming,
                            modifier = Modifier.fillMaxWidth(),
                            height = 44.dp
                        )
                    }
                )
            }
            incomingJustCompleted -> {
                val summaryBytes = if (incomingTotalBytes > 0L) totalStr else transferredStr
                val metrics = if (summaryBytes != "0 B") "$summaryBytes de $summaryBytes" else ""
                DockedTransferFooter(
                    progress = 1f,
                    isCompleted = true,
                    title = stringResource(R.string.receive_done_from_peer, sender),
                    badgeText = stringResource(R.string.receive_status_completed),
                    badgeTone = StatusTone.Success,
                    metricsText = metrics,
                    speedText = incomingSpeed,
                    etaText = stringResource(R.string.receive_status_completed),
                    currentFileText = incomingCurrentFile,
                    actions = {
                        PurpleTintedPillButton(
                            text = stringResource(R.string.receive_open_folder),
                            onClick = onOpenFolder,
                            modifier = Modifier.weight(1f),
                            height = 44.dp
                        )
                        TonalPillButton(
                            text = stringResource(R.string.receive_clear_view),
                            onClick = onClearView,
                            modifier = Modifier.weight(1f),
                            height = 44.dp
                        )
                    }
                )
            }
        }
    }
}
