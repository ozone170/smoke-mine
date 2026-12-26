package com.ozone170.smokemine.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozone170.smokemine.data.ConnectionStatus
import com.ozone170.smokemine.data.GasStatus
import com.ozone170.smokemine.data.PairedDevice
import com.ozone170.smokemine.data.RobotState
import com.ozone170.smokemine.ui.theme.MineColors
import com.ozone170.smokemine.ui.theme.TabularMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MineTopAppBar(
    state: RobotState,
    onBluetoothClick: () -> Unit,
    onEStopClick: () -> Unit
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MineColors.SurfaceCard,
            titleContentColor = MineColors.TextPrimary
        ),
        title = {
            Text(
                text = "SmokeMine Scout",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        actions = {
            val (pillText, pillColor, pillBg) = when (val conn = state.connectionStatus) {
                is ConnectionStatus.Connected -> Triple(
                    conn.deviceName.take(11),
                    MineColors.AccentCyan,
                    MineColors.AccentCyan.copy(alpha = 0.14f)
                )
                is ConnectionStatus.Connecting -> Triple(
                    "LINKING…",
                    MineColors.WarnAmber,
                    MineColors.WarnAmber.copy(alpha = 0.14f)
                )
                is ConnectionStatus.Reconnecting -> Triple(
                    "RETRY ${conn.attempt}/${conn.maxAttempts}",
                    MineColors.WarnAmber,
                    MineColors.WarnAmber.copy(alpha = 0.14f)
                )
                is ConnectionStatus.Demo -> Triple(
                    "DEMO MODE",
                    MineColors.WarnAmber,
                    MineColors.WarnAmber.copy(alpha = 0.18f)
                )
                is ConnectionStatus.Disconnected -> Triple(
                    "CONNECT",
                    MineColors.TextSecondary,
                    MineColors.SurfaceElevated
                )
            }

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onBluetoothClick),
                shape = RoundedCornerShape(999.dp),
                color = pillBg,
                border = BorderStroke(1.dp, pillColor.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(pillColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = pillText,
                        style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = pillColor,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            OutlinedButton(
                onClick = onEStopClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.5.dp, MineColors.HazardRed),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MineColors.HazardRed.copy(alpha = 0.14f),
                    contentColor = MineColors.HazardRed
                )
            ) {
                Text(
                    text = "E-STOP",
                    style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                )
            }

            Spacer(Modifier.width(8.dp))
        }
    )
}

