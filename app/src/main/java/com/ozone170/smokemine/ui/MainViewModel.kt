package com.ozone170.smokemine.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ozone170.smokemine.data.AlertEvent
import com.ozone170.smokemine.data.AlertKind
import com.ozone170.smokemine.data.BluetoothController
import com.ozone170.smokemine.data.ConnectionStatus
import com.ozone170.smokemine.data.CsvExporter
import com.ozone170.smokemine.data.DemoSimulator
import com.ozone170.smokemine.data.DriveDirection
import com.ozone170.smokemine.data.GasSample
import com.ozone170.smokemine.data.GasStatus
import com.ozone170.smokemine.data.LogDirection
import com.ozone170.smokemine.data.LogEntry
import com.ozone170.smokemine.data.LogFilter
import com.ozone170.smokemine.data.PairedDevice
import com.ozone170.smokemine.data.ParsedLine
import com.ozone170.smokemine.data.PreferencesRepository
import com.ozone170.smokemine.data.RobotMode
import com.ozone170.smokemine.data.RobotState
import com.ozone170.smokemine.data.SentrySectorTrigger
import com.ozone170.smokemine.data.SentryState
import com.ozone170.smokemine.data.SerialCommands
import com.ozone170.smokemine.data.ServoPeekAngle
import com.ozone170.smokemine.data.TelemetryParser
import com.ozone170.smokemine.data.TelemetryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

sealed class UiFeedbackEvent {
    data object HazardAlert : UiFeedbackEvent()
    data object CollisionBlocked : UiFeedbackEvent()
    data object ButtonTap : UiFeedbackEvent()
    data class Toast(val message: String) : UiFeedbackEvent()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PreferencesRepository(application)
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val shortTimeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val idGenerator = AtomicLong(1L)

    private val _state = MutableStateFlow(
        RobotState(
            showConnectSheet = !prefs.onboardingCompleted,
            driveSpeed = prefs.driveSpeed,
            turnSpeed = prefs.turnSpeed,
            stopDistanceCm = prefs.stopDistanceCm,
            collisionGuardEnabled = prefs.collisionGuardEnabled,
            warnDelta = prefs.warnDelta,
            hazDelta = prefs.hazDelta,
            swapLeftRight = prefs.swapLeftRight,
            invertForwardBack = prefs.invertForwardBack,
            autoReconnect = prefs.autoReconnect,
            alarmSoundEnabled = prefs.alarmSoundEnabled,
            vibrationEnabled = prefs.vibrationEnabled,
            lastDeviceAddress = prefs.lastDeviceAddress
        )
    )
    val state: StateFlow<RobotState> = _state.asStateFlow()

    private val _feedback = MutableSharedFlow<UiFeedbackEvent>(extraBufferCapacity = 32)
    val feedback: SharedFlow<UiFeedbackEvent> = _feedback.asSharedFlow()

    private val telemetrySession = ArrayList<TelemetryPoint>()
    private val sessionLock = Any()

    private var driveSpeedJob: Job? = null
    private var turnSpeedJob: Job? = null
    private var stopDistanceJob: Job? = null
    private var lastServoSendMs = 0L
    private var sweepStepIndex = 0

    private val demoSimulator = DemoSimulator { line ->
        viewModelScope.launch {
            processIncomingLine(line)
        }
    }

    private val btListener = object : BluetoothController.Listener {
        override fun onConnectionChanged(status: ConnectionStatus) {
            viewModelScope.launch {
                _state.update { it.copy(connectionStatus = status) }
                when (status) {
                    is ConnectionStatus.Connected -> {
                        appendLog(LogDirection.SYS, "Connected to ${status.deviceName} (${status.deviceAddress})")
                    }
                    is ConnectionStatus.Connecting -> {
                        appendLog(LogDirection.SYS, "Connecting to ${status.deviceName}…")
                    }
                    is ConnectionStatus.Reconnecting -> {
                        appendLog(LogDirection.SYS, "Reconnecting (${status.attempt}/${status.maxAttempts})…")
                    }
                    is ConnectionStatus.Disconnected -> {
                        appendLog(LogDirection.SYS, "Disconnected")
                    }
                    is ConnectionStatus.Demo -> {
                        appendLog(LogDirection.SYS, "Demo Simulation active")
                    }
                }
            }
        }

        override fun onLineReceived(line: String) {
            viewModelScope.launch {
                processIncomingLine(line)
            }
        }

        override fun onLineSent(rawCommand: String) {
            viewModelScope.launch {
                appendLog(LogDirection.TX, rawCommand.replace("\n", "\\n").replace("\r", ""))
            }
        }

        override fun onError(message: String) {
            viewModelScope.launch {
                appendLog(LogDirection.ALERT, "ERR: $message")
                _state.update { it.copy(errorMessage = message) }
                _feedback.tryEmit(UiFeedbackEvent.Toast(message))
            }
        }
    }

