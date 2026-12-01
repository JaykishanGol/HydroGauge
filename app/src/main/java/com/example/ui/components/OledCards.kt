package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AcStatus
import com.example.ui.theme.AmberHighLoad
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberTintBg
import com.example.ui.theme.AmberTintBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonOff
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CrimsonTintBg
import com.example.ui.theme.CrimsonTintBorder
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldTintBg
import com.example.ui.theme.EmeraldTintBorder
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledBorder
import com.example.ui.theme.OledBorderBoundary
import com.example.ui.theme.OledCard
import com.example.ui.theme.OledSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.BannerSeverity

@Composable
fun OledCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = OledCard,
        border = BorderStroke(1.dp, OledBorder)
    ) {
        content()
    }
}

@Composable
fun HeaderStatusActions(
    isOnline: Boolean,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val statusDotColor by animateColorAsState(
        targetValue = if (isOnline) EmeraldActive else CrimsonAlert,
        animationSpec = tween(220),
        label = "header_status_dot"
    )
    val statusLabel = stringResource(
        if (isOnline) R.string.status_online else R.string.status_offline
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Green / Red live connectivity dot directly ahead of Refresh and Settings
        Box(
            modifier = Modifier
                .padding(end = 6.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(statusDotColor.copy(alpha = 0.18f))
                .semantics { contentDescription = statusLabel }
                .testTag("connection_status_dot"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(statusDotColor)
            )
        }

        IconButton(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onRefreshClick()
            },
            modifier = Modifier
                .size(48.dp)
                .testTag("header_refresh_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.action_refresh),
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onSettingsClick()
            },
            modifier = Modifier
                .size(48.dp)
                .testTag("settings_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.action_settings),
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusHeaderBar(
    status: AcStatus,
    isOnline: Boolean,
    hasSyncedOnce: Boolean,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_title_full),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.app_subtitle_template,
                        status.version.ifBlank { "v4.15-stable" }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HeaderStatusActions(
                isOnline = isOnline,
                onRefreshClick = onRefreshClick,
                onSettingsClick = onSettingsClick
            )
        }

        // Live telemetry pills: Tapo P110 Wattage & Wi-Fi RSSI (Online/Offline moved to top dot)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isStandby = !hasSyncedOnce || status.isStandbyWattage
            val isHighLoad = hasSyncedOnce && status.isHighWattage
            val wattBg = when {
                isStandby -> OledSurfaceElevated
                isHighLoad -> AmberTintBg
                else -> EmeraldTintBg
            }
            val wattBorder = when {
                isStandby -> OledBorder
                isHighLoad -> AmberTintBorder
                else -> EmeraldTintBorder
            }
            val wattColor = when {
                isStandby -> TextMuted
                isHighLoad -> AmberHighLoad
                else -> EmeraldBright
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(wattBg)
                    .border(1.dp, wattBorder, RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("power_watts_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (!isStandby) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(wattColor)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = wattColor,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (hasSyncedOnce) status.formattedWatts() else "-- W",
                    fontFamily = JetBrainsMono,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = wattColor
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(OledSurfaceElevated)
                    .border(1.dp, OledBorder, RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("rssi_badge"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hasSyncedOnce && status.rssi != 0) "${status.rssi} dBm" else "-- dBm",
                    fontFamily = JetBrainsMono,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun CommandStatusBanner(
    message: String?,
    severity: BannerSeverity,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(160)) + expandVertically(tween(180)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(180)),
        modifier = modifier
    ) {
        val bg = if (severity == BannerSeverity.WARN) AmberTintBg else CrimsonTintBg
        val border = if (severity == BannerSeverity.WARN) AmberTintBorder else CrimsonTintBorder
        val textColor = if (severity == BannerSeverity.WARN) AmberSoft else CrimsonSoft

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(bg)
                .border(1.dp, border, RoundedCornerShape(6.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("command_status_banner"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = textColor
            )
        }
    }
}

@Composable
fun ThermostatCard(
    status: AcStatus,
    onStepTemp: (Int) -> Unit,
    onSetPower: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val tempColor by animateColorAsState(
        targetValue = if (status.power) TextPrimary else TextMuted,
        animationSpec = tween(200),
        label = "temp_color"
    )
    val modeStatusColor by animateColorAsState(
        targetValue = if (status.power) EmeraldActive else CrimsonAlert,
        animationSpec = tween(200),
        label = "mode_label_color"
    )

    OledCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card Label Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_temperature_setpoint),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
                Text(
                    text = if (status.power) status.modeDisplayName() else stringResource(R.string.power_off),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = modeStatusColor,
                    modifier = Modifier.testTag("thermostat_mode_label")
                )
            }

            // Large Digital Setpoint Readout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "${status.temp}",
                        style = MaterialTheme.typography.displayLarge,
                        color = tempColor,
                        modifier = Modifier.testTag("thermostat_temp_value")
                    )
                    Text(
                        text = "°C",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Medium,
                        color = TextMuted,
                        modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
                    )
                }
            }

            // - / + Stepper Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onStepTemp(-1)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("temp_down_button"),
                    shape = RoundedCornerShape(6.dp),
                    color = OledSurfaceElevated,
                    border = BorderStroke(1.dp, OledBorderBoundary)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.action_temp_down),
                            tint = TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Surface(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onStepTemp(1)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("temp_up_button"),
                    shape = RoundedCornerShape(6.dp),
                    color = OledSurfaceElevated,
                    border = BorderStroke(1.dp, OledBorderBoundary)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.action_temp_up),
                            tint = TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Segmented Power Rocker (ON Emerald / OFF Crimson)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(OledSurfaceElevated)
                    .border(1.dp, OledBorder, RoundedCornerShape(6.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val confirmHaptic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }

                PowerSegmentButton(
                    label = stringResource(R.string.power_on),
                    active = status.power,
                    activeBg = EmeraldActive,
                    activeContent = OledBlack,
                    onClick = {
                        view.performHapticFeedback(confirmHaptic)
                        onSetPower(true)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("power_on_button")
                )

                PowerSegmentButton(
                    label = stringResource(R.string.power_off),
                    active = !status.power,
                    activeBg = CrimsonOff,
                    activeContent = TextPrimary,
                    onClick = {
                        view.performHapticFeedback(confirmHaptic)
                        onSetPower(false)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("power_off_button")
                )
            }
        }
    }
}

@Composable
private fun PowerSegmentButton(
    label: String,
    active: Boolean,
    activeBg: Color,
    activeContent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (active) activeBg else Color.Transparent,
        animationSpec = tween(180),
        label = "power_seg_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) activeContent else TextMuted,
        animationSpec = tween(180),
        label = "power_seg_fg"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(contentColor.copy(alpha = if (active) 1f else 0.35f))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            color = contentColor
        )
    }
}
