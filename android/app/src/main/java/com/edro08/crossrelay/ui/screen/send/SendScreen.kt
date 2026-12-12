package com.edro08.crossrelay.ui.screen.send

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edro08.crossrelay.R
import com.edro08.crossrelay.ui.component.*
import com.edro08.crossrelay.ui.state.QueueEntry
import com.edro08.crossrelay.ui.state.RelayFormatters
import com.edro08.crossrelay.ui.theme.*

@Composable
fun SendScreen(
    queue: List<QueueEntry>,
    outgoingActive: Boolean,
    outgoingPaused: Boolean,
    outgoingJustCompleted: Boolean,
    outgoingProgress: Float,
    outgoingSpeed: String,
    outgoingBytesTransferred: Long,
    outgoingTotalBytes: Long,
    outgoingEtaText: String,
    outgoingCurrentFile: String,
    outgoingTargetName: String,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onRemoveItem: (QueueEntry) -> Unit,
    onClearQueue: () -> Unit,
    onOpenSelectPeer: () -> Unit,
    onTogglePause: () -> Unit,
    onCancelOutgoing: () -> Unit,
    onNewBatch: () -> Unit,
    onViewHistory: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .alpha(if (outgoingActive) 0.5f else 1f)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = stringResource(R.string.send_queue_title),
                    color = PureWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                if (queue.isNotEmpty()) {
                    Text(
                        text = " · ${queue.size}",
                        color = RelayPurpleLight,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = JetBrainsMono
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SquareIconButton(
                    icon = RelayIcons.FilePlus,
                    contentDescription = stringResource(R.string.send_add_files_cd),
                    onClick = onPickFiles,
                    size = 40.dp,
                    iconSize = 18.dp,
                    enabled = !outgoingActive,
                    bg = TileFileBg,
                    border = TileFileBorder,
                    tint = TileFileTint
                )
                SquareIconButton(
                    icon = RelayIcons.FolderPlus,
                    contentDescription = stringResource(R.string.send_add_folder_cd),
                    onClick = onPickFolder,
                    size = 40.dp,
                    iconSize = 18.dp,
                    enabled = !outgoingActive,
                    bg = TileFolderBg,
                    border = TileFolderBorder,
                    tint = TileFolderTint
                )
                if (queue.isNotEmpty()) {
                    SquareIconButton(
                        icon = RelayIcons.Trash,
                        contentDescription = stringResource(R.string.send_clear_all),
                        onClick = onClearQueue,
                        size = 40.dp,
                        iconSize = 18.dp,
                        enabled = !outgoingActive,
                        bg = RoseDangerBg,
                        border = RoseDangerBorder,
                        tint = RoseDanger
                    )
                }
            }
        }
        HorizontalDivider(color = BorderSubtle, thickness = 1.dp)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (queue.isEmpty() && !outgoingActive && !outgoingJustCompleted) {
                CardlessEmptyState(
                    icon = RelayIcons.UploadTray,
                    iconBg = IconTileBg,
                    iconBorder = IconTileBorder,
                    iconTint = RelayPurpleLight,
                    title = stringResource(R.string.send_queue_empty_title),
                    subtitle = stringResource(R.string.send_queue_empty_subtitle),
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(queue, key = { it.path }) { item ->
                        val kindLabel = stringResource(
                            if (item.isDirectory) R.string.send_kind_folder else R.string.send_kind_file
                        )
                        UnifiedRowItem(
                            leading = { KindIconTile(item.isDirectory) },
                            title = item.name,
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
                                        append(item.parentPath)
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
                                when {
                                    outgoingActive -> {
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = item.sizeLabel,
                                                color = TextBright,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = JetBrainsMono
                                            )
                                            RectangularStatusBadge(
                                                text = if (outgoingPaused) "En pausa" else "Enviando",
                                                tone = if (outgoingPaused) StatusTone.Warning else StatusTone.Active
                                            )
                                        }
                                    }
                                    outgoingJustCompleted -> {
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = item.sizeLabel,
                                                color = TextBright,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = JetBrainsMono
                                            )
                                            RectangularStatusBadge(
                                                text = stringResource(R.string.send_done_badge),
                                                tone = StatusTone.Success
                                            )
                                        }
                                    }
                                    else -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = item.sizeLabel,
                                                color = TextBright,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = JetBrainsMono
                                            )
                                            FramelessIconButton(
                                                icon = RelayIcons.Close,
                                                contentDescription = stringResource(R.string.action_remove),
                                                onClick = { onRemoveItem(item) },
                                                tint = TextSubtleIcon,
                                                size = 36.dp,
                                                iconSize = 18.dp
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        val targetLabel = outgoingTargetName.ifBlank { "Equipo remoto" }
        val totalBytes = outgoingTotalBytes.takeIf { it > 0L } ?: queue.sumOf { it.sizeBytes }
        when {
            outgoingActive -> {
                val transferredStr = RelayFormatters.formatBytes(outgoingBytesTransferred)
                val totalStr = if (totalBytes > 0L) RelayFormatters.formatBytes(totalBytes) else "--"
                DockedTransferFooter(
                    progress = outgoingProgress,
                    isCompleted = false,
                    title = stringResource(
                        if (outgoingPaused) R.string.send_paused_to else R.string.send_sending_to,
                        targetLabel
                    ),
                    badgeText = null,
                    badgeTone = if (outgoingPaused) StatusTone.Warning else StatusTone.Active,
                    metricsText = "$transferredStr de $totalStr",
                    speedText = if (outgoingPaused) "Pausado" else outgoingSpeed,
                    etaText = if (outgoingPaused) "" else outgoingEtaText,
                    currentFileText = outgoingCurrentFile.ifBlank { queue.firstOrNull()?.name.orEmpty() },
                    actions = {
                        TonalPillButton(
                            text = stringResource(if (outgoingPaused) R.string.action_resume else R.string.action_pause),
                            onClick = onTogglePause,
                            modifier = Modifier.weight(1f),
                            height = 44.dp
                        )
                        DangerPillButton(
                            text = stringResource(R.string.action_cancel),
                            onClick = onCancelOutgoing,
                            modifier = Modifier.weight(1f),
                            height = 44.dp
                        )
                    }
                )
            }
            outgoingJustCompleted -> {
                val totalStr = if (totalBytes > 0L) RelayFormatters.formatBytes(totalBytes) else ""
                DockedTransferFooter(
                    progress = 1f,
                    isCompleted = true,
                    title = stringResource(R.string.send_done_to, targetLabel),
                    badgeText = stringResource(R.string.send_done_badge),
                    badgeTone = StatusTone.Success,
                    metricsText = if (totalStr.isNotBlank()) "$totalStr de $totalStr" else "",
                    speedText = outgoingSpeed,
                    etaText = stringResource(R.string.send_done_badge),
                    currentFileText = outgoingCurrentFile,
                    actions = {
                        TonalPillButton(
                            text = stringResource(R.string.send_new_batch),
                            onClick = onNewBatch,
                            modifier = Modifier.weight(1f),
                            height = 44.dp
                        )
                        PurpleTintedPillButton(
                            text = stringResource(R.string.send_view_history),
                            onClick = onViewHistory,
                            modifier = Modifier.weight(1f),
                            height = 44.dp
                        )
                    }
                )
            }
            queue.isNotEmpty() -> {
                val batchSizeText = if (totalBytes > 0L) {
                    RelayFormatters.formatBytes(totalBytes)
                } else {
                    "${queue.size}"
                }
                val ctaLabel = if (queue.size == 1) {
                    stringResource(R.string.send_batch_cta_single, batchSizeText)
                } else {
                    stringResource(R.string.send_batch_cta_multi, queue.size, batchSizeText)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FooterSurface)
                ) {
                    HorizontalDivider(color = BorderFooter, thickness = 1.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)
                    ) {
                        PrimaryGradientPillButton(
                            text = ctaLabel,
                            onClick = onOpenSelectPeer,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
