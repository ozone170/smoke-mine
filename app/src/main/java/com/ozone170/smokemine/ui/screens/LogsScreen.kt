package com.ozone170.smokemine.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozone170.smokemine.data.LogDirection
import com.ozone170.smokemine.data.LogFilter
import com.ozone170.smokemine.data.RobotState
import com.ozone170.smokemine.ui.theme.MineColors
import com.ozone170.smokemine.ui.theme.TabularMono

@Composable
fun LogsScreen(
    state: RobotState,
    onSelectFilter: (LogFilter) -> Unit,
    onToggleAutoScroll: () -> Unit,
    onClearLogs: () -> Unit,
    onSendRaw: (String) -> Unit,
    onExportCsv: () -> Unit,
    onShareCsv: () -> Unit
) {
    var rawInput by remember { mutableStateOf("") }
    var wiringExpanded by rememberSaveable { mutableStateOf(false) }

    val filteredEntries = remember(state.logEntries, state.logFilter) {
        when (state.logFilter) {
            LogFilter.ALL -> state.logEntries
            LogFilter.ALERTS -> state.logEntries.filter { it.direction == LogDirection.ALERT }
            LogFilter.RX -> state.logEntries.filter { it.direction == LogDirection.RX || it.direction == LogDirection.ACK }
            LogFilter.TX -> state.logEntries.filter { it.direction == LogDirection.TX }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(filteredEntries.size, state.autoScrollLogs) {
        if (state.autoScrollLogs && filteredEntries.isNotEmpty()) {
            listState.scrollToItem(filteredEntries.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Filter Chips + Pause Auto-scroll + Clear
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LogFilter.entries.forEach { filter ->
                FilterChip(
                    selected = state.logFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter.label, fontSize = 11.sp, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MineColors.AccentCyan.copy(alpha = 0.2f),
                        selectedLabelColor = MineColors.AccentCyan
                    )
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onToggleAutoScroll, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (state.autoScrollLogs) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.autoScrollLogs) "Pause auto-scroll" else "Resume auto-scroll",
                    tint = if (state.autoScrollLogs) MineColors.AccentCyan else MineColors.WarnAmber
                )
            }
            IconButton(onClick = onClearLogs, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Clear logs",
                    tint = MineColors.TextSecondary
                )
            }
        }

        // Monospace Color-Coded Terminal (300-line ring buffer)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MineColors.BgCanvas,
            border = BorderStroke(1.dp, MineColors.BorderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (filteredEntries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No serial messages for ${state.logFilter.label} filter.",
                        style = TabularMono.copy(fontSize = 12.sp),
                        color = MineColors.TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(filteredEntries, key = { it.id }) { entry ->
                        val color = when (entry.direction) {
                            LogDirection.TX -> MineColors.AccentCyan
                            LogDirection.RX -> MineColors.TextSecondary
                            LogDirection.ACK -> MineColors.SafeGreen
                            LogDirection.ALERT -> MineColors.HazardRed
                            LogDirection.SYS -> MineColors.AccentIndigo
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${entry.timestampText} [${entry.direction.name}] ",
                                style = TabularMono.copy(fontSize = 11.sp),
                                color = color.copy(alpha = 0.85f)
                            )
                            Text(
                                text = entry.text,
                                style = TabularMono.copy(fontSize = 11.sp),
                                color = color
                            )
                        }
                    }
                }
            }
        }

        // Raw Command Sender
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = rawInput,
                onValueChange = { rawInput = it },
                placeholder = { Text("Raw cmd (e.g. A, V200, P40, T70,140)", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (rawInput.isNotBlank()) {
                        onSendRaw(rawInput)
                        rawInput = ""
                    }
                },
                modifier = Modifier.height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MineColors.AccentCyan,
                    contentColor = MineColors.BgCanvas
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", modifier = Modifier.size(18.dp))
            }
        }

        // Export Session CSV + Share
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExportCsv,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                border = BorderStroke(1.dp, MineColors.AccentCyan),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MineColors.AccentCyan)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save CSV (${state.sessionSampleCount})", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onShareCsv,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                border = BorderStroke(1.dp, MineColors.BorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MineColors.TextPrimary)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share CSV", fontSize = 12.sp)
            }
        }

        // Collapsible Robot Wiring Reference (v5.1)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MineColors.SurfaceCard,
            border = BorderStroke(1.dp, MineColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { wiringExpanded = !wiringExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Robot Wiring Reference (v5.1)",
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 14.sp
                    )
                    Icon(
                        imageVector = if (wiringExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MineColors.TextSecondary
                    )
                }

                AnimatedVisibility(visible = wiringExpanded) {
                    Column(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .background(MineColors.SurfaceElevated, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        WiringLine("CORE", "L298N: ENA=D5, IN1=D2, IN2=D3, IN3=D4, IN4=D7, ENB=D6")
                        WiringLine("CORE", "Buzzer=D8 | I2C LCD=A4/A5 | HC-05=D0/D1 (9600)")
                        WiringLine("FRONT", "MQ-135=A0 | HC-SR04=D10(T)/D11(E) | SG90=D9")
                        WiringLine("BACK", "MQ-135=A1 | HC-SR04=D13(T)/D12(E) | SG90=A2")
                        WiringLine("FREE", "A3 reserved for future NEO-6M GPS (NO temp sensors)")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "POWER SAFETY: L298N +5V Row 1 feeds servos/sensors separately from Arduino 5V red + strip; keep Common GND tied across battery, L298N, Arduino, and breadboard rails.",
                            fontSize = 11.sp,
                            color = MineColors.WarnAmber
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WiringLine(group: String, detail: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "[$group] ",
            style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = MineColors.AccentCyan
        )
        Text(
            text = detail,
            style = TabularMono.copy(fontSize = 11.sp),
            color = MineColors.TextPrimary
        )
    }
}
