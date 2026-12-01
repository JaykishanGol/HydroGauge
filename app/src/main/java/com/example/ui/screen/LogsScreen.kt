package com.example.ui.screen

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.model.DiagLogEntry
import com.example.data.model.SnifferHistoryItem
import com.example.data.model.SystemLogsResponse
import com.example.ui.components.CommandStatusBanner
import com.example.ui.components.HeaderStatusActions
import com.example.ui.components.OledCard
import com.example.ui.theme.AmberHighLoad
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberTintBg
import com.example.ui.theme.AmberTintBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.CrimsonTintBg
import com.example.ui.theme.CrimsonTintBorder
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldTintBg
import com.example.ui.theme.EmeraldTintBorder
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OledBorder
import com.example.ui.theme.OledCard
import com.example.ui.theme.OledSurfaceElevated
import com.example.ui.theme.OledSurfaceHover
import com.example.ui.theme.OledSurfaceSubtle
import com.example.ui.theme.TagBlueBg
import com.example.ui.theme.TagBlueBorder
import com.example.ui.theme.TagBlueText
import com.example.ui.theme.TagGreenBg
import com.example.ui.theme.TagGreenBorder
import com.example.ui.theme.TagGreenText
import com.example.ui.theme.TagPurpleBg
import com.example.ui.theme.TagPurpleBorder
import com.example.ui.theme.TagPurpleText
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AcRemoteUiState
import com.example.ui.viewmodel.DiagnosticsTab
import java.util.Locale