@Composable
fun PersistentStatusBanner(
    state: RobotState,
    onDismissError: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (state.errorMessage != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MineColors.HazardRed.copy(alpha = 0.18f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MineColors.HazardRed,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = state.errorMessage,
                    color = MineColors.TextPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismissError, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss error",
                        tint = MineColors.TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (state.isWarmingUp) {
            val total = state.warmupTotalSeconds.coerceAtLeast(1)
            val progress = ((total - state.warmupSeconds).toFloat() / total.toFloat()).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MineColors.WarnAmber.copy(alpha = 0.15f))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "WARMUP ${state.warmupSeconds}s",
                        style = TabularMono.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                        color = MineColors.WarnAmber
                    )
                    Text(
                        text = "GF:${state.warmupGf ?: "--"}  GR:${state.warmupGr ?: "--"}",
                        style = TabularMono.copy(fontSize = 12.sp),
                        color = MineColors.TextPrimary
                    )
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MineColors.WarnAmber,
                    trackColor = MineColors.SurfaceElevated
                )
            }
            return
        }

        val isCritical = state.gasStatus.isCritical ||
            state.activeAlertBanner?.contains("INTR", ignoreCase = true) == true
        val isWarn = state.gasStatus == GasStatus.WARN ||
            state.activeAlertBanner?.contains("BLOCKED", ignoreCase = true) == true

        val transition = rememberInfiniteTransition(label = "banner_pulse")
        val pulseAlpha by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(420),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alpha"
        )

        val (accentColor, labelText) = when {
            state.gasStatus == GasStatus.INTR -> MineColors.SentryViolet to
                (state.activeAlertBanner ?: "INTRUDER DETECTED!")
            state.gasStatus == GasStatus.HAZB -> MineColors.HazardRed to
                (state.activeAlertBanner ?: "HAZ! FRONT+REAR GAS")
            state.gasStatus == GasStatus.HAZF -> MineColors.HazardRed to
                (state.activeAlertBanner ?: "HAZ! FRONT GAS")
            state.gasStatus == GasStatus.HAZR -> MineColors.HazardRed to
                (state.activeAlertBanner ?: "HAZ! REAR GAS")
            state.activeAlertBanner?.contains("BLOCKED", ignoreCase = true) == true ->
                MineColors.WarnAmber to state.activeAlertBanner
            isWarn -> MineColors.WarnAmber to (state.activeAlertBanner ?: "WARN — ELEVATED GAS")
            else -> MineColors.SafeGreen to "SAFE — AIR CLEAR"
        }

        val animatedBg by animateColorAsState(
            targetValue = accentColor.copy(alpha = if (isCritical) 0.24f else 0.14f),
            label = "banner_bg"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (isCritical) pulseAlpha else 1f)
                .background(animatedBg)
                .border(width = 0.5.dp, color = accentColor.copy(alpha = 0.45f))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = labelText,
                    style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = "ACT:${state.action}  SPD:${state.speedPwm ?: "--"}",
                style = TabularMono.copy(fontSize = 11.sp),
                color = MineColors.TextPrimary,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectOnboardingSheet(
    state: RobotState,
    onDismiss: () -> Unit,
    onRefreshDevices: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onSelectDevice: (PairedDevice) -> Unit,
    onStartDemo: () -> Unit,
    onDisconnect: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MineColors.SurfaceCard,
        contentColor = MineColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Connect SmokeMine Scout",
                    style = MaterialTheme.typography.titleLarge
                )
                if (state.connectionStatus.isConnectedOrDemo) {
                    OutlinedButton(
                        onClick = {
                            onDisconnect()
                            onDismiss()
                        },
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

            Spacer(Modifier.height(10.dp))

            // Brief visual 3-step guide
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MineColors.SurfaceElevated,
                border = BorderStroke(1.dp, MineColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    OnboardingStep("1", "Pair HC-05 in Android Settings (9600 baud, PIN 1234 or 0000)")
                    Spacer(Modifier.height(4.dp))
                    OnboardingStep("2", "Allow Nearby Devices permission when prompted")
                    Spacer(Modifier.height(4.dp))
                    OnboardingStep("3", "Tap HC-05 below — or explore offline with Demo Simulation")
                }
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = onStartDemo,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MineColors.WarnAmber,
                    contentColor = MineColors.BgCanvas
                )
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Try Demo Simulation (No Robot Needed)", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PAIRED BLUETOOTH DEVICES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MineColors.AccentCyan
                )
                Row {
                    IconButton(onClick = onOpenBluetoothSettings, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Bluetooth Settings",
                            tint = MineColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onRefreshDevices, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh paired devices",
                            tint = MineColors.AccentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            if (state.pairedDevices.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MineColors.SurfaceElevated,
                    border = BorderStroke(1.dp, MineColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "No paired devices visible yet. Grant Bluetooth permissions or pair HC-05 in Android Bluetooth Settings.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onOpenBluetoothSettings) {
                            Text("Open Bluetooth Settings")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.pairedDevices, key = { it.address }) { device ->
                        val isLast = state.lastDeviceAddress.equals(device.address, ignoreCase = true)
                        val borderColor = when {
                            device.isHcModule -> MineColors.AccentCyan
                            isLast -> MineColors.AccentIndigo
                            else -> MineColors.BorderSubtle
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MineColors.SurfaceElevated,
                            border = BorderStroke(if (device.isHcModule) 1.5.dp else 1.dp, borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectDevice(device) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (device.isHcModule) {
                                        Icons.Rounded.BluetoothConnected
                                    } else {
                                        Icons.Rounded.Bluetooth
                                    },
                                    contentDescription = null,
                                    tint = if (device.isHcModule) MineColors.AccentCyan else MineColors.TextSecondary
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isLast) "${device.name} (Last)" else device.name,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MineColors.TextPrimary
                                    )
                                    Text(
                                        text = device.address,
                                        style = TabularMono.copy(fontSize = 11.sp),
                                        color = MineColors.TextSecondary
                                    )
                                }
                                if (device.isHcModule) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MineColors.AccentCyan.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "HC MODULE",
                                            color = MineColors.AccentCyan,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingStep(step: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = CircleShape,
            color = MineColors.AccentCyan.copy(alpha = 0.2f),
            modifier = Modifier.size(20.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = step,
                    color = MineColors.AccentCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = MineColors.TextPrimary)
    }
}
