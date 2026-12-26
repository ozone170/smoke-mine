package com.ozone170.smokemine.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozone170.smokemine.data.DriveDirection
import com.ozone170.smokemine.data.GasStatus
import com.ozone170.smokemine.data.RobotMode
import com.ozone170.smokemine.data.RobotState
import com.ozone170.smokemine.data.SerialCommands
import com.ozone170.smokemine.data.ServoPeekAngle
import com.ozone170.smokemine.ui.components.DriveDPad
import com.ozone170.smokemine.ui.theme.MineColors
import com.ozone170.smokemine.ui.theme.TabularMono

@Composable
fun DriveScreen(
    state: RobotState,
    onModeSelect: (RobotMode) -> Unit,
    onDriveDown: (DriveDirection) -> Unit,
    onDriveRelease: () -> Unit,
    onStopClick: () -> Unit,
    onToggleGuard: (Boolean) -> Unit,
    onSpeedPreset: (Int) -> Unit,
    onServoPeek: (ServoPeekAngle) -> Unit,
    onHornTest: () -> Unit,
    onToggleMute: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 3-way Segmented Mode Switch: AUTO (A) | MANUAL (M) | SENTRY (H)
        val modes = listOf(RobotMode.AUTO, RobotMode.MANUAL, RobotMode.SENTRY)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { idx, mode ->
                val selected = state.mode == mode
                val activeColor = when (mode) {
                    RobotMode.AUTO -> MineColors.AccentCyan
                    RobotMode.MANUAL -> MineColors.WarnAmber
                    RobotMode.SENTRY -> MineColors.SentryViolet
                }
                SegmentedButton(
                    selected = selected,
                    onClick = { onModeSelect(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = activeColor.copy(alpha = 0.22f),
                        activeContentColor = activeColor,
                        activeBorderColor = activeColor,
                        inactiveContainerColor = MineColors.SurfaceCard,
                        inactiveContentColor = MineColors.TextSecondary,
                        inactiveBorderColor = MineColors.BorderSubtle
                    )
                ) {
                    Text(
                        text = "${mode.label} (${mode.wireCmd})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // Dual Mirrored Mini-HUD Cards (FRONT & BACK)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EndMiniHudCard(
                title = "FRONT",
                accentColor = MineColors.AccentCyan,
                distLabel = "DF",
                distCm = state.dfCm,
                stopCm = state.stopDistanceCm,
                gasLabel = "GF",
                gasValue = state.gf,
                delta = state.deltaF,
                isGasHazard = state.gasStatus == GasStatus.HAZF || state.gasStatus == GasStatus.HAZB,
                isGasWarn = state.gasStatus == GasStatus.WARN,
                modifier = Modifier.weight(1f)
            )
            EndMiniHudCard(
                title = "BACK",
                accentColor = MineColors.AccentIndigo,
                distLabel = "DR",
                distCm = state.drCm,
                stopCm = SerialCommands.rearStopCm(state.stopDistanceCm),
                gasLabel = "GR",
                gasValue = state.gr,
                delta = state.deltaR,
                isGasHazard = state.gasStatus == GasStatus.HAZR || state.gasStatus == GasStatus.HAZB,
                isGasWarn = state.gasStatus == GasStatus.WARN,
                modifier = Modifier.weight(1f)
            )
        }

        // Hold-to-Move D-Pad + Collision Guard Toggle
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MineColors.SurfaceCard,
            border = BorderStroke(1.dp, MineColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DriveDPad(
                    isFrontBlocked = state.isFrontBlocked,
                    isRearBlocked = state.isRearBlocked,
                    collisionGuardEnabled = state.collisionGuardEnabled,
                    swapLeftRight = state.swapLeftRight,
                    invertForwardBack = state.invertForwardBack,
                    onDriveDown = onDriveDown,
                    onDriveRelease = onDriveRelease,
                    onStopClick = onStopClick
                )

                Spacer(Modifier.height(10.dp))

                FilterChip(
                    selected = state.collisionGuardEnabled,
                    onClick = { onToggleGuard(!state.collisionGuardEnabled) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (state.collisionGuardEnabled) {
                                "Collision Guard: ON (W)"
                            } else {
                                "Collision Guard: OFF (X)"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MineColors.SafeGreen.copy(alpha = 0.18f),
                        selectedLabelColor = MineColors.SafeGreen,
                        selectedLeadingIconColor = MineColors.SafeGreen,
                        containerColor = MineColors.SurfaceElevated,
                        labelColor = MineColors.TextSecondary
                    )
                )
            }
        }

        // Quick Speed Preset Chips + Servo Peek / Horn / Mute
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MineColors.SurfaceCard,
            border = BorderStroke(1.dp, MineColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DRIVE SPEED",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = "${state.driveSpeed} PWM",
                        style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = MineColors.AccentCyan
                    )
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(
                        "Slow 135" to SerialCommands.PRESET_SLOW,
                        "Patrol 175" to SerialCommands.PRESET_PATROL,
                        "Fast 225" to SerialCommands.PRESET_FAST
                    )
                    presets.forEach { (title, pwm) ->
                        val active = state.driveSpeed == pwm
                        FilterChip(
                            selected = active,
                            onClick = { onSpeedPreset(pwm) },
                            label = {
                                Text(
                                    text = title,
                                    style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MineColors.AccentCyan.copy(alpha = 0.2f),
                                selectedLabelColor = MineColors.AccentCyan,
                                containerColor = MineColors.SurfaceElevated,
                                labelColor = MineColors.TextPrimary
                            )
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ServoPeekAngle.entries.forEach { angle ->
                        val selected = state.lastServoAngleDeg == angle.degrees
                        OutlinedButton(
                            onClick = { onServoPeek(angle) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) MineColors.AccentIndigo else MineColors.BorderSubtle
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) {
                                    MineColors.AccentIndigo.copy(alpha = 0.16f)
                                } else {
                                    MineColors.SurfaceElevated
                                },
                                contentColor = MineColors.TextPrimary
                            )
                        ) {
                            Text(
                                text = angle.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onHornTest,
                        modifier = Modifier.size(48.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MineColors.BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MineColors.SurfaceElevated,
                            contentColor = MineColors.WarnAmber
                        )
                    ) {
                        Icon(
                            Icons.Rounded.Campaign,
                            contentDescription = "Horn Test (Z)",
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    OutlinedButton(
                        onClick = { onToggleMute(!state.buzzerMuted) },
                        modifier = Modifier.size(48.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (state.buzzerMuted) MineColors.HazardRed else MineColors.BorderSubtle
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (state.buzzerMuted) {
                                MineColors.HazardRed.copy(alpha = 0.16f)
                            } else {
                                MineColors.SurfaceElevated
                            },
                            contentColor = if (state.buzzerMuted) {
                                MineColors.HazardRed
                            } else {
                                MineColors.TextPrimary
                            }
                        )
                    ) {
                        Icon(
                            imageVector = if (state.buzzerMuted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = if (state.buzzerMuted) "Unmute (Y)" else "Mute (U)",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EndMiniHudCard(
    title: String,
    accentColor: Color,
    distLabel: String,
    distCm: Int?,
    stopCm: Int,
    gasLabel: String,
    gasValue: Int?,
    delta: Int?,
    isGasHazard: Boolean,
    isGasWarn: Boolean,
    modifier: Modifier = Modifier
) {
    val distColor = when {
        distCm == null -> MineColors.TextSecondary
        distCm <= stopCm -> MineColors.HazardRed
        distCm <= 90 -> MineColors.WarnAmber
        else -> MineColors.SafeGreen
    }
    val animatedFill by animateFloatAsState(
        targetValue = ((distCm ?: 0).coerceIn(0, 400)) / 400f,
        label = "hud_bar"
    )
    val (gasTag, gasColor) = when {
        isGasHazard -> "HAZ!" to MineColors.HazardRed
        isGasWarn -> "WARN" to MineColors.WarnAmber
        else -> "SAFE" to MineColors.SafeGreen
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MineColors.SurfaceCard,
        border = BorderStroke(1.dp, if (isGasHazard) MineColors.HazardRed else MineColors.BorderSubtle),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = gasTag,
                    style = TabularMono.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = gasColor
                )
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = "$distLabel: ${distCm?.let { "$it cm" } ?: "-- cm"}",
                style = TabularMono.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = distColor
            )

            Spacer(Modifier.height(4.dp))

            LinearProgressIndicator(
                progress = { animatedFill },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = distColor,
                trackColor = MineColors.SurfaceElevated
            )

            Spacer(Modifier.height(6.dp))

            val deltaStr = delta?.let { if (it >= 0) "+$it" else "$it" } ?: "--"
            Text(
                text = "$gasLabel: ${gasValue ?: "--"} ($deltaStr)",
                style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = MineColors.TextPrimary
            )
        }
    }
}
