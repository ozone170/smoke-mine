package com.ozone170.smokemine.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozone170.smokemine.data.AlertEvent
import com.ozone170.smokemine.data.AlertKind
import com.ozone170.smokemine.data.RobotMode
import com.ozone170.smokemine.data.RobotState
import com.ozone170.smokemine.data.SentryState
import com.ozone170.smokemine.ui.components.SentryRoomMapCanvas
import com.ozone170.smokemine.ui.theme.MineColors
import com.ozone170.smokemine.ui.theme.TabularMono

@Composable
fun SentryScreen(
    state: RobotState,
    onArmSentry: () -> Unit,
    onDisarmToManual: () -> Unit,
    onHornTest: () -> Unit,
    onAcknowledgeAlert: () -> Unit,
    onClearHistory: () -> Unit
) {
    val isArmedOrAlert = state.mode == RobotMode.SENTRY || state.sentryState != SentryState.DISARMED
    val isIntruder = state.sentryState == SentryState.INTRUDER || state.triggeredSector != null

    val pulse = rememberInfiniteTransition(label = "sentry_badge")
    val badgeAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(400), RepeatMode.Reverse),
        label = "sentry_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Arm / Disarm Card (Violet Theme)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MineColors.SurfaceCard,
            border = BorderStroke(
                1.5.dp,
                if (isIntruder) MineColors.HazardRed else MineColors.SentryViolet
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MineColors.SentryViolet
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ROOM SENTRY GUARD",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    val badgeColor = when (state.sentryState) {
                        SentryState.DISARMED -> MineColors.TextSecondary
                        SentryState.CALIBRATING -> MineColors.WarnAmber
                        SentryState.ARMED -> MineColors.SentryViolet
                        SentryState.INTRUDER -> MineColors.HazardRed
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = badgeColor.copy(alpha = 0.18f),
                        modifier = Modifier.alpha(if (isIntruder) badgeAlpha else 1f)
                    ) {
                        Text(
                            text = state.sentryState.label,
                            color = badgeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        if (isArmedOrAlert) onDisarmToManual() else onArmSentry()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isArmedOrAlert) MineColors.SurfaceElevated else MineColors.SentryViolet,
                        contentColor = if (isArmedOrAlert) MineColors.WarnAmber else MineColors.TextPrimary
                    ),
                    border = if (isArmedOrAlert) BorderStroke(1.dp, MineColors.WarnAmber) else null
                ) {
                    Text(
                        text = if (isArmedOrAlert) "DISARM TO MANUAL (M)" else "ARM ROOM SENTRY (H)",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // Interactive 6-Sector Circular Room Map
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MineColors.SurfaceCard,
            border = BorderStroke(1.dp, MineColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "6-SECTOR PERIMETER MAP (FRONT & REAR SERVOS)",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    SentryRoomMapCanvas(
                        sentryState = state.sentryState,
                        activeSweepIsFront = state.activeSweepIsFront,
                        activeSweepAngleDeg = state.activeSweepAngleDeg,
                        triggeredSector = state.triggeredSector
                    )
                }
            }
        }

        // Quick Response Bar (visible on alert)
        if (isIntruder) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MineColors.HazardRed.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MineColors.HazardRed),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "INTRUDER RESPONSE",
                        color = MineColors.HazardRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onHornTest,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                            border = BorderStroke(1.dp, MineColors.WarnAmber),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MineColors.WarnAmber)
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Horn (Z)", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onDisarmToManual,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                            border = BorderStroke(1.dp, MineColors.AccentCyan),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MineColors.AccentCyan)
                        ) {
                            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Manual (M)", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onAcknowledgeAlert,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                            border = BorderStroke(1.dp, MineColors.SafeGreen),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MineColors.SafeGreen)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ack", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Intruder & Gas Alert History Feed
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MineColors.SurfaceCard,
            border = BorderStroke(1.dp, MineColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "INTRUDER & ALERT HISTORY (${state.alertHistory.size})",
                        style = MaterialTheme.typography.labelMedium
                    )
                    IconButton(onClick = onClearHistory, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Clear history",
                            tint = MineColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                if (state.alertHistory.isEmpty()) {
                    Text(
                        text = "No intruder or gas alerts logged in this session.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.alertHistory.forEach { event ->
                            AlertHistoryRow(event)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertHistoryRow(event: AlertEvent) {
    val (icon, tint) = when (event.kind) {
        AlertKind.INTRUDER -> Icons.Rounded.Security to MineColors.SentryViolet
        AlertKind.SMOKE_FRONT, AlertKind.SMOKE_REAR, AlertKind.SMOKE_BOTH ->
            Icons.Rounded.Warning to MineColors.HazardRed
        AlertKind.WARN_GAS -> Icons.Rounded.Warning to MineColors.WarnAmber
        AlertKind.BLOCKED_FRONT, AlertKind.BLOCKED_REAR ->
            Icons.Rounded.Shield to MineColors.WarnAmber
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MineColors.SurfaceElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = event.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = tint)
                Text(text = event.detail, fontSize = 12.sp, color = MineColors.TextSecondary)
            }
            Text(
                text = event.timestampText,
                style = TabularMono.copy(fontSize = 11.sp),
                color = MineColors.TextSecondary
            )
        }
    }
}
