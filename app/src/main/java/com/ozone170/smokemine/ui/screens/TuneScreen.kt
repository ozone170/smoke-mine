package com.ozone170.smokemine.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozone170.smokemine.data.ConnectionStatus
import com.ozone170.smokemine.data.RobotState
import com.ozone170.smokemine.data.SerialCommands
import com.ozone170.smokemine.ui.theme.MineColors
import com.ozone170.smokemine.ui.theme.TabularMono
import kotlin.math.roundToInt

@Composable
fun TuneScreen(
    state: RobotState,
    onOpenDevicePicker: () -> Unit,
    onDisconnect: () -> Unit,
    onAutoReconnectChanged: (Boolean) -> Unit,
    onDriveSpeedSliding: (Int) -> Unit,
    onDriveSpeedCommit: (Int) -> Unit,
    onTurnSpeedSliding: (Int) -> Unit,
    onTurnSpeedCommit: (Int) -> Unit,
    onSwapLeftRightChanged: (Boolean) -> Unit,
    onInvertForwardBackChanged: (Boolean) -> Unit,
    onStopDistanceSliding: (Int) -> Unit,
    onStopDistanceCommit: (Int) -> Unit,
    onToggleGuard: (Boolean) -> Unit,
    onApplyGasThresholds: (Int, Int) -> String?,
    onRecalibrateGas: () -> Unit,
    onToggleBuzzerMute: (Boolean) -> Unit,
    onHornTest: () -> Unit,
    onAlarmSoundChanged: (Boolean) -> Unit,
    onVibrationChanged: (Boolean) -> Unit
) {
    var showRecalibrateDialog by remember { mutableStateOf(false) }

    var warnInput by rememberSaveable(state.warnDelta) { mutableStateOf(state.warnDelta.toString()) }
    var hazInput by rememberSaveable(state.hazDelta) { mutableStateOf(state.hazDelta.toString()) }
    var thresholdError by remember { mutableStateOf<String?>(null) }

    if (showRecalibrateDialog) {
        AlertDialog(
            onDismissRequest = { showRecalibrateDialog = false },
            containerColor = MineColors.SurfaceCard,
            title = { Text("Recalibrate Gas Baseline?") },
            text = {
                Text(
                    "Place the SmokeMine Scout robot in clean, fresh air before sending command K. This re-samples both Front (BF) and Rear (BR) MQ-135 baselines.",
                    color = MineColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRecalibrateDialog = false
                        onRecalibrateGas()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MineColors.WarnAmber,
                        contentColor = MineColors.BgCanvas
                    )
                ) {
                    Text("Recalibrate (K)", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecalibrateDialog = false }) {
                    Text("Cancel", color = MineColors.TextSecondary)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Bluetooth Connection Card
        ExpandableTuneCard(title = "1. BLUETOOTH CONNECTION", initialExpanded = true) {
            val (statusLabel, detailLabel, badgeColor) = when (val conn = state.connectionStatus) {
                is ConnectionStatus.Connected -> Triple("CONNECTED", "${conn.deviceName} • ${conn.deviceAddress}", MineColors.AccentCyan)
                is ConnectionStatus.Connecting -> Triple("CONNECTING", conn.deviceName, MineColors.WarnAmber)
                is ConnectionStatus.Reconnecting -> Triple("RECONNECTING", "${conn.deviceName} (${conn.attempt}/${conn.maxAttempts})", MineColors.WarnAmber)
                is ConnectionStatus.Demo -> Triple("DEMO MODE", "Offline Simulation Active", MineColors.WarnAmber)
                is ConnectionStatus.Disconnected -> Triple("DISCONNECTED", "No active HC-05 link", MineColors.TextSecondary)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = statusLabel,
                        style = TabularMono.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = badgeColor
                    )
                    Text(text = detailLabel, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = badgeColor)
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenDevicePicker,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MineColors.AccentCyan,
                        contentColor = MineColors.BgCanvas
                    )
                ) {
                    Text("Select Paired Device", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                if (state.connectionStatus.isConnectedOrDemo) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        border = BorderStroke(1.dp, MineColors.HazardRed),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MineColors.HazardRed)
                    ) {
                        Text(
                            if (state.connectionStatus is ConnectionStatus.Demo) "Exit Demo" else "Disconnect",
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            TuneSwitchRow(
                label = "Auto-Reconnect on Drop (up to 3x)",
                checked = state.autoReconnect,
                onCheckedChange = onAutoReconnectChanged
            )
        }

        // 2. Speed & Motion Card
        ExpandableTuneCard(title = "2. SPEED & MOTION", initialExpanded = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Drive Speed (V100–255)", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${state.driveSpeed} PWM",
                    style = TabularMono.copy(fontWeight = FontWeight.Bold),
                    color = MineColors.AccentCyan
                )
            }

            Slider(
                value = state.driveSpeed.toFloat(),
                onValueChange = { onDriveSpeedSliding(it.roundToInt()) },
                onValueChangeFinished = { onDriveSpeedCommit(state.driveSpeed) },
                valueRange = 100f..255f,
                colors = SliderDefaults.colors(
                    thumbColor = MineColors.AccentCyan,
                    activeTrackColor = MineColors.AccentCyan
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Slow (135)" to SerialCommands.PRESET_SLOW,
                    "Patrol (175)" to SerialCommands.PRESET_PATROL,
                    "Fast (225)" to SerialCommands.PRESET_FAST
                ).forEach { (title, pwm) ->
                    FilterChip(
                        selected = state.driveSpeed == pwm,
                        onClick = { onDriveSpeedCommit(pwm) },
                        label = { Text(title, fontSize = 11.sp, maxLines = 1) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MineColors.AccentCyan.copy(alpha = 0.2f),
                            selectedLabelColor = MineColors.AccentCyan
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Turn Speed (G120–255)", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${state.turnSpeed} PWM",
                    style = TabularMono.copy(fontWeight = FontWeight.Bold),
                    color = MineColors.AccentIndigo
                )
            }

            Slider(
                value = state.turnSpeed.toFloat(),
                onValueChange = { onTurnSpeedSliding(it.roundToInt()) },
                onValueChangeFinished = { onTurnSpeedCommit(state.turnSpeed) },
                valueRange = 120f..255f,
                colors = SliderDefaults.colors(
                    thumbColor = MineColors.AccentIndigo,
                    activeTrackColor = MineColors.AccentIndigo
                )
            )

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Wheel Calibration (App-side Remap)",
                style = MaterialTheme.typography.labelMedium,
                color = MineColors.TextSecondary
            )
            TuneSwitchRow("Swap Left / Right (L ↔ R)", state.swapLeftRight, onSwapLeftRightChanged)
            TuneSwitchRow("Invert Forward / Back (F ↔ B)", state.invertForwardBack, onInvertForwardBackChanged)
        }

        // 3. Sonar & Collision Safety Card
        ExpandableTuneCard(title = "3. SONAR & COLLISION SAFETY", initialExpanded = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Stop / Avoid Distance (P15–400)", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${state.stopDistanceCm} cm",
                    style = TabularMono.copy(fontWeight = FontWeight.Bold),
                    color = MineColors.WarnAmber
                )
            }

            Slider(
                value = state.stopDistanceCm.toFloat(),
                onValueChange = { onStopDistanceSliding(it.roundToInt()) },
                onValueChangeFinished = { onStopDistanceCommit(state.stopDistanceCm) },
                valueRange = 15f..400f,
                colors = SliderDefaults.colors(
                    thumbColor = MineColors.WarnAmber,
                    activeTrackColor = MineColors.WarnAmber
                )
            )

            val rearStop = SerialCommands.rearStopCm(state.stopDistanceCm)
            val caution = SerialCommands.cautionCm(state.stopDistanceCm)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DerivedDistChip("Rear Stop: $rearStop cm", MineColors.HazardRed, Modifier.weight(1f))
                DerivedDistChip("Caution Slow: $caution cm", MineColors.WarnAmber, Modifier.weight(1f))
            }

            Spacer(Modifier.height(6.dp))
            TuneSwitchRow(
                label = "Manual Collision Guard (W / X)",
                checked = state.collisionGuardEnabled,
                onCheckedChange = onToggleGuard
            )
        }

        // 4. Gas Thresholds & Calibration Card
        ExpandableTuneCard(title = "4. GAS THRESHOLDS & CALIBRATION", initialExpanded = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = warnInput,
                    onValueChange = {
                        warnInput = it.filter { ch -> ch.isDigit() }
                        thresholdError = null
                    },
                    label = { Text("Warn (20–584)", fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = hazInput,
                    onValueChange = {
                        hazInput = it.filter { ch -> ch.isDigit() }
                        thresholdError = null
                    },
                    label = { Text("Haz (36–600)", fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val w = warnInput.toIntOrNull()
                        val h = hazInput.toIntOrNull()
                        if (w == null || h == null) {
                            thresholdError = "Enter numeric Warn and Hazard deltas"
                        } else {
                            thresholdError = onApplyGasThresholds(w, h)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MineColors.AccentCyan,
                        contentColor = MineColors.BgCanvas
                    )
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold)
                }
            }

            if (thresholdError != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = thresholdError!!,
                    color = MineColors.HazardRed,
                    fontSize = 12.sp
                )
            } else {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Rule: Warn >= 20, Haz > Warn + 15, Haz <= 600 (sends T<w>,<h>)",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = { showRecalibrateDialog = true },
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MineColors.WarnAmber),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MineColors.WarnAmber)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Recalibrate Clean-Air Baseline (K)", fontWeight = FontWeight.Bold)
            }
        }

        // 5. Alerts & Audio Card
        ExpandableTuneCard(title = "5. ALERTS & AUDIO", initialExpanded = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Robot Buzzer (Y On / U Muted)", style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onHornTest,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp),
                        border = BorderStroke(1.dp, MineColors.WarnAmber),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MineColors.WarnAmber)
                    ) {
                        Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Horn (Z)", fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = !state.buzzerMuted,
                        onCheckedChange = { onToggleBuzzerMute(!it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = MineColors.AccentCyan)
                    )
                }
            }

            TuneSwitchRow("Phone Hazard Alarm Sound", state.alarmSoundEnabled, onAlarmSoundChanged)
            TuneSwitchRow("Phone Vibration (HAZ / INTR / BLOCKED)", state.vibrationEnabled, onVibrationChanged)
        }
    }
}

@Composable
private fun ExpandableTuneCard(
    title: String,
    initialExpanded: Boolean,
    content: @Composable () -> Unit
) {
    var expanded by rememberSaveable(title) { mutableStateOf(initialExpanded) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MineColors.SurfaceCard,
        border = BorderStroke(1.dp, MineColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MineColors.AccentCyan
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MineColors.TextSecondary
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun TuneSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = MineColors.AccentCyan)
        )
    }
}

@Composable
private fun DerivedDistChip(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