    val bluetoothController = BluetoothController(application, btListener).apply {
        autoReconnectEnabled = prefs.autoReconnect
    }

    fun openConnectSheet() {
        refreshPairedDevices()
        _state.update { it.copy(showConnectSheet = true) }
    }

    fun dismissConnectSheet() {
        prefs.onboardingCompleted = true
        _state.update { it.copy(showConnectSheet = false) }
    }

    fun dismissError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun refreshPairedDevices() {
        val list = bluetoothController.getPairedDevices()
        _state.update { it.copy(pairedDevices = list, lastDeviceAddress = prefs.lastDeviceAddress) }
    }

    fun connectToPairedDevice(device: PairedDevice) {
        demoSimulator.stop()
        prefs.onboardingCompleted = true
        prefs.lastDeviceAddress = device.address
        prefs.lastDeviceName = device.name
        _state.update {
            it.copy(
                showConnectSheet = false,
                errorMessage = null,
                lastDeviceAddress = device.address
            )
        }
        bluetoothController.connect(device.address, device.name)
    }

    fun startDemoMode() {
        bluetoothController.disconnect()
        prefs.onboardingCompleted = true
        _state.update {
            it.copy(
                connectionStatus = ConnectionStatus.Demo,
                showConnectSheet = false,
                errorMessage = null,
                isWarmingUp = true,
                warmupSeconds = 5,
                warmupTotalSeconds = 5
            )
        }
        appendLog(LogDirection.SYS, "Started Demo Simulation Mode")
        demoSimulator.start()
    }

    fun disconnectOrExitDemo() {
        if (_state.value.connectionStatus is ConnectionStatus.Demo) {
            demoSimulator.stop()
            _state.update {
                it.copy(
                    connectionStatus = ConnectionStatus.Disconnected,
                    isWarmingUp = false,
                    sentryState = SentryState.DISARMED
                )
            }
            appendLog(LogDirection.SYS, "Stopped Demo Simulation Mode")
        } else {
            bluetoothController.disconnect()
        }
    }

    fun setMode(mode: RobotMode) {
        _state.update { current ->
            current.copy(
                mode = mode,
                sentryState = when (mode) {
                    RobotMode.SENTRY -> SentryState.CALIBRATING
                    else -> SentryState.DISARMED
                },
                triggeredSector = if (mode == RobotMode.SENTRY) current.triggeredSector else null
            )
        }
        sendWire(mode.wireCmd)
    }