/**
 * Dedicated full-page Telemetry & Diagnostics screen with LazyColumn scrolling
 * so all 20 decoded IR commands and all 40 ESP32 system diagnostic entries are
 * clearly visible and easy to inspect.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogsScreen(
    uiState: AcRemoteUiState,
    isWide: Boolean,
    onSelectTab: (DiagnosticsTab) -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val horizontalPad = if (isWide) 24.dp else 14.dp
    val snifferHistory = uiState.sniffer?.history.orEmpty()
    val systemLogs = uiState.systemLogs

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp),
            contentPadding = PaddingValues(
                start = horizontalPad,
                end = horizontalPad,
                top = 12.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Page Header with green/red dot ahead of Refresh & Settings
            item(key = "logs_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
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
                            text = stringResource(R.string.logs_screen_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.logs_screen_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    HeaderStatusActions(
                        isOnline = uiState.isOnline,
                        onRefreshClick = onRefreshClick,
                        onSettingsClick = onSettingsClick
                    )
                }
            }

            // 2. Command Status Banner if active
            if (!uiState.bannerMessage.isNullOrBlank()) {
                item(key = "logs_banner") {
                    CommandStatusBanner(
                        message = uiState.bannerMessage,
                        severity = uiState.bannerSeverity
                    )
                }
            }

            // 3. Sub-tab Switcher (AC Commands vs System Logs) + Count & Source
            item(key = "logs_tab_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(OledSurfaceSubtle)
                            .border(1.dp, OledBorder, RoundedCornerShape(8.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LogsSubTabPill(
                            label = "${stringResource(R.string.tab_ac_commands)} (${snifferHistory.size})",
                            active = uiState.activeDiagTab == DiagnosticsTab.COMMANDS,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onSelectTab(DiagnosticsTab.COMMANDS)
                            },
                            modifier = Modifier.testTag("diag_tab_commands")
                        )
                        LogsSubTabPill(
                            label = "${stringResource(R.string.tab_system_logs)} (${systemLogs?.logs?.size ?: 0})",
                            active = uiState.activeDiagTab == DiagnosticsTab.LOGS,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onSelectTab(DiagnosticsTab.LOGS)
                            },
                            modifier = Modifier.testTag("diag_tab_logs")
                        )
                    }

                    if (uiState.activeDiagTab == DiagnosticsTab.LOGS) {
                        Surface(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onRefreshClick()
                            },
                            shape = RoundedCornerShape(6.dp),
                            color = OledSurfaceElevated,
                            border = BorderStroke(1.dp, OledBorder),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("refresh_logs_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh),
                                    tint = TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.action_refresh),
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 4. Active Sub-tab Content
            when (uiState.activeDiagTab) {
                DiagnosticsTab.COMMANDS -> {
                    item(key = "sniffer_meta") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Last Actor: ${uiState.status.source}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                            val unkCount = uiState.sniffer?.unknownIrCount ?: 0L
                            if (unkCount > 0) {
                                Text(
                                    text = "Filtered IR Noise: $unkCount",
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                        }
                    }

                    if (snifferHistory.isEmpty()) {
                        item(key = "sniffer_empty") {
                            OledCard(modifier = Modifier.fillMaxWidth()) {
                                LogsEmptyState(
                                    icon = Icons.Rounded.Sensors,
                                    title = stringResource(R.string.empty_sniffer_title),
                                    subtitle = stringResource(R.string.empty_sniffer_sub)
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = snifferHistory,
                            key = { index, item -> "sniffer_${index}_${item.ageSec}_${item.hex}" }
                        ) { index, item ->
                            SnifferLogCard(item = item, isLatest = index == 0)
                        }
                    }
                }

                DiagnosticsTab.LOGS -> {
                    if (uiState.isLoadingLogs && systemLogs == null) {
                        item(key = "logs_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = EmeraldActive,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    } else if (uiState.logsError != null && systemLogs == null) {
                        item(key = "logs_error") {
                            OledCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = uiState.logsError,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 12.sp,
                                    color = CrimsonAlert,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else if (systemLogs == null) {
                        item(key = "logs_empty") {
                            OledCard(modifier = Modifier.fillMaxWidth()) {
                                LogsEmptyState(
                                    icon = Icons.Rounded.Terminal,
                                    title = stringResource(R.string.empty_logs_title),
                                    subtitle = stringResource(R.string.empty_logs_sub)
                                )
                            }
                        }
                    } else {
                        // ESP32 Health Counters Summary Card
                        item(key = "logs_health_summary") {
                            Esp32HealthSummaryCard(systemLogs = systemLogs)
                        }

                        if (uiState.logsError != null) {
                            item(key = "logs_stale_err") {
                                Text(
                                    text = uiState.logsError,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.sp,
                                    color = CrimsonSoft
                                )
                            }
                        }

                        if (systemLogs.logs.isEmpty()) {
                            item(key = "logs_ring_empty") {
                                OledCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "No diagnostic events yet.",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 12.sp,
                                        color = TextMuted,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = systemLogs.logs,
                                key = { index, entry -> "diag_${index}_${entry.ageSec}_${entry.category}" }
                            ) { index, entry ->
                                SystemDiagLogCard(entry = entry, isLatest = index == 0)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogsSubTabPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) OledSurfaceHover else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (active) TextPrimary else TextMuted
        )
    }
}

@Composable
private fun SnifferLogCard(
    item: SnifferHistoryItem,
    isLatest: Boolean
) {
    val (srcText, srcBg, srcBorder) = when {
        item.source.contains("Web", ignoreCase = true) ->
            Triple(EmeraldActive, EmeraldTintBg, EmeraldTintBorder)
        item.source.contains("Home", ignoreCase = true) || item.source.contains("HA", ignoreCase = true) ->
            Triple(TagBlueText, TagBlueBg, TagBlueBorder)
        item.source.contains("Timer", ignoreCase = true) ->
            Triple(AmberHighLoad, AmberTintBg, AmberTintBorder)
        else ->
            Triple(TextMuted, OledSurfaceElevated, OledBorder)
    }

    val funcText = item.func.ifBlank { "Normal Run" }
    val (funcColor, funcBg, funcBorder) = when {
        Regex("C[1-7]").containsMatchIn(funcText) ->
            Triple(TagBlueText, TagBlueBg, TagBlueBorder)
        funcText.contains("Silent", ignoreCase = true) ->
            Triple(TagPurpleText, TagPurpleBg, TagPurpleBorder)
        funcText.contains("OFF", ignoreCase = true) ->
            Triple(CrimsonSoft, CrimsonTintBg, CrimsonTintBorder)
        item.proto.equals("UNKNOWN", ignoreCase = true) ->
            Triple(AmberSoft, AmberTintBg, AmberTintBorder)
        else ->
            Triple(TextPrimary, Color(0x0DFFFFFF), Color(0x14FFFFFF))
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = OledCard,
        border = BorderStroke(1.dp, if (isLatest) EmeraldTintBorder else OledBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    LogMiniTag(item.source, srcText, srcBg, srcBorder)
                    if (!item.client.isNullOrBlank()) {
                        LogMiniTag(item.client, TextMuted, OledSurfaceSubtle, OledBorder)
                    }
                    Text(
                        text = "${item.proto} (${item.bits}b)",
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        color = if (isLatest) TextPrimary else TextSecondary
                    )
                }

                Text(
                    text = formatLogAge(item.ageSec),
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    color = if (isLatest) EmeraldActive else TextMuted
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(funcBg)
                    .border(1.dp, funcBorder, RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = funcText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = funcColor
                )
            }

            if (item.hex.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(OledSurfaceSubtle)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = item.hex.trim(),
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = if (isLatest) TextPrimary else TextSecondary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Esp32HealthSummaryCard(systemLogs: SystemLogsResponse) {
    val uptimeHours = String.format(Locale.US, "%.1fh", systemLogs.uptimeSec / 3600.0)
    val heapKb = systemLogs.freeHeap / 1024L
    val minHeapKb = systemLogs.minFreeHeap / 1024L

    OledCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "ESP32 HEALTH TELEMETRY (${systemLogs.version})",
                fontFamily = JetBrainsMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextMuted
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("diag_summary_pills")
            ) {
                HealthMetricPill("Boot #${systemLogs.bootCount} (${systemLogs.resetReason})")
                HealthMetricPill("Uptime $uptimeHours")
                HealthMetricPill("Heap $heapKb KB (Min $minHeapKb KB)")
                HealthMetricPill("RSSI ${systemLogs.rssi} dBm")
                HealthMetricPill("WiFi Drops: ${systemLogs.wifiDrops}")
                HealthMetricPill("MQTT Drops: ${systemLogs.mqttDrops}")
                HealthMetricPill("Slow HTTP: ${systemLogs.httpSlowCount}")
                HealthMetricPill("IR Noise: ${systemLogs.unknownIrCount}")
            }
        }
    }
}

@Composable
private fun SystemDiagLogCard(
    entry: DiagLogEntry,
    isLatest: Boolean
) {
    val (catColor, catBg, catBorder) = when (entry.category.uppercase(Locale.US)) {
        "BOOT" -> Triple(TagBlueText, TagBlueBg, TagBlueBorder)
        "WIFI" -> Triple(AmberSoft, AmberTintBg, AmberTintBorder)
        "MQTT" -> Triple(TagPurpleText, TagPurpleBg, TagPurpleBorder)
        "HTTP" -> Triple(TagGreenText, TagGreenBg, TagGreenBorder)
        "SLOW" -> Triple(CrimsonSoft, CrimsonTintBg, CrimsonTintBorder)
        else -> Triple(TextSecondary, OledSurfaceElevated, OledBorder)
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = OledCard,
        border = BorderStroke(1.dp, if (isLatest) catBorder else OledBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LogMiniTag(entry.category, catColor, catBg, catBorder)

            Text(
                text = entry.message,
                fontFamily = JetBrainsMono,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = if (isLatest) TextPrimary else TextSecondary,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = formatLogAge(entry.ageSec),
                fontFamily = JetBrainsMono,
                fontSize = 11.sp,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun HealthMetricPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(OledSurfaceElevated)
            .border(1.dp, OledBorder, RoundedCornerShape(5.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMono,
            fontSize = 11.sp,
            color = TextPrimary
        )
    }
}

@Composable
private fun LogMiniTag(
    text: String,
    textColor: Color,
    bgColor: Color,
    borderColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(4.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun LogsEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = TextSecondary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
    }
}

private fun formatLogAge(rawSec: Int): String {
    val sec = rawSec.coerceAtLeast(0)
    return when {
        sec < 60 -> "${sec}s ago"
        sec < 3600 -> "${sec / 60}m ${sec % 60}s ago"
        else -> "${sec / 3600}h ${(sec % 3600) / 60}m ago"
    }
}
