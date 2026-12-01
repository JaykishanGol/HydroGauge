package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AcStatus
import com.example.ui.theme.AmberHighLoad
import com.example.ui.theme.AmberTintBg
import com.example.ui.theme.AmberTintBorder
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledBorder
import com.example.ui.theme.OledSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AcControlsCard(
    status: AcStatus,
    isWideLayout: Boolean,
    onSelectMode: (String) -> Unit,
    onSelectFan: (String) -> Unit,
    onToggleTurbo: () -> Unit,
    onToggleEco: () -> Unit,
    onToggleSleep: () -> Unit,
    onToggleSwingV: () -> Unit,
    onSelectConvertible: (Int) -> Unit,
    onToggleSleepLock: () -> Unit,
    onTogglePanelDisplay: () -> Unit,
    onSetOffTimer: (Int) -> Unit,
    onOpenCustomTimerDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val powerAlpha = if (status.power) 1f else 0.42f

    OledCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. OPERATION MODE
            ControlSection(title = stringResource(R.string.label_operation_mode)) {
                val modes = listOf(
                    Triple("cool", stringResource(R.string.mode_cool), Icons.Rounded.AcUnit),
                    Triple("dry", stringResource(R.string.mode_dry), Icons.Rounded.WaterDrop),
                    Triple("fan", stringResource(R.string.mode_fan), Icons.Rounded.Air),
                    Triple("auto", stringResource(R.string.mode_auto), Icons.Rounded.Autorenew)
                )
                ChipGrid(
                    columns = if (isWideLayout) 4 else 2,
                    count = modes.size
                ) { index ->
                    val (key, label, icon) = modes[index]
                    OledChipButton(
                        label = label,
                        icon = icon,
                        active = status.power && status.mode == key,
                        dimmedAlpha = powerAlpha,
                        onClick = { onSelectMode(key) },
                        modifier = Modifier.testTag("mode_chip_$key")
                    )
                }
            }

            // 2. FAN SPEED
            ControlSection(title = stringResource(R.string.label_fan_speed)) {
                val fans = listOf(
                    "auto" to stringResource(R.string.fan_auto),
                    "low" to stringResource(R.string.fan_low),
                    "medium" to stringResource(R.string.fan_med),
                    "high" to stringResource(R.string.fan_high)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    fans.forEach { (key, label) ->
                        OledChipButton(
                            label = label,
                            active = status.fan == key,
                            dimmedAlpha = powerAlpha,
                            onClick = { onSelectFan(key) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("fan_chip_$key")
                        )
                    }
                }
            }

            // 3. PRESETS & LOUVERS
            ControlSection(title = stringResource(R.string.label_presets_louvers)) {
                val presets = listOf(
                    Triple(stringResource(R.string.preset_turbo), Icons.Rounded.Bolt, status.turbo to onToggleTurbo),
                    Triple(stringResource(R.string.preset_eco), Icons.Rounded.Eco, status.econo to onToggleEco),
                    Triple(stringResource(R.string.preset_sleep), Icons.Rounded.Bedtime, status.sleep to onToggleSleep),
                    Triple(stringResource(R.string.preset_swing_v), Icons.Rounded.SwapVert, status.swingV to onToggleSwingV)
                )
                val tags = listOf("preset_turbo", "preset_eco", "preset_sleep", "preset_swing_v")
                ChipGrid(
                    columns = if (isWideLayout) 4 else 2,
                    count = presets.size
                ) { index ->
                    val (label, icon, stateAction) = presets[index]
                    OledChipButton(
                        label = label,
                        icon = icon,
                        active = stateAction.first,
                        dimmedAlpha = powerAlpha,
                        onClick = stateAction.second,
                        modifier = Modifier.testTag(tags[index])
                    )
                }
            }

            // 4. 7-IN-1 CONVERTIBLE TONNAGE
            ControlSection(title = stringResource(R.string.label_convertible_tonnage)) {
                val convItems = listOf(
                    1 to stringResource(R.string.conv_c1),
                    2 to stringResource(R.string.conv_c2),
                    3 to stringResource(R.string.conv_c3),
                    4 to stringResource(R.string.conv_c4),
                    5 to stringResource(R.string.conv_c5),
                    6 to stringResource(R.string.conv_c6)
                )
                if (isWideLayout) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            convItems.take(4).forEach { (lvl, label) ->
                                OledChipButton(
                                    label = label,
                                    active = status.convertible == lvl,
                                    dimmedAlpha = powerAlpha,
                                    onClick = { onSelectConvertible(lvl) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("conv_chip_$lvl")
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            convItems.drop(4).forEach { (lvl, label) ->
                                OledChipButton(
                                    label = label,
                                    active = status.convertible == lvl,
                                    dimmedAlpha = powerAlpha,
                                    onClick = { onSelectConvertible(lvl) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("conv_chip_$lvl")
                                )
                            }
                            OledChipButton(
                                label = stringResource(R.string.conv_c7),
                                active = status.isSilentOrC7,
                                dimmedAlpha = powerAlpha,
                                onClick = { onSelectConvertible(7) },
                                modifier = Modifier
                                    .weight(2f)
                                    .testTag("conv_chip_7")
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        convItems.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { (lvl, label) ->
                                    OledChipButton(
                                        label = label,
                                        active = status.convertible == lvl,
                                        dimmedAlpha = powerAlpha,
                                        onClick = { onSelectConvertible(lvl) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("conv_chip_$lvl")
                                    )
                                }
                            }
                        }
                        OledChipButton(
                            label = stringResource(R.string.conv_c7),
                            active = status.isSilentOrC7,
                            dimmedAlpha = powerAlpha,
                            onClick = { onSelectConvertible(7) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("conv_chip_7")
                        )
                    }
                }
            }

            // 5. SYSTEM UTILITIES (Sleep Guardian, Panel Display, Off Timer)
            ControlSection(title = stringResource(R.string.label_system_utilities)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isWideLayout) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UtilityToggleBar(
                                title = stringResource(R.string.label_sleep_guardian),
                                subtitle = stringResource(R.string.label_sleep_guardian_sub),
                                enabledState = status.sleepLock,
                                interactive = true,
                                onClick = onToggleSleepLock,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("utility_sleep_guardian")
                            )
                            UtilityToggleBar(
                                title = stringResource(R.string.label_panel_display),
                                subtitle = stringResource(R.string.label_panel_display_sub),
                                enabledState = status.light,
                                interactive = status.power,
                                onClick = onTogglePanelDisplay,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("utility_panel_display")
                            )
                        }
                    } else {
                        UtilityToggleBar(
                            title = stringResource(R.string.label_sleep_guardian),
                            subtitle = stringResource(R.string.label_sleep_guardian_sub),
                            enabledState = status.sleepLock,
                            interactive = true,
                            onClick = onToggleSleepLock,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("utility_sleep_guardian")
                        )
                        UtilityToggleBar(
                            title = stringResource(R.string.label_panel_display),
                            subtitle = stringResource(R.string.label_panel_display_sub),
                            enabledState = status.light,
                            interactive = status.power,
                            onClick = onTogglePanelDisplay,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("utility_panel_display")
                        )
                    }

                    // OFF TIMER UTILITY (Quick chips: 30m, 1h, 2h, 4h + Custom + Disarm)
                    OffTimerUtilityBar(
                        timerOffMinutes = status.timerOff,
                        powerOn = status.power,
                        onSetTimerMinutes = onSetOffTimer,
                        onOpenCustomDialog = onOpenCustomTimerDialog
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted
        )
        content()
    }
}

@Composable
private fun ChipGrid(
    columns: Int,
    count: Int,
    itemContent: @Composable (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        var idx = 0
        while (idx < count) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (c in 0 until columns) {
                    if (idx < count) {
                        val currentIndex = idx
                        Box(modifier = Modifier.weight(1f)) {
                            itemContent(currentIndex)
                        }
                        idx++
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun OledChipButton(
    label: String,
    active: Boolean,
    dimmedAlpha: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val view = LocalView.current
    val bgColor by animateColorAsState(
        targetValue = if (active) TextPrimary else OledSurfaceElevated,
        animationSpec = tween(150),
        label = "chip_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) OledBlack else TextSecondary,
        animationSpec = tween(150),
        label = "chip_fg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) TextPrimary else OledBorder,
        animationSpec = tween(150),
        label = "chip_border"
    )

    Surface(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onClick()
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .alpha(dimmedAlpha),
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UtilityToggleBar(
    title: String,
    subtitle: String,
    enabledState: Boolean,
    interactive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val pillBg by animateColorAsState(
        targetValue = if (enabledState) EmeraldActive else Color(0x0FFFFFFF),
        animationSpec = tween(180),
        label = "util_pill_bg"
    )
    val pillFg by animateColorAsState(
        targetValue = if (enabledState) OledBlack else TextMuted,
        animationSpec = tween(180),
        label = "util_pill_fg"
    )

    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(OledSurfaceElevated)
            .border(1.dp, OledBorder, RoundedCornerShape(6.dp))
            .alpha(if (interactive) 1f else 0.42f)
            .clickable(enabled = interactive) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(pillBg)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(pillFg.copy(alpha = if (enabledState) 1f else 0.4f))
            )
            Text(
                text = stringResource(if (enabledState) R.string.power_on else R.string.power_off),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = pillFg
            )
        }
    }
}

@Composable
private fun OffTimerUtilityBar(
    timerOffMinutes: Int,
    powerOn: Boolean,
    onSetTimerMinutes: (Int) -> Unit,
    onOpenCustomDialog: () -> Unit
) {
    val view = LocalView.current
    val presets = listOf(30 to "30m", 60 to "1h", 120 to "2h", 240 to "4h")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(OledSurfaceElevated)
            .border(1.dp, OledBorder, RoundedCornerShape(6.dp))
            .alpha(if (powerOn) 1f else 0.42f)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = if (timerOffMinutes > 0) AmberHighLoad else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = stringResource(R.string.label_off_timer),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = if (timerOffMinutes > 0) {
                            "Auto-OFF in ${formatTimerRemaining(timerOffMinutes)}"
                        } else {
                            stringResource(R.string.label_off_timer_sub)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (timerOffMinutes > 0) AmberHighLoad else TextMuted
                    )
                }
            }

            if (timerOffMinutes > 0) {
                Surface(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSetTimerMinutes(0)
                    },
                    enabled = powerOn,
                    shape = CircleShape,
                    color = AmberTintBg,
                    border = BorderStroke(1.dp, AmberTintBorder),
                    modifier = Modifier.testTag("timer_disarm_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_disarm),
                            tint = AmberHighLoad,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_disarm),
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberHighLoad
                        )
                    }
                }
            }
        }

        // Quick preset chips + Custom button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { (mins, label) ->
                val isSelected = powerOn && timerOffMinutes == mins
                Surface(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSetTimerMinutes(if (isSelected) 0 else mins)
                    },
                    enabled = powerOn,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("timer_chip_$mins"),
                    shape = RoundedCornerShape(5.dp),
                    color = if (isSelected) TextPrimary else OledBlack,
                    border = BorderStroke(1.dp, if (isSelected) TextPrimary else OledBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) OledBlack else TextSecondary
                        )
                    }
                }
            }

            val isCustomActive = powerOn && timerOffMinutes > 0 && presets.none { it.first == timerOffMinutes }
            Surface(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onOpenCustomDialog()
                },
                enabled = powerOn,
                modifier = Modifier
                    .weight(1.2f)
                    .height(40.dp)
                    .testTag("timer_chip_custom"),
                shape = RoundedCornerShape(5.dp),
                color = if (isCustomActive) TextPrimary else OledBlack,
                border = BorderStroke(1.dp, if (isCustomActive) TextPrimary else OledBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isCustomActive) "${timerOffMinutes}m" else "Custom",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCustomActive) OledBlack else TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun formatTimerRemaining(minutes: Int): String {
    if (minutes < 60) return "${minutes}m"
    val hours = minutes / 60
    val rem = minutes % 60
    return if (rem == 0) "${hours}h" else "${hours}h ${rem}m"
}
