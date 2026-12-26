package com.ozone170.smokemine

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ozone170.smokemine.data.AppTab
import com.ozone170.smokemine.data.RobotMode
import com.ozone170.smokemine.ui.MainViewModel
import com.ozone170.smokemine.ui.UiFeedbackEvent
import com.ozone170.smokemine.ui.components.ConnectOnboardingSheet
import com.ozone170.smokemine.ui.components.MineTopAppBar
import com.ozone170.smokemine.ui.components.PersistentStatusBanner
import com.ozone170.smokemine.ui.screens.DriveScreen
import com.ozone170.smokemine.ui.screens.LogsScreen
import com.ozone170.smokemine.ui.screens.SensorsScreen
import com.ozone170.smokemine.ui.screens.SentryScreen
import com.ozone170.smokemine.ui.screens.TuneScreen
import com.ozone170.smokemine.ui.theme.MineColors
import com.ozone170.smokemine.ui.theme.SmokeMineTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.all { it }
        if (granted) {
            ensureBluetoothEnabledAndOpenSheet()
        } else {
            Toast.makeText(
                this,
                "Bluetooth permission is required for HC-05 connection",
                Toast.LENGTH_SHORT
            ).show()
            viewModel.openConnectSheet()
        }
    }

    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.openConnectSheet()
    }

    private val exportCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val csv = viewModel.buildSessionCsv()
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(csv.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            Toast.makeText(this, "Session CSV exported", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "CSV export failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            SmokeMineTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val haptic = LocalHapticFeedback.current
                var activeTab by rememberSaveable { mutableStateOf(AppTab.DRIVE) }

                // Keep screen awake while connected or in Demo Mode
                LaunchedEffect(state.connectionStatus.isConnectedOrDemo) {
                    if (state.connectionStatus.isConnectedOrDemo) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                // Audio + vibration + toast effects
                LaunchedEffect(Unit) {
                    viewModel.feedback.collect { event ->
                        when (event) {
                            is UiFeedbackEvent.ButtonTap -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            is UiFeedbackEvent.CollisionBlocked -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (viewModel.state.value.vibrationEnabled) {
                                    vibrateOnce(140L)
                                }
                            }
                            is UiFeedbackEvent.HazardAlert -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val cur = viewModel.state.value
                                if (cur.vibrationEnabled) {
                                    vibrateHazardWaveform()
                                }
                                if (cur.alarmSoundEnabled) {
                                    playAlarmBeep()
                                }
                            }
                            is UiFeedbackEvent.Toast -> {
                                Toast.makeText(this@MainActivity, event.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                if (state.showConnectSheet) {
                    ConnectOnboardingSheet(
                        state = state,
                        onDismiss = { viewModel.dismissConnectSheet() },
                        onRefreshDevices = { requestBluetoothAndRefresh() },
                        onOpenBluetoothSettings = {
                            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        },
                        onSelectDevice = { device -> viewModel.connectToPairedDevice(device) },
                        onStartDemo = { viewModel.startDemoMode() },
                        onDisconnect = { viewModel.disconnectOrExitDemo() }
                    )
                }

                Scaffold(
                    containerColor = MineColors.BgCanvas,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        Column {
                            MineTopAppBar(
                                state = state,
                                onBluetoothClick = { requestBluetoothAndRefresh() },
                                onEStopClick = { viewModel.triggerEStop() }
                            )
                            PersistentStatusBanner(
                                state = state,
                                onDismissError = { viewModel.dismissError() }
                            )
                        }
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MineColors.SurfaceCard,
                            contentColor = MineColors.TextPrimary
                        ) {
                            AppTab.entries.forEach { tab ->
                                val icon = when (tab) {
                                    AppTab.DRIVE -> Icons.Rounded.DirectionsCar
                                    AppTab.SENSORS -> Icons.Rounded.Sensors
                                    AppTab.SENTRY -> Icons.Rounded.Security
                                    AppTab.TUNE -> Icons.Rounded.Tune
                                    AppTab.LOGS -> Icons.Rounded.Terminal
                                }
                                NavigationBarItem(
                                    selected = activeTab == tab,
                                    onClick = { activeTab = tab },
                                    icon = { Icon(icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MineColors.AccentCyan,
                                        selectedTextColor = MineColors.AccentCyan,
                                        unselectedIconColor = MineColors.TextSecondary,
                                        unselectedTextColor = MineColors.TextSecondary,
                                        indicatorColor = MineColors.AccentCyan.copy(alpha = 0.16f)
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (activeTab) {
                            AppTab.DRIVE -> DriveScreen(
                                state = state,
                                onModeSelect = { viewModel.setMode(it) },
                                onDriveDown = { viewModel.onDriveDown(it) },
                                onDriveRelease = { viewModel.onDriveRelease() },
                                onStopClick = { viewModel.onStopClick() },
                                onToggleGuard = { viewModel.toggleCollisionGuard(it) },
                                onSpeedPreset = { viewModel.onDriveSpeedCommit(it) },
                                onServoPeek = { viewModel.sendServoPeek(it) },
                                onHornTest = { viewModel.sendHornTest() },
                                onToggleMute = { viewModel.toggleBuzzerMute(it) }
                            )

                            AppTab.SENSORS -> SensorsScreen(state = state)

                            AppTab.SENTRY -> SentryScreen(
                                state = state,
                                onArmSentry = { viewModel.setMode(RobotMode.SENTRY) },
                                onDisarmToManual = { viewModel.setMode(RobotMode.MANUAL) },
                                onHornTest = { viewModel.sendHornTest() },
                                onAcknowledgeAlert = { viewModel.acknowledgeSentryAlert() },
                                onClearHistory = { viewModel.clearAlertHistory() }
                            )

                            AppTab.TUNE -> TuneScreen(
                                state = state,
                                onOpenDevicePicker = { requestBluetoothAndRefresh() },
                                onDisconnect = { viewModel.disconnectOrExitDemo() },
                                onAutoReconnectChanged = { viewModel.updateAutoReconnect(it) },
                                onDriveSpeedSliding = { viewModel.onDriveSpeedSliding(it) },
                                onDriveSpeedCommit = { viewModel.onDriveSpeedCommit(it) },
                                onTurnSpeedSliding = { viewModel.onTurnSpeedSliding(it) },
                                onTurnSpeedCommit = { viewModel.onTurnSpeedCommit(it) },
                                onSwapLeftRightChanged = { viewModel.updateSwapLeftRight(it) },
                                onInvertForwardBackChanged = { viewModel.updateInvertForwardBack(it) },
                                onStopDistanceSliding = { viewModel.onStopDistanceSliding(it) },
                                onStopDistanceCommit = { viewModel.onStopDistanceCommit(it) },
                                onToggleGuard = { viewModel.toggleCollisionGuard(it) },
                                onApplyGasThresholds = { w, h -> viewModel.applyGasThresholds(w, h) },
                                onRecalibrateGas = { viewModel.sendRecalibrateGas() },
                                onToggleBuzzerMute = { viewModel.toggleBuzzerMute(it) },
                                onHornTest = { viewModel.sendHornTest() },
                                onAlarmSoundChanged = { viewModel.updateAlarmSound(it) },
                                onVibrationChanged = { viewModel.updateVibration(it) }
                            )

                            AppTab.LOGS -> LogsScreen(
                                state = state,
                                onSelectFilter = { viewModel.setLogFilter(it) },
                                onToggleAutoScroll = { viewModel.toggleAutoScrollLogs() },
                                onClearLogs = { viewModel.clearLogs() },
                                onSendRaw = { viewModel.sendRawCommand(it) },
                                onExportCsv = {
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                                    exportCsvLauncher.launch("smokemine_v51_$stamp.csv")
                                },
                                onShareCsv = {
                                    val csv = viewModel.buildSessionCsv()
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_SUBJECT, "SmokeMine Scout Telemetry CSV")
                                        putExtra(Intent.EXTRA_TEXT, csv)
                                    }
                                    startActivity(Intent.createChooser(shareIntent, "Share Telemetry CSV"))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun requestBluetoothAndRefresh() {
        val bt = viewModel.bluetoothController
        if (!bt.isBluetoothSupported()) {
            viewModel.openConnectSheet()
            return
        }
        if (!bt.hasConnectPermission() || !bt.hasScanPermission()) {
            permissionLauncher.launch(bt.requiredPermissions())
        } else {
            ensureBluetoothEnabledAndOpenSheet()
        }
    }

    @SuppressLint("MissingPermission")
    private fun ensureBluetoothEnabledAndOpenSheet() {
        val bt = viewModel.bluetoothController
        if (bt.isBluetoothSupported() && !bt.isBluetoothEnabled()) {
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } else {
            viewModel.openConnectSheet()
        }
    }

    private fun vibrateOnce(durationMs: Long) {
        val vibrator = appVibrator() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(durationMs)
        }
    }

    private fun vibrateHazardWaveform() {
        val vibrator = appVibrator() ?: return
        val pattern = longArrayOf(0L, 180L, 100L, 180L, 100L, 260L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, -1)
        }
    }

    private fun appVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun playAlarmBeep() {
        try {
            val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
            tone.startTone(ToneGenerator.TONE_SUP_ERROR, 420)
            window.decorView.postDelayed({
                try {
                    tone.release()
                } catch (_: Exception) {
                }
            }, 550L)
        } catch (_: Exception) {
        }
    }
}