    fun triggerEStop() {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    mode = RobotMode.MANUAL,
                    sentryState = SentryState.DISARMED
                )
            }
            sendWire(SerialCommands.CMD_MANUAL)
            delay(100L)
            sendWire(SerialCommands.CMD_STOP)
            _feedback.tryEmit(UiFeedbackEvent.HazardAlert)
            _feedback.tryEmit(UiFeedbackEvent.Toast("E-STOP executed (M + S)"))
        }
    }

    fun onDriveDown(logical: DriveDirection) {
        if (!_state.value.connectionStatus.isConnectedOrDemo) {
            _feedback.tryEmit(UiFeedbackEvent.Toast("Connect HC-05 or start Demo Mode first"))
            return
        }
        _feedback.tryEmit(UiFeedbackEvent.ButtonTap)
        val s = _state.value
        val mapped = SerialCommands.resolveDriveDirection(
            logical = logical,
            swapLeftRight = s.swapLeftRight,
            invertForwardBack = s.invertForwardBack
        )
        _state.update { it.copy(mode = RobotMode.MANUAL, sentryState = SentryState.DISARMED) }
        sendWire(mapped.wireCmd)
    }

    fun onDriveRelease() {
        if (_state.value.connectionStatus.isConnectedOrDemo) {
            sendWire(SerialCommands.CMD_STOP)
        }
    }

    fun onStopClick() {
        _feedback.tryEmit(UiFeedbackEvent.ButtonTap)
        sendWire(SerialCommands.CMD_STOP)
    }

    fun sendServoPeek(angle: ServoPeekAngle) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastServoSendMs < SERVO_DEBOUNCE_MS) {
            _feedback.tryEmit(UiFeedbackEvent.Toast("Servo cooling down (350 ms)…"))
            return
        }
        lastServoSendMs = now
        _feedback.tryEmit(UiFeedbackEvent.ButtonTap)
        _state.update { it.copy(lastServoAngleDeg = angle.degrees) }
        sendWire(angle.wireCmd)
    }

    fun sendHornTest() {
        _feedback.tryEmit(UiFeedbackEvent.ButtonTap)
        sendWire(SerialCommands.CMD_HORN)
    }

    fun toggleBuzzerMute(muted: Boolean) {
        _state.update { it.copy(buzzerMuted = muted) }
        sendWire(if (muted) SerialCommands.CMD_MUTE else SerialCommands.CMD_UNMUTE)
    }

    fun toggleCollisionGuard(enabled: Boolean) {
        prefs.collisionGuardEnabled = enabled
        _state.update { it.copy(collisionGuardEnabled = enabled) }
        sendWireIfActive(if (enabled) SerialCommands.CMD_GUARD_ON else SerialCommands.CMD_GUARD_OFF)
    }

    fun sendRecalibrateGas() {
        sendWire(SerialCommands.CMD_RECALIBRATE)
        _feedback.tryEmit(UiFeedbackEvent.Toast("Recalibrate baseline (K) sent"))
    }

    fun acknowledgeSentryAlert() {
        _state.update { current ->
            current.copy(
                triggeredSector = null,
                activeAlertBanner = null,
                gasStatus = if (current.gasStatus == GasStatus.INTR) GasStatus.SAFE else current.gasStatus,
                sentryState = if (current.mode == RobotMode.SENTRY) SentryState.ARMED else SentryState.DISARMED
            )
        }
    }

    fun clearAlertHistory() {
        _state.update { it.copy(alertHistory = emptyList(), triggeredSector = null) }
    }

    fun onDriveSpeedSliding(pwm: Int) {
        val clamped = pwm.coerceIn(SerialCommands.DRIVE_MIN, SerialCommands.DRIVE_MAX)
        _state.update { it.copy(driveSpeed = clamped) }
        driveSpeedJob?.cancel()
        driveSpeedJob = viewModelScope.launch {
            delay(SLIDER_DEBOUNCE_MS)
            prefs.driveSpeed = clamped
            sendWireIfActive(SerialCommands.driveSpeed(clamped))
        }
    }

    fun onDriveSpeedCommit(pwm: Int) {
        val clamped = pwm.coerceIn(SerialCommands.DRIVE_MIN, SerialCommands.DRIVE_MAX)
        driveSpeedJob?.cancel()
        _state.update { it.copy(driveSpeed = clamped) }
        prefs.driveSpeed = clamped
        sendWireIfActive(SerialCommands.driveSpeed(clamped))
    }

    fun onTurnSpeedSliding(pwm: Int) {
        val clamped = pwm.coerceIn(SerialCommands.TURN_MIN, SerialCommands.TURN_MAX)
        _state.update { it.copy(turnSpeed = clamped) }
        turnSpeedJob?.cancel()
        turnSpeedJob = viewModelScope.launch {
            delay(SLIDER_DEBOUNCE_MS)
            prefs.turnSpeed = clamped
            sendWireIfActive(SerialCommands.turnSpeed(clamped))
        }
    }

    fun onTurnSpeedCommit(pwm: Int) {
        val clamped = pwm.coerceIn(SerialCommands.TURN_MIN, SerialCommands.TURN_MAX)
        turnSpeedJob?.cancel()
        _state.update { it.copy(turnSpeed = clamped) }
        prefs.turnSpeed = clamped
        sendWireIfActive(SerialCommands.turnSpeed(clamped))
    }

    fun onStopDistanceSliding(cm: Int) {
        val clamped = cm.coerceIn(SerialCommands.STOP_CM_MIN, SerialCommands.STOP_CM_MAX)
        _state.update { it.copy(stopDistanceCm = clamped) }
        stopDistanceJob?.cancel()
        stopDistanceJob = viewModelScope.launch {
            delay(SLIDER_DEBOUNCE_MS)
            prefs.stopDistanceCm = clamped
            sendWireIfActive(SerialCommands.stopDistance(clamped))
        }
    }

    fun onStopDistanceCommit(cm: Int) {
        val clamped = cm.coerceIn(SerialCommands.STOP_CM_MIN, SerialCommands.STOP_CM_MAX)
        stopDistanceJob?.cancel()
        _state.update { it.copy(stopDistanceCm = clamped) }
        prefs.stopDistanceCm = clamped
        sendWireIfActive(SerialCommands.stopDistance(clamped))
    }

    fun applyGasThresholds(warn: Int, haz: Int): String? {
        val err = SerialCommands.validateGasThresholds(warn, haz)
        if (err != null) return err
        prefs.warnDelta = warn
        prefs.hazDelta = haz
        _state.update { it.copy(warnDelta = warn, hazDelta = haz) }
        val payload = SerialCommands.gasThresholds(warn, haz)
        if (_state.value.connectionStatus.isConnectedOrDemo) {
            sendWire(payload)
            _feedback.tryEmit(UiFeedbackEvent.Toast("Applied gas thresholds T$warn,$haz"))
        } else {
            _feedback.tryEmit(UiFeedbackEvent.Toast("Saved locally (connect to sync T$warn,$haz)"))
        }
        return null
    }

    fun updateAutoReconnect(enabled: Boolean) {
        prefs.autoReconnect = enabled
        bluetoothController.autoReconnectEnabled = enabled
        _state.update { it.copy(autoReconnect = enabled) }
    }

    fun updateSwapLeftRight(enabled: Boolean) {
        prefs.swapLeftRight = enabled
        _state.update { it.copy(swapLeftRight = enabled) }
    }

    fun updateInvertForwardBack(enabled: Boolean) {
        prefs.invertForwardBack = enabled
        _state.update { it.copy(invertForwardBack = enabled) }
    }

    fun updateAlarmSound(enabled: Boolean) {
        prefs.alarmSoundEnabled = enabled
        _state.update { it.copy(alarmSoundEnabled = enabled) }
    }

    fun updateVibration(enabled: Boolean) {
        prefs.vibrationEnabled = enabled
        _state.update { it.copy(vibrationEnabled = enabled) }
    }

    fun setLogFilter(filter: LogFilter) {
        _state.update { it.copy(logFilter = filter) }
    }

    fun toggleAutoScrollLogs() {
        _state.update { it.copy(autoScrollLogs = !it.autoScrollLogs) }
    }

    fun clearLogs() {
        synchronized(sessionLock) {
            telemetrySession.clear()
        }
        _state.update { it.copy(logEntries = emptyList(), sessionSampleCount = 0) }
    }

    fun sendRawCommand(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val first = trimmed.first().uppercaseChar()
        val payload = if (first in charArrayOf('V', 'G', 'P', 'T') && !trimmed.endsWith("\n")) {
            "$trimmed\n"
        } else {
            trimmed
        }
        sendWire(payload)
    }

    fun buildSessionCsv(): String {
        val snapshot = synchronized(sessionLock) { telemetrySession.toList() }
        return CsvExporter.toCsv(snapshot)
    }

    private fun sendWire(cmd: String) {
        when (_state.value.connectionStatus) {
            is ConnectionStatus.Demo -> {
                appendLog(LogDirection.TX, cmd.replace("\n", "\\n").replace("\r", ""))
                demoSimulator.handleCommand(cmd)
            }
            is ConnectionStatus.Connected -> {
                bluetoothController.send(cmd)
            }
            else -> {
                _feedback.tryEmit(UiFeedbackEvent.Toast("Not connected to robot"))
            }
        }
    }

    private fun sendWireIfActive(cmd: String) {
        when (_state.value.connectionStatus) {
            is ConnectionStatus.Demo -> {
                appendLog(LogDirection.TX, cmd.replace("\n", "\\n").replace("\r", ""))
                demoSimulator.handleCommand(cmd)
            }
            is ConnectionStatus.Connected -> {
                bluetoothController.send(cmd)
            }
            else -> Unit
        }
    }

    private fun processIncomingLine(line: String) {
        val parsed = TelemetryParser.parse(line)
        val ts = timeFormat.format(Date())
        val shortTs = shortTimeFormat.format(Date())

        val direction = when (parsed) {
            is ParsedLine.Ack -> LogDirection.ACK
            is ParsedLine.Alert -> if (parsed is ParsedLine.Alert.AirSafe) LogDirection.RX else LogDirection.ALERT
            else -> LogDirection.RX
        }
        appendLog(direction, line)

        when (parsed) {
            is ParsedLine.Telemetry -> {
                val prev = _state.value
                val newHistory = (prev.gasHistory + GasSample(parsed.gf, parsed.gr)).takeLast(60)
                val actUpper = parsed.action.uppercase()
                val servoAngle = when {
                    actUpper.contains("LKL") -> 150
                    actUpper.contains("LKC") -> 90
                    actUpper.contains("LKR") -> 30
                    else -> prev.lastServoAngleDeg
                }

                // Animate active sweep sector indicator cleanly while in Sentry sweep
                var sweepFront = prev.activeSweepIsFront
                var sweepAngle = prev.activeSweepAngleDeg
                if (parsed.mode == RobotMode.SENTRY && actUpper.contains("SWEEP")) {
                    val sectors = arrayOf(
                        true to 30, true to 90, true to 150,
                        false to 30, false to 90, false to 150
                    )
                    val pair = sectors[sweepStepIndex % sectors.size]
                    sweepStepIndex++
                    sweepFront = pair.first
                    sweepAngle = pair.second
                }

                val nextSentryState = when {
                    parsed.mode != RobotMode.SENTRY -> SentryState.DISARMED
                    actUpper.contains("SMAP") -> SentryState.CALIBRATING
                    parsed.status == GasStatus.INTR -> SentryState.INTRUDER
                    prev.sentryState == SentryState.INTRUDER -> SentryState.INTRUDER
                    else -> SentryState.ARMED
                }

                val rearStop = SerialCommands.rearStopCm(prev.stopDistanceCm)
                val frontBlocked = prev.collisionGuardEnabled && parsed.dfCm <= prev.stopDistanceCm
                val rearBlocked = prev.collisionGuardEnabled && parsed.drCm <= rearStop

                synchronized(sessionLock) {
                    if (telemetrySession.size >= MAX_SESSION_POINTS) {
                        telemetrySession.removeAt(0)
                    }
                    telemetrySession.add(
                        TelemetryPoint(
                            timestampText = ts,
                            mode = parsed.mode.shortCode,
                            status = parsed.status,
                            gf = parsed.gf,
                            deltaF = parsed.deltaF,
                            bf = parsed.bf,
                            gr = parsed.gr,
                            deltaR = parsed.deltaR,
                            br = parsed.br,
                            dfCm = parsed.dfCm,
                            drCm = parsed.drCm,
                            speed = parsed.speed,
                            action = parsed.action,
                            gpsLat = parsed.gps?.latitude,
                            gpsLon = parsed.gps?.longitude,
                            gpsSats = parsed.gps?.sats
                        )
                    )
                }

                val enteredCritical = parsed.status.isCritical && !prev.gasStatus.isCritical
                val nextBanner = when {
                    parsed.status == GasStatus.SAFE -> null
                    else -> prev.activeAlertBanner
                }

                _state.update { current ->
                    current.copy(
                        isWarmingUp = false,
                        mode = parsed.mode,
                        gasStatus = parsed.status,
                        activeAlertBanner = nextBanner,
                        gf = parsed.gf,
                        deltaF = parsed.deltaF,
                        bf = parsed.bf,
                        gr = parsed.gr,
                        deltaR = parsed.deltaR,
                        br = parsed.br,
                        dfCm = parsed.dfCm,
                        drCm = parsed.drCm,
                        speedPwm = parsed.speed,
                        action = parsed.action,
                        peakGf = maxOf(current.peakGf ?: parsed.gf, parsed.gf),
                        peakGr = maxOf(current.peakGr ?: parsed.gr, parsed.gr),
                        gasHistory = newHistory,
                        lastServoAngleDeg = servoAngle,
                        gpsReading = parsed.gps ?: current.gpsReading,
                        sentryState = nextSentryState,
                        activeSweepIsFront = sweepFront,
                        activeSweepAngleDeg = sweepAngle,
                        isFrontBlocked = frontBlocked,
                        isRearBlocked = rearBlocked,
                        sessionSampleCount = synchronized(sessionLock) { telemetrySession.size }
                    )
                }

                if (enteredCritical) {
                    _feedback.tryEmit(UiFeedbackEvent.HazardAlert)
                }
            }

            is ParsedLine.Warmup -> {
                _state.update { current ->
                    current.copy(
                        isWarmingUp = true,
                        warmupSeconds = parsed.secondsRemaining,
                        warmupTotalSeconds = maxOf(current.warmupTotalSeconds, parsed.secondsRemaining),
                        warmupGf = parsed.gf,
                        warmupGr = parsed.gr
                    )
                }
            }

            is ParsedLine.Ready -> {
                _state.update { current ->
                    current.copy(
                        isWarmingUp = false,
                        bf = parsed.bf,
                        br = parsed.br
                    )
                }
                _feedback.tryEmit(UiFeedbackEvent.Toast("Ready • BF:${parsed.bf} BR:${parsed.br}"))
            }

            is ParsedLine.ModeSync -> {
                _state.update { current ->
                    current.copy(
                        mode = parsed.mode,
                        sentryState = when (parsed.mode) {
                            RobotMode.SENTRY -> SentryState.CALIBRATING
                            else -> SentryState.DISARMED
                        }
                    )
                }
            }

            is ParsedLine.Alert -> handleAlertLine(parsed, shortTs)

            is ParsedLine.Ack -> {
                val upper = parsed.message.uppercase()
                _state.update { current ->
                    current.copy(
                        buzzerMuted = when {
                            upper.contains("UNMUTE") -> false
                            upper.contains("MUTE") -> true
                            else -> current.buzzerMuted
                        },
                        collisionGuardEnabled = when {
                            upper.contains("GUARD ON") -> true
                            upper.contains("GUARD OFF") -> false
                            else -> current.collisionGuardEnabled
                        },
                        sentryState = if (upper.contains("SENTRY ARMED")) {
                            SentryState.ARMED
                        } else {
                            current.sentryState
                        }
                    )
                }
                _feedback.tryEmit(UiFeedbackEvent.Toast("ACK: ${parsed.message}"))
            }

            is ParsedLine.Unknown -> Unit
        }
    }

    private fun handleAlertLine(alert: ParsedLine.Alert, shortTs: String) {
        when (alert) {
            is ParsedLine.Alert.AirSafe -> {
                _state.update { it.copy(gasStatus = GasStatus.SAFE, activeAlertBanner = null) }
            }
            is ParsedLine.Alert.WarnGas -> {
                addAlertHistory(shortTs, AlertKind.WARN_GAS, "WARN GAS", alert.message)
                _state.update { it.copy(gasStatus = GasStatus.WARN, activeAlertBanner = alert.message) }
            }
            is ParsedLine.Alert.HazFront -> {
                addAlertHistory(shortTs, AlertKind.SMOKE_FRONT, "HAZ! FRONT GAS", alert.message, isFront = true)
                _state.update { it.copy(gasStatus = GasStatus.HAZF, activeAlertBanner = alert.message) }
                _feedback.tryEmit(UiFeedbackEvent.HazardAlert)
            }
            is ParsedLine.Alert.HazRear -> {
                addAlertHistory(shortTs, AlertKind.SMOKE_REAR, "HAZ! REAR GAS", alert.message, isFront = false)
                _state.update { it.copy(gasStatus = GasStatus.HAZR, activeAlertBanner = alert.message) }
                _feedback.tryEmit(UiFeedbackEvent.HazardAlert)
            }
            is ParsedLine.Alert.HazBoth -> {
                addAlertHistory(shortTs, AlertKind.SMOKE_BOTH, "HAZ! FRONT+REAR GAS", alert.message)
                _state.update { it.copy(gasStatus = GasStatus.HAZB, activeAlertBanner = alert.message) }
                _feedback.tryEmit(UiFeedbackEvent.HazardAlert)
            }
            is ParsedLine.Alert.FrontBlocked -> {
                addAlertHistory(shortTs, AlertKind.BLOCKED_FRONT, "FRONT BLOCKED", alert.message, isFront = true)
                _state.update { it.copy(isFrontBlocked = true, activeAlertBanner = "FRONT BLOCKED") }
                _feedback.tryEmit(UiFeedbackEvent.CollisionBlocked)
            }
            is ParsedLine.Alert.RearBlocked -> {
                addAlertHistory(shortTs, AlertKind.BLOCKED_REAR, "REAR BLOCKED", alert.message, isFront = false)
                _state.update { it.copy(isRearBlocked = true, activeAlertBanner = "REAR BLOCKED") }
                _feedback.tryEmit(UiFeedbackEvent.CollisionBlocked)
            }
            is ParsedLine.Alert.SentryIntruder -> {
                val side = if (alert.isFront) "FRONT" else "REAR"
                addAlertHistory(
                    shortTs = shortTs,
                    kind = AlertKind.INTRUDER,
                    title = "INTRUDER ($side ${alert.angleDeg}°)",
                    detail = "${alert.distanceCm} cm detected",
                    isFront = alert.isFront,
                    angleDeg = alert.angleDeg,
                    distanceCm = alert.distanceCm
                )
                _state.update {
                    it.copy(
                        gasStatus = GasStatus.INTR,
                        sentryState = SentryState.INTRUDER,
                        activeSweepIsFront = alert.isFront,
                        activeSweepAngleDeg = alert.angleDeg,
                        triggeredSector = SentrySectorTrigger(
                            isFront = alert.isFront,
                            angleDeg = alert.angleDeg,
                            distanceCm = alert.distanceCm,
                            timestampText = shortTs
                        ),
                        activeAlertBanner = "SENTRY $side ${alert.angleDeg}° (${alert.distanceCm} cm)"
                    )
                }
                _feedback.tryEmit(UiFeedbackEvent.HazardAlert)
            }
            is ParsedLine.Alert.Generic -> {
                _state.update { it.copy(gasStatus = alert.level, activeAlertBanner = alert.message) }
                if (alert.level.isCritical) {
                    _feedback.tryEmit(UiFeedbackEvent.HazardAlert)
                }
            }
        }
    }

    private fun addAlertHistory(
        shortTs: String,
        kind: AlertKind,
        title: String,
        detail: String,
        isFront: Boolean? = null,
        angleDeg: Int? = null,
        distanceCm: Int? = null
    ) {
        val item = AlertEvent(
            id = idGenerator.getAndIncrement(),
            timestampText = shortTs,
            kind = kind,
            title = title,
            detail = detail,
            isFront = isFront,
            angleDeg = angleDeg,
            distanceCm = distanceCm
        )
        _state.update { current ->
            current.copy(alertHistory = (listOf(item) + current.alertHistory).take(100))
        }
    }

    private fun appendLog(direction: LogDirection, text: String) {
        val entry = LogEntry(
            id = idGenerator.getAndIncrement(),
            timestampText = timeFormat.format(Date()),
            direction = direction,
            text = text
        )
        _state.update { current ->
            current.copy(logEntries = (current.logEntries + entry).takeLast(MAX_LOG_ENTRIES))
        }
    }

    override fun onCleared() {
        demoSimulator.release()
        bluetoothController.release()
        super.onCleared()
    }

    companion object {
        private const val MAX_LOG_ENTRIES = 300
        private const val MAX_SESSION_POINTS = 10000
        private const val SLIDER_DEBOUNCE_MS = 120L
        private const val SERVO_DEBOUNCE_MS = 350L
    }
}
