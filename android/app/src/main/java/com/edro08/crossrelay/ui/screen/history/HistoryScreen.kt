package com.edro08.crossrelay.ui.screen.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.edro08.crossrelay.ui.state.HistoryEntry
import com.edro08.crossrelay.ui.theme.*

private enum class HistoryFilter { ALL, SENT, RECEIVED }

@Composable
fun HistoryScreen(
    history: List<HistoryEntry>,
    onClearHistory: () -> Unit
) {
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val sentCount = remember(history) { history.count { it.direction.contains("Enviado") } }
    val recvCount = remember(history) { history.count { it.direction.contains("Recibido") } }
    val filtered = remember(history, filter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        history.filter { entry ->
            val isSent = entry.direction.contains("Enviado")
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.SENT -> isSent
                HistoryFilter.RECEIVED -> !isSent
            }
            val matchesQuery = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                entry.peerName.lowercase().contains(q) ||
                entry.sizeText.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.history_search_hint),
                        fontSize = 15.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = RelayIcons.Search,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(RelaySpacing.controlRadius),
                colors = relayOutlinedTextFieldColors(
                    containerColor = SearchInputBg,
                    unfocusedBorderColor = SearchInputBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            )

            Box {
                val isFiltered = filter != HistoryFilter.ALL
                val activeVisual = isFiltered || filterMenuExpanded
                val filterShape = RoundedCornerShape(RelaySpacing.tileRadius)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(filterShape)
                        .background(if (activeVisual) ChipSelectedBg else IdleChipBg)
                        .border(1.dp, if (activeVisual) BorderFocus else BorderInput, filterShape)
                        .clickable { filterMenuExpanded = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = RelayIcons.Filter,
                        contentDescription = stringResource(R.string.history_filter_cd),
                        tint = if (isFiltered) RelayPurpleLight else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    if (isFiltered) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(RelayPurpleLight)
                                .border(1.dp, PitchBlack, CircleShape)
                        )
                    }
                }

                val filterOptions = listOf(
                    HistoryFilter.ALL to stringResource(R.string.history_filter_all, history.size),
                    HistoryFilter.SENT to stringResource(R.string.history_filter_sent, sentCount),
                    HistoryFilter.RECEIVED to stringResource(R.string.history_filter_received, recvCount)
                )
                DropdownMenu(
                    expanded = filterMenuExpanded,
                    onDismissRequest = { filterMenuExpanded = false },
                    containerColor = SurfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderInput)
                ) {
                    filterOptions.forEach { (opt, label) ->
                        val isSelected = opt == filter
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    color = if (isSelected) PureWhite else TextSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            trailingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = RelayIcons.Check,
                                        contentDescription = null,
                                        tint = RelayPurpleLight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.background(if (isSelected) RelayPurpleBg else Color.Transparent),
                            onClick = {
                                filter = opt
                                filterMenuExpanded = false
                            }
                        )
                    }
                }
            }

            SquareIconButton(
                icon = RelayIcons.Trash,
                contentDescription = stringResource(R.string.history_clear_all),
                onClick = onClearHistory,
                size = 48.dp,
                iconSize = 20.dp,
                enabled = history.isNotEmpty(),
                bg = RoseDangerBg,
                border = RoseDangerBorder,
                tint = RoseDanger
            )
        }
        HorizontalDivider(color = BorderSubtle, thickness = 1.dp)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (filtered.isEmpty()) {
                CardlessEmptyState(
                    icon = RelayIcons.Clock,
                    iconBg = IconTileBg,
                    iconBorder = IconTileBorder,
                    iconTint = RelayPurpleLight,
                    title = stringResource(R.string.history_empty_title),
                    subtitle = stringResource(R.string.history_empty_subtitle),
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered) { item ->
                        val isSent = item.direction.contains("Enviado")
                        val peerLabel = item.peerName.ifBlank { "Equipo remoto" }
                        val actionPrefix = if (isSent) "Enviado a " else "Recibido de "
                        val timeText = item.timeLabel.ifBlank { item.subtitle }
                        val statusLabel = stringResource(
                            if (item.isSuccess) R.string.history_status_done else R.string.history_status_interrupted
                        )
                        UnifiedRowItem(
                            leading = {
                                if (isSent) {
                                    RelayIconTile(
                                        bg = IconTileBg,
                                        border = IconTileBorder,
                                        tint = RelayPurpleLight,
                                        icon = RelayIcons.ArrowUp
                                    )
                                } else {
                                    RelayIconTile(
                                        bg = TileRecvBg,
                                        border = TileFileBorder,
                                        tint = TileRecvArrowTint,
                                        icon = RelayIcons.ArrowDown
                                    )
                                }
                            },
                            title = item.title,
                            subtitle = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val meta = buildAnnotatedString {
                                        withStyle(SpanStyle(color = TextSecondary)) { append(actionPrefix) }
                                        withStyle(SpanStyle(color = PureWhite, fontWeight = FontWeight.Medium)) {
                                            append(peerLabel)
                                        }
                                        if (timeText.isNotBlank()) {
                                            withStyle(SpanStyle(color = TextMuted)) { append(" • ") }
                                            withStyle(SpanStyle(color = TextMuted, fontFamily = JetBrainsMono)) {
                                                append(timeText)
                                            }
                                        }
                                    }
                                    Text(
                                        text = meta,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.speedText.isNotBlank()) {
                                        Text(
                                            text = item.speedText,
                                            color = RelayPurpleLight,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = JetBrainsMono,
                                            maxLines = 1
                                        )
                                    }
                                }
                            },
                            trailing = {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (item.sizeText.isNotBlank()) {
                                        Text(
                                            text = item.sizeText,
                                            color = TextBright,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = JetBrainsMono
                                        )
                                    }
                                    RectangularStatusBadge(
                                        text = statusLabel,
                                        tone = if (item.isSuccess) StatusTone.Success else StatusTone.Warning
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
