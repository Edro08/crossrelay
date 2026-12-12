package com.edro08.crossrelay.ui.component

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edro08.crossrelay.ui.theme.*
import kotlin.math.roundToInt

enum class StatusTone { Success, Active, Warning, Idle }

@Composable
fun RectangularStatusBadge(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    showDot: Boolean = false,
    mono: Boolean = false
) {
    val (bg, border, fg) = when (tone) {
        StatusTone.Success -> Triple(BadgeSuccessBg, BadgeSuccessBorder, EmeraldOnline)
        StatusTone.Active -> Triple(IconTileBg, IconTileBorder, RelayPurpleLight)
        StatusTone.Warning -> Triple(TileFolderBg, TileFolderBorder, AmberStatus)
        StatusTone.Idle -> Triple(IdleTileBg, IdleTileBorder, TextSecondary)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
        }
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (mono) JetBrainsMono else PlusJakartaSans,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun RelayIconTile(
    bg: Color,
    border: Color,
    tint: Color,
    icon: ImageVector,
    contentDescription: String? = null,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = RelaySpacing.tileRadius
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun KindIconTile(isDirectory: Boolean) {
    if (isDirectory) {
        RelayIconTile(
            bg = TileFolderBg,
            border = TileFolderBorder,
            tint = TileFolderTint,
            icon = RelayIcons.Folder
        )
    } else {
        RelayIconTile(
            bg = TileFileBg,
            border = TileFileBorder,
            tint = TileFileTint,
            icon = RelayIcons.FileDoc
        )
    }
}

@Composable
fun PeerOsIconTile(
    os: String,
    isOnline: Boolean,
    purpleVariant: Boolean = false
) {
    val norm = os.lowercase()
    val icon = when {
        norm.contains("win") -> RelayIcons.WindowsLogo
        norm.contains("linux") || norm.contains("arch") -> RelayIcons.LinuxTerminal
        norm.contains("android") -> RelayIcons.Phone
        else -> RelayIcons.Monitor
    }
    val (bg, border, tint) = when {
        purpleVariant && isOnline -> Triple(IconTileBg, IconTileBorder, RelayPurpleLight)
        isOnline -> Triple(TileRecvBg, TileFileBorder, TileFileTint)
        else -> Triple(IdleTileBg, IdleTileBorder, TextMuted)
    }
    RelayIconTile(
        bg = bg,
        border = border,
        tint = tint,
        icon = icon
    )
}

@Composable
fun FramelessIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextSecondary,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun UnifiedRowItem(
    leading: @Composable () -> Unit,
    title: String,
    subtitle: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = true,
    dimmed: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .alpha(if (dimmed) 0.55f else 1f)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            leading()
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    color = PureWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                subtitle()
            }
            trailing()
        }
        if (showDivider) {
            HorizontalDivider(color = DividerHairline, thickness = 1.dp)
        }
    }
}

@Composable
fun CardlessEmptyState(
    icon: ImageVector,
    iconBg: Color,
    iconBorder: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionSlot: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        RelayIconTile(
            bg = iconBg,
            border = iconBorder,
            tint = iconTint,
            icon = icon,
            size = 64.dp,
            iconSize = 28.dp,
            cornerRadius = 16.dp
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            color = PureWhite,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = TextSecondary,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp)
        )
        if (actionSlot != null) {
            Spacer(Modifier.height(18.dp))
            actionSlot()
        }
    }
}

@Composable
fun PrimaryGradientPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    leadingIcon: ImageVector? = null
) {
    val shape = RoundedCornerShape(RelaySpacing.pillRadius)
    val brush = Brush.horizontalGradient(listOf(RelayIndigo, RelayPurple))
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .alpha(if (enabled) 1f else 0.45f)
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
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
}

@Composable
fun TonalPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    bg: Color = TonalButtonBg,
    border: Color = TonalButtonBorder,
    textColor: Color = PureWhite,
    leadingIcon: ImageVector? = null
) {
    val shape = RoundedCornerShape(RelaySpacing.pillRadius)
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .alpha(if (enabled) 1f else 0.45f)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PurpleTintedPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 44.dp
) = TonalPillButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    height = height,
    bg = IconTileBg,
    border = IconTileBorder,
    textColor = RelayPurpleLight
)

@Composable
fun DangerPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 44.dp,
    leadingIcon: ImageVector? = null
) = TonalPillButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    height = height,
    bg = RoseDangerSheetBg,
    border = DangerCancelBorder,
    textColor = RoseDangerText,
    leadingIcon = leadingIcon
)

@Composable
fun WarningPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 46.dp,
    leadingIcon: ImageVector? = null
) = TonalPillButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    height = height,
    bg = BlockButtonBg,
    border = BlockButtonBorder,
    textColor = WarningAmber,
    leadingIcon = leadingIcon
)

