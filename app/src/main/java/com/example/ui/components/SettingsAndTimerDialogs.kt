package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.AcStatus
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
import com.example.ui.viewmodel.ConnectionTestState

@Composable
fun ControllerSettingsDialog(
    currentBaseUrl: String,
    liveSyncEnabled: Boolean,
    testState: ConnectionTestState,
    onToggleLiveSync: (Boolean) -> Unit,
    onTestConnection: (String) -> Unit,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var urlInput by remember(currentBaseUrl) { mutableStateOf(currentBaseUrl) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = OledCard,
            border = BorderStroke(1.dp, OledBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Router,
                        contentDescription = null,
                        tint = EmeraldActive,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text(stringResource(R.string.settings_base_url_label)) },
                    placeholder = { Text(stringResource(R.string.settings_base_url_hint)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldActive,
                        unfocusedBorderColor = OledBorderBoundary,
                        focusedLabelColor = EmeraldActive,
                        unfocusedLabelColor = TextMuted,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = EmeraldActive,
                        focusedContainerColor = OledSurfaceElevated,
                        unfocusedContainerColor = OledSurfaceElevated
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_url_input")
                )

                Text(
                    text = stringResource(R.string.settings_base_url_helper),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )

                // Connection Test Result Area
                when (testState) {
                    ConnectionTestState.Idle -> Unit
                    ConnectionTestState.Testing -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(OledSurfaceElevated)
                                .border(1.dp, OledBorder, RoundedCornerShape(6.dp))
                                .padding(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = EmeraldActive,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Probing /api/status…",
                                fontFamily = JetBrainsMono,
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    is ConnectionTestState.Success -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(EmeraldTintBg)
                                .border(1.dp, EmeraldTintBorder, RoundedCornerShape(6.dp))
                                .padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Connected • ${testState.version} (${testState.rssi} dBm)",
                                fontFamily = JetBrainsMono,
                                fontSize = 12.sp,
                                color = EmeraldBright
                            )
                        }
                    }

                    is ConnectionTestState.Failure -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(CrimsonTintBg)
                                .border(1.dp, CrimsonTintBorder, RoundedCornerShape(6.dp))
                                .padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = CrimsonSoft,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = testState.message,
                                fontFamily = JetBrainsMono,
                                fontSize = 12.sp,
                                color = CrimsonSoft
                            )
                        }
                    }
                }

                // Test Connection & Default Reset Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onTestConnection(urlInput) },
                        enabled = testState !is ConnectionTestState.Testing && urlInput.isNotBlank(),
                        border = BorderStroke(1.dp, OledBorderBoundary),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("settings_test_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_test_connection),
                            color = TextPrimary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    TextButton(
                        onClick = { urlInput = AcStatus.DEFAULT_BASE_URL },
                        modifier = Modifier.testTag("settings_reset_default_button")
                    ) {
                        Text(
                            text = "Reset Default",
                            color = TextMuted,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                HorizontalDivider(color = OledBorder, thickness = 1.dp)

                // Live Widget Sync toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(OledSurfaceElevated)
                        .border(
                            1.dp,
                            if (liveSyncEnabled) EmeraldTintBorder else OledBorder,
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = if (liveSyncEnabled) EmeraldActive else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_live_sync_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.settings_live_sync_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    Switch(
                        checked = liveSyncEnabled,
                        onCheckedChange = onToggleLiveSync,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OledBlack,
                            checkedTrackColor = EmeraldActive,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = OledCard,
                            uncheckedBorderColor = OledBorderBoundary
                        ),
                        modifier = Modifier.testTag("settings_live_sync_switch")
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Cancel / Save Footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_cancel_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(urlInput) },
                        enabled = urlInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldActive,
                            contentColor = OledBlack
                        ),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("settings_save_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_save),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CustomOffTimerDialog(
    currentMinutes: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var minutesText by remember {
        mutableStateOf(if (currentMinutes > 0) currentMinutes.toString() else "90")
    }
    val parsed = minutesText.toIntOrNull()
    val isValid = parsed != null && parsed in 1..720

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = OledCard,
            border = BorderStroke(1.dp, OledBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = EmeraldActive,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Custom Off Timer",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { input ->
                        minutesText = input.filter { it.isDigit() }.take(3)
                    },
                    label = { Text(stringResource(R.string.timer_custom_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                    isError = minutesText.isNotEmpty() && !isValid,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldActive,
                        unfocusedBorderColor = OledBorderBoundary,
                        focusedLabelColor = EmeraldActive,
                        unfocusedLabelColor = TextMuted,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = EmeraldActive,
                        focusedContainerColor = OledSurfaceElevated,
                        unfocusedContainerColor = OledSurfaceElevated
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_timer_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { parsed?.let(onConfirm) },
                        enabled = isValid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldActive,
                            contentColor = OledBlack
                        ),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.testTag("custom_timer_confirm_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_set_timer),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
