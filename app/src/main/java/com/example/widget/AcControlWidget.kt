package com.example.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.data.model.AcStatus
import com.example.data.prefs.CachedAcSnapshot
import com.example.data.repository.AcRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val WidgetWhite = ColorProvider(Color(0xFFFFFFFF))
private val WidgetBlack = ColorProvider(Color(0xFF000000))
private val WidgetSecondary = ColorProvider(Color(0xFFA3A3A3))
private val WidgetMuted = ColorProvider(Color(0xFF737373))
private val WidgetEmeraldBright = ColorProvider(Color(0xFF4ADE80))
private val WidgetAmber = ColorProvider(Color(0xFFFBBF24))
private val WidgetCrimsonText = ColorProvider(Color(0xFFFCA5A5))

class AcControlWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = AcRepository.getInstance(context)
        val initialSnapshot = repository.getSnapshot()

        // If cached state is stale (> 10s), trigger a non-blocking LAN refresh immediately
        // so the widget renders instantly from cache and then updates live once ESP32 responds.
        widgetIoScope.launch {
            repository.refreshIfStale(maxAgeMs = 10_000L)
        }

        provideContent {
            // Read Glance Preferences revision key so updateAppWidgetState always invalidates RemoteViews
            val glancePrefs = currentState<Preferences>()
            val ignoredRev = glancePrefs[AcRepository.WIDGET_REVISION_KEY] ?: 0
            val snapshot by repository.snapshotFlow.collectAsState(initial = initialSnapshot)
            if (ignoredRev >= 0) {
                AcControlWidgetContent(snapshot = snapshot)
            }
        }
    }

    companion object {
        private val widgetIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

@Composable
private fun AcControlWidgetContent(snapshot: CachedAcSnapshot) {
    val size = LocalSize.current
    val showModes = size.height >= 158.dp
    val showFanSpeed = size.height >= 198.dp
    val showConvertible = size.height >= 242.dp
    val showUtilities = size.height >= 288.dp
    val isWide = size.width >= 305.dp

    val status = snapshot.status
    val isOnline = snapshot.isOnline
    val showOfflineBadge = !isOnline && snapshot.lastError != null

    // Tight, balanced padding with full corner clearance so buttons never clip
    val horizontalPad = 12.dp
    val verticalPad = if (showModes) 10.dp else 9.dp
    val headerPillHeight = if (showModes) 26.dp else 24.dp

    val stepperHeight = when {
        showConvertible -> 40.dp
        showFanSpeed -> 38.dp
        showModes -> 36.dp
        else -> 36.dp
    }
    val chipHeight = when {
        showConvertible -> 29.dp
        showFanSpeed -> 28.dp
        else -> 27.dp
    }
    val tempFontSize = when {
        showConvertible -> 36.sp
        showModes -> 32.sp
        else -> 28.sp
    }
    val powerWidth = if (isWide) 78.dp else 66.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(R.dimen.widget_outer_radius)
            .background(
                ImageProvider(
                    if (status.power) R.drawable.bg_widget_container_on
                    else R.drawable.bg_widget_container
                )
            )
            .padding(horizontal = horizontalPad, vertical = verticalPad),
        verticalAlignment = Alignment.Top
    ) {
        // 1. UNIFORM HEADER ROW: Brand + Center Live Status Pill + Tapo Wattage + Square Refresh
        WidgetHeaderRow(
            snapshot = snapshot,
            status = status,
            isOnline = isOnline,
            showOfflineBadge = showOfflineBadge,
            pillHeight = headerPillHeight,
            compactText = !isWide
        )

        Spacer(modifier = GlanceModifier.defaultWeight())

        // 2. HERO CONTROL ROW: Temp Setpoint + (- / +) Steppers + Prominent Power Toggle
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "${status.temp}",
                    style = TextStyle(
                        color = if (status.power) WidgetWhite else WidgetMuted,
                        fontSize = tempFontSize,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = "°C",
                    style = TextStyle(
                        color = WidgetMuted,
                        fontSize = if (showModes) 14.sp else 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = GlanceModifier.padding(bottom = 4.dp, start = 1.dp),
                    maxLines = 1
                )
            }

            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(stepperHeight)
                    .background(ImageProvider(R.drawable.bg_widget_stepper))
                    .clickable(
                        actionRunCallback<TempStepWidgetAction>(
                            actionParametersOf(WidgetActionParams.TempDeltaKey to -1)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "−",
                    style = TextStyle(
                        color = WidgetWhite,
                        fontSize = if (showModes) 20.sp else 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(stepperHeight)
                    .background(ImageProvider(R.drawable.bg_widget_stepper))
                    .clickable(
                        actionRunCallback<TempStepWidgetAction>(
                            actionParametersOf(WidgetActionParams.TempDeltaKey to 1)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = WidgetWhite,
                        fontSize = if (showModes) 20.sp else 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            Box(
                modifier = GlanceModifier
                    .width(powerWidth)
                    .height(stepperHeight)
                    .background(
                        ImageProvider(
                            if (status.power) R.drawable.bg_widget_power_on
                            else R.drawable.bg_widget_power_off
                        )
                    )
                    .clickable(actionRunCallback<TogglePowerWidgetAction>()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (status.power) "ON" else "OFF",
                    style = TextStyle(
                        color = if (status.power) WidgetBlack else WidgetWhite,
                        fontSize = if (showModes) 13.sp else 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        // 3. QUICK PRESET ROW: Sleep, Eco, Turbo, Silent (C7)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetChip(
                label = "Sleep",
                active = status.power && status.sleep,
                height = chipHeight,
                onClick = actionRunCallback<TogglePresetWidgetAction>(
                    actionParametersOf(WidgetActionParams.PresetKey to WidgetActionParams.PRESET_SLEEP)
                ),
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            WidgetChip(
                label = "Eco",
                active = status.power && status.econo,
                height = chipHeight,
                onClick = actionRunCallback<TogglePresetWidgetAction>(
                    actionParametersOf(WidgetActionParams.PresetKey to WidgetActionParams.PRESET_ECO)
                ),
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            WidgetChip(
                label = "Turbo",
                active = status.power && status.turbo,
                height = chipHeight,
                onClick = actionRunCallback<TogglePresetWidgetAction>(
                    actionParametersOf(WidgetActionParams.PresetKey to WidgetActionParams.PRESET_TURBO)
                ),
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            WidgetChip(
                label = "Silent",
                active = status.power && status.isSilentOrC7,
                height = chipHeight,
                onClick = actionRunCallback<TogglePresetWidgetAction>(
                    actionParametersOf(WidgetActionParams.PresetKey to WidgetActionParams.PRESET_SILENT_C7)
                ),
                modifier = GlanceModifier.defaultWeight()
            )
        }

        // 4. MEDIUM WIDGETS (≥ 158dp): Mode & Vertical Swing
        if (showModes) {
            Spacer(modifier = GlanceModifier.defaultWeight())
            WidgetSectionLabel(text = "MODE & SWING")
            Spacer(modifier = GlanceModifier.height(2.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetChip(
                    label = "Cool",
                    active = status.power && status.mode == "cool",
                    height = chipHeight,
                    onClick = actionRunCallback<SetModeWidgetAction>(
                        actionParametersOf(WidgetActionParams.ModeKey to "cool")
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(5.dp))
                WidgetChip(
                    label = "Dry",
                    active = status.power && status.mode == "dry",
                    height = chipHeight,
                    onClick = actionRunCallback<SetModeWidgetAction>(
                        actionParametersOf(WidgetActionParams.ModeKey to "dry")
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(5.dp))
                WidgetChip(
                    label = "Fan",
                    active = status.power && status.mode == "fan",
                    height = chipHeight,
                    onClick = actionRunCallback<SetModeWidgetAction>(
                        actionParametersOf(WidgetActionParams.ModeKey to "fan")
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(5.dp))
                WidgetChip(
                    label = "Auto",
                    active = status.power && status.mode == "auto",
                    height = chipHeight,
                    onClick = actionRunCallback<SetModeWidgetAction>(
                        actionParametersOf(WidgetActionParams.ModeKey to "auto")
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(5.dp))
                WidgetChip(
                    label = "Swing",
                    active = status.power && status.swingV,
                    height = chipHeight,
                    onClick = actionRunCallback<ToggleSwingWidgetAction>(),
                    modifier = GlanceModifier.defaultWeight()
                )
            }
        }

        // 5. TALL-MEDIUM WIDGETS (≥ 198dp): Fan Speed selector unlocked earlier
        if (showFanSpeed) {
            Spacer(modifier = GlanceModifier.defaultWeight())
            WidgetSectionLabel(text = "FAN SPEED")
            Spacer(modifier = GlanceModifier.height(2.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val fans = listOf(
                    "auto" to "Auto",
                    "low" to "Low",
                    "medium" to "Med",
                    "high" to "High"
                )
                fans.forEachIndexed { idx, (key, label) ->
                    if (idx > 0) Spacer(modifier = GlanceModifier.width(6.dp))
                    WidgetChip(
                        label = label,
                        active = status.power && status.fan == key,
                        height = chipHeight,
                        onClick = actionRunCallback<SetFanWidgetAction>(
                            actionParametersOf(WidgetActionParams.FanKey to key)
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                }
            }
        }

        // 6. LARGE WIDGETS (≥ 242dp): 7-in-1 Convertible Tonnage C1–C6 bar
        if (showConvertible) {
            Spacer(modifier = GlanceModifier.defaultWeight())
            WidgetSectionLabel(text = "7-IN-1 CONVERTIBLE")
            Spacer(modifier = GlanceModifier.height(2.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (level in 1..6) {
                    if (level > 1) Spacer(modifier = GlanceModifier.width(4.dp))
                    WidgetChip(
                        label = "C$level",
                        active = status.power && status.convertible == level,
                        height = chipHeight,
                        onClick = actionRunCallback<SetConvertibleWidgetAction>(
                            actionParametersOf(WidgetActionParams.ConvertibleKey to level)
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                }
            }
        }

        // 7. EXTRA-LARGE WIDGETS (≥ 288dp): System Utilities (Panel LED, Sleep Lock, Off Timer)
        if (showUtilities) {
            Spacer(modifier = GlanceModifier.defaultWeight())
            WidgetSectionLabel(text = "UTILITIES")
            Spacer(modifier = GlanceModifier.height(2.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WidgetChip(
                    label = if (status.light) "LED On" else "LED Off",
                    active = status.power && status.light,
                    height = chipHeight,
                    onClick = actionRunCallback<TogglePanelDisplayWidgetAction>(),
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                WidgetChip(
                    label = "Sleep Lock",
                    active = status.sleepLock,
                    height = chipHeight,
                    onClick = actionRunCallback<ToggleSleepLockWidgetAction>(),
                    modifier = GlanceModifier.defaultWeight()
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                val timerLabel = if (status.power && status.timerOff > 0) {
                    "Timer ${status.timerOff}m"
                } else {
                    "Timer Off"
                }
                WidgetChip(
                    label = timerLabel,
                    active = status.power && status.timerOff > 0,
                    height = chipHeight,
                    onClick = actionRunCallback<CycleOffTimerWidgetAction>(),
                    modifier = GlanceModifier.defaultWeight()
                )
            }
        }
    }
}

@Composable
private fun WidgetHeaderRow(
    snapshot: CachedAcSnapshot,
    status: AcStatus,
    isOnline: Boolean,
    showOfflineBadge: Boolean,
    pillHeight: Dp,
    compactText: Boolean
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Brand Anchor: Status Dot + Croma AC (opens app)
        Row(
            modifier = GlanceModifier
                .height(pillHeight)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(7.dp)
                    .background(
                        ImageProvider(
                            if (isOnline) R.drawable.bg_widget_dot_online
                            else R.drawable.bg_widget_dot_offline
                        )
                    )
            ) {}
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = "Croma AC",
                style = TextStyle(
                    color = WidgetWhite,
                    fontSize = if (compactText) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.width(7.dp))

        // Center Live Status Pill: fills middle space at exact uniform pillHeight & 6dp corners
        val statusBg = when {
            showOfflineBadge -> R.drawable.bg_widget_status_offline
            status.power -> R.drawable.bg_widget_watt_normal
            else -> R.drawable.bg_widget_badge
        }
        val statusTextColor = when {
            showOfflineBadge -> WidgetCrimsonText
            status.power -> WidgetEmeraldBright
            else -> WidgetSecondary
        }

        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .height(pillHeight)
                .background(ImageProvider(statusBg))
                .clickable(actionStartActivity<MainActivity>())
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = status.widgetHeaderSummary(
                    showOffline = showOfflineBadge,
                    compact = compactText
                ),
                style = TextStyle(
                    color = statusTextColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.width(5.dp))

        // Tapo P110 Wattage Pill: exact same uniform pillHeight & 6dp corners
        val wattBg = when {
            !snapshot.hasSyncedOnce || status.isStandbyWattage -> R.drawable.bg_widget_badge
            status.isHighWattage -> R.drawable.bg_widget_watt_high
            else -> R.drawable.bg_widget_watt_normal
        }
        val wattColor = when {
            !snapshot.hasSyncedOnce || status.isStandbyWattage -> WidgetMuted
            status.isHighWattage -> WidgetAmber
            else -> WidgetEmeraldBright
        }
        val wattText = if (snapshot.hasSyncedOnce) {
            "⚡ ${status.formattedWatts()}"
        } else {
            "-- W"
        }

        Box(
            modifier = GlanceModifier
                .height(pillHeight)
                .background(ImageProvider(wattBg))
                .padding(horizontal = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = wattText,
                style = TextStyle(
                    color = wattColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.width(5.dp))

        // Square Manual Refresh Button: exact same pillHeight x pillHeight & 6dp corners
        Box(
            modifier = GlanceModifier
                .size(pillHeight)
                .background(ImageProvider(R.drawable.bg_widget_badge))
                .clickable(actionRunCallback<RefreshWidgetAction>()),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_refresh),
                contentDescription = "Refresh AC status",
                modifier = GlanceModifier.size(if (pillHeight <= 24.dp) 13.dp else 14.dp)
            )
        }
    }
}

@Composable
private fun WidgetSectionLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(
            color = WidgetMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        ),
        maxLines = 1
    )
}

@Composable
private fun WidgetChip(
    label: String,
    active: Boolean,
    height: Dp,
    onClick: androidx.glance.action.Action,
    modifier: GlanceModifier = GlanceModifier
) {
    Box(
        modifier = modifier
            .height(height)
            .background(
                ImageProvider(
                    if (active) R.drawable.bg_widget_chip_active
                    else R.drawable.bg_widget_chip
                )
            )
            .clickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = if (active) WidgetBlack else WidgetSecondary,
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}