@Composable
fun SquareIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 18.dp,
    enabled: Boolean = true,
    bg: Color = ObsidianInput,
    border: Color = BorderInput,
    tint: Color = TextSecondary
) {
    val shape = RoundedCornerShape(RelaySpacing.tileRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .alpha(if (enabled) 1f else 0.45f)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun DonutProgress(
    progress: Float,
    isCompleted: Boolean,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    val pctText = if (isCompleted) "100%" else "${(clamped * 100f).roundToInt()}%"
    Box(
        modifier = modifier.size(56.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 4.dp.toPx()
            drawArc(
                color = DonutTrack,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = RelayPurple,
                startAngle = -90f,
                sweepAngle = if (isCompleted) 360f else (360f * clamped),
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Text(
            text = pctText,
            color = PureWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = PlusJakartaSans
        )
    }
}

@Composable
fun DockedTransferFooter(
    progress: Float,
    isCompleted: Boolean,
    title: String,
    badgeText: String?,
    badgeTone: StatusTone,
    badgeDot: Boolean = false,
    metricsText: String,
    speedText: String,
    etaText: String,
    currentFileText: String,
    actions: @Composable RowScope.() -> Unit
) {
    val clamped = if (isCompleted) 1f else progress.coerceIn(0f, 1f)
    val fillBrush = Brush.horizontalGradient(listOf(RelayIndigo, RelayPurpleMid))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(FooterSurface)
    ) {
        HorizontalDivider(color = BorderFooter, thickness = 1.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DonutProgress(progress = clamped, isCompleted = isCompleted)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            color = PureWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!badgeText.isNullOrBlank()) {
                            Spacer(Modifier.width(8.dp))
                            RectangularStatusBadge(
                                text = badgeText,
                                tone = badgeTone,
                                showDot = badgeDot
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (metricsText.isNotBlank()) {
                            Text(
                                text = metricsText,
                                color = TextSecondary,
                                fontSize = 13.sp,
                                fontFamily = JetBrainsMono,
                                maxLines = 1
                            )
                            Text("·", color = TextSecondary, fontSize = 13.sp)
                        }
                        if (speedText.isNotBlank()) {
                            Text(
                                text = speedText,
                                color = RelayPurpleLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = JetBrainsMono,
                                maxLines = 1
                            )
                        }
                        if (etaText.isNotBlank()) {
                            Text("·", color = TextSecondary, fontSize = 13.sp)
                            Text(
                                text = etaText,
                                color = TextSecondary,
                                fontSize = 13.sp,
                                fontFamily = JetBrainsMono,
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(RelaySpacing.pillRadius))
                            .background(ProgressTrack)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(clamped)
                                .clip(RoundedCornerShape(RelaySpacing.pillRadius))
                                .background(fillBrush)
                        )
                    }

                    if (currentFileText.isNotBlank()) {
                        Text(
                            text = currentFileText,
                            color = TextMuted,
                            fontSize = 12.sp,
                            fontFamily = JetBrainsMono,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

@Composable
fun RelayDropdown(
    label: String? = null,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    selectedValue: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(RelaySpacing.controlRadius))
                    .background(ObsidianInput)
                    .border(
                        width = 1.dp,
                        color = if (expanded) BorderFocus else BorderInput,
                        shape = RoundedCornerShape(RelaySpacing.controlRadius)
                    )
                    .clickable { expanded = true }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedLabel,
                    color = PureWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = RelayIcons.ChevronDown,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = SurfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BorderInput)
            ) {
                options.forEach { (value, optionLabel) ->
                    val isSelected = value == selectedValue
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = optionLabel,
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
                            expanded = false
                            onSelect(value)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun RelayRadarPulse(modifier: Modifier = Modifier) {
    val easing = remember { CubicBezierEasing(0.2f, 0.7f, 0.3f, 1f) }
    val transition = rememberInfiniteTransition(label = "radarPulse")
    val pulseA by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = easing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseA"
    )
    val pulseB by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, delayMillis = 1050, easing = easing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseB"
    )
    Box(
        modifier = modifier.size(88.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseRadius = size.minDimension * 0.16f
            val maxRadius = size.minDimension * 0.48f
            drawCircle(
                color = RelayPurpleMid.copy(alpha = 0.22f),
                radius = maxRadius,
                style = Stroke(width = 1.2.dp.toPx())
            )
            val ringColors = listOf(RelayPurpleMid, RelayPurpleLight)
            listOf(pulseA, pulseB).forEachIndexed { idx, t ->
                val radius = baseRadius + (maxRadius - baseRadius) * t
                val alpha = ((1f - t) * 0.9f).coerceIn(0f, 1f)
                drawCircle(
                    color = ringColors[idx].copy(alpha = alpha),
                    radius = radius,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(RelayPurpleLight)
        )
    }
}

@Composable
fun SettingsSectionHeader(
    overline: String,
    subtitle: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = overline.uppercase(),
            color = RelayPurpleLight,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
fun relayOutlinedTextFieldColors(
    containerColor: Color = ObsidianInput,
    unfocusedBorderColor: Color = BorderInput,
    focusedTextColor: Color = PureWhite,
    unfocusedTextColor: Color = PureWhite
): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = containerColor,
    unfocusedContainerColor = containerColor,
    focusedBorderColor = BorderFocus,
    unfocusedBorderColor = unfocusedBorderColor,
    focusedTextColor = focusedTextColor,
    unfocusedTextColor = unfocusedTextColor,
    cursorColor = RelayPurpleLight,
    focusedPlaceholderColor = TextMuted,
    unfocusedPlaceholderColor = TextMuted
)
