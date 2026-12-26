package com.ozone170.smokemine.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozone170.smokemine.data.RobotState
import com.ozone170.smokemine.ui.components.DualGasTrendChart
import com.ozone170.smokemine.ui.components.DualRadarCanvas
import com.ozone170.smokemine.ui.theme.MineColors
import com.ozone170.smokemine.ui.theme.TabularMono

@Composable
fun SensorsScreen(state: RobotState) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Card 1: Dual Ultrasonic Radar Cone (0-400 cm)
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
                        text = "DUAL ULTRASONIC RADAR (0–400 cm)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MineColors.TextPrimary
                    )
                    Text(
                        text = "Angle ${state.lastServoAngleDeg}°",
                        style = TabularMono.copy(fontSize = 11.sp),
                        color = MineColors.AccentIndigo
                    )
                }

                Spacer(Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                ) {
                    DualRadarCanvas(
                        dfCm = state.dfCm,
                        drCm = state.drCm,
                        stopCm = state.stopDistanceCm,
                        servoAngleDeg = state.lastServoAngleDeg
                    )

                    // Numeric pills beside Front (top-left) and Back (bottom-right) cones
                    RadarDistancePill(
                        label = "DF: ${state.dfCm?.let { "$it cm" } ?: "-- cm"}",
                        color = MineColors.AccentCyan,
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                    RadarDistancePill(
                        label = "DR: ${state.drCm?.let { "$it cm" } ?: "-- cm"}",
                        color = MineColors.AccentIndigo,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }
            }
        }

        // Card 2: Dual MQ-135 Smoke & Gas Trend Graph (60-sample window)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MineColors.SurfaceCard,
            border = BorderStroke(1.dp, MineColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "DUAL MQ-135 GAS TREND (60 SAMPLES)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MineColors.TextPrimary
                )

                Spacer(Modifier.height(8.dp))

                val dfDeltaStr = state.deltaF?.let { if (it >= 0) "+$it" else "$it" } ?: "--"
                val drDeltaStr = state.deltaR?.let { if (it >= 0) "+$it" else "$it" } ?: "--"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "● GF: ${state.gf ?: "--"} ($dfDeltaStr) Base: ${state.bf ?: "--"}",
                        style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = MineColors.AccentCyan
                    )
                    Text(
                        text = "● GR: ${state.gr ?: "--"} ($drDeltaStr) Base: ${state.br ?: "--"}",
                        style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = MineColors.AccentIndigo
                    )
                }

                Spacer(Modifier.height(8.dp))

                DualGasTrendChart(
                    samples = state.gasHistory,
                    baseFront = state.bf,
                    baseRear = state.br,
                    warnDelta = state.warnDelta,
                    hazDelta = state.hazDelta,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                )
            }
        }

        // Card 3: Peak & Environment Summary Row
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MineColors.SurfaceCard,
            border = BorderStroke(1.dp, MineColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "SESSION SUMMARY",
                    style = MaterialTheme.typography.labelMedium,
                    color = MineColors.TextPrimary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryMetricTile("Peak GF", state.peakGf?.toString() ?: "--", MineColors.AccentCyan, Modifier.weight(1f))
                    SummaryMetricTile("Peak GR", state.peakGr?.toString() ?: "--", MineColors.AccentIndigo, Modifier.weight(1f))
                    SummaryMetricTile("Warn / Haz", "+${state.warnDelta} / +${state.hazDelta}", MineColors.WarnAmber, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryMetricTile("Active ACT", state.action, MineColors.TextPrimary, Modifier.weight(1f))
                    SummaryMetricTile("Drive SPD", "${state.speedPwm ?: "--"} PWM", MineColors.SafeGreen, Modifier.weight(1f))
                }
            }
        }

        // Card 4: Expansion Slot — GPS (NEO-6M on Free Pin A3)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MineColors.SurfaceCard,
            border = BorderStroke(
                1.dp,
                if (state.gpsReading != null) MineColors.SafeGreen else MineColors.BorderSubtle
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
                            Icons.Rounded.GpsFixed,
                            contentDescription = null,
                            tint = if (state.gpsReading != null) MineColors.SafeGreen else MineColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "GPS Tracker (NEO-6M · Pin A3)",
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = 14.sp
                        )
                    }

                    val gps = state.gpsReading
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (gps != null) {
                            MineColors.SafeGreen.copy(alpha = 0.16f)
                        } else {
                            MineColors.SurfaceElevated
                        }
                    ) {
                        Text(
                            text = if (gps != null) "LOCKED" else "Standby — Module Not Installed",
                            color = if (gps != null) MineColors.SafeGreen else MineColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                val gps = state.gpsReading
                if (gps != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "LAT: ${gps.latitude}   LON: ${gps.longitude}   SATS: ${gps.sats ?: "--"}",
                        style = TabularMono.copy(fontSize = 12.sp),
                        color = MineColors.TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val uri = Uri.parse("geo:${gps.latitude},${gps.longitude}?q=${gps.latitude},${gps.longitude}(SmokeMine+Scout)")
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        },
                        border = BorderStroke(1.dp, MineColors.AccentCyan),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MineColors.AccentCyan)
                    ) {
                        Text("Open in Google Maps")
                    }
                } else {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Pin A3 is reserved for future NEO-6M GPS telemetry (| GPS:<lat>,<lon> | SATS:<n>). Live coordinates unlock automatically once wired.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun RadarDistancePill(label: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = MineColors.BgCanvas.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.7f))
    ) {
        Text(
            text = label,
            style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MineColors.SurfaceElevated,
        border = BorderStroke(1.dp, MineColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(text = label, fontSize = 10.sp, color = MineColors.TextSecondary)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = TabularMono.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1
            )
        }
    }
}
