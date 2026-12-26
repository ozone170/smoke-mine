package com.ozone170.smokemine.data

import java.util.UUID

enum class AppTab(val label: String) {
    DRIVE("Drive"),
    SENSORS("Sensors"),
    SENTRY("Sentry"),
    TUNE("Tune"),
    LOGS("Logs")
}

enum class RobotMode(val shortCode: String, val wireCmd: String, val label: String) {
    AUTO("AUTO", SerialCommands.CMD_AUTO, "AUTO"),
    MANUAL("MAN", SerialCommands.CMD_MANUAL, "MANUAL"),
    SENTRY("SNTY", SerialCommands.CMD_SENTRY, "SENTRY");

    companion object {
        fun fromToken(token: String): RobotMode {
            val upper = token.trim().uppercase()
            return when {
                upper.startsWith("SNTY") || upper.contains("SENTRY") -> SENTRY
                upper.startsWith("MAN") -> MANUAL
                else -> AUTO
            }
        }
    }
}

enum class GasStatus {
    SAFE,
    WARN,
    HAZF,
    HAZR,
    HAZB,
    INTR;

    val isGasHazard: Boolean
        get() = this == HAZF || this == HAZR || this == HAZB

    val isCritical: Boolean
        get() = isGasHazard || this == INTR

    companion object {
        fun fromToken(token: String): GasStatus {
            return when (token.trim().uppercase()) {
                "WARN" -> WARN
                "HAZF" -> HAZF
                "HAZR" -> HAZR
                "HAZB" -> HAZB
                "INTR" -> INTR
                else -> SAFE
            }
        }
    }
}

sealed class ConnectionStatus {
    data object Disconnected : ConnectionStatus()
    data class Connecting(val deviceName: String) : ConnectionStatus()
    data class Connected(val deviceName: String, val deviceAddress: String) : ConnectionStatus()
    data class Reconnecting(val deviceName: String, val attempt: Int, val maxAttempts: Int) : ConnectionStatus()
    data object Demo : ConnectionStatus()

    val isConnectedOrDemo: Boolean
        get() = this is Connected || this is Demo

    val isPhysicalConnected: Boolean
        get() = this is Connected
}

enum class DriveDirection(val wireCmd: String) {
    FORWARD(SerialCommands.CMD_FORWARD),
    BACKWARD(SerialCommands.CMD_BACKWARD),
    LEFT(SerialCommands.CMD_LEFT),
    RIGHT(SerialCommands.CMD_RIGHT),
    STOP(SerialCommands.CMD_STOP)
}

enum class ServoPeekAngle(val degrees: Int, val wireCmd: String, val label: String) {
    LEFT_150(150, SerialCommands.CMD_SERVO_LEFT, "◀ L (Q)"),
    CENTER_90(90, SerialCommands.CMD_SERVO_CENTER, "▲ C (C)"),
    RIGHT_30(30, SerialCommands.CMD_SERVO_RIGHT, "R ▶ (E)")
}

enum class LogDirection {
    TX,
    RX,
    ACK,
    ALERT,
    SYS
}

enum class LogFilter(val label: String) {
    ALL("ALL"),
    ALERTS("ALERTS"),
    RX("RX"),
    TX("TX")
}

enum class SentryState(val label: String) {
    DISARMED("DISARMED"),
    CALIBRATING("CALIBRATING 6 SECTORS (SMAP)"),
    ARMED("ARMED & SWEEPING"),
    INTRUDER("INTRUDER DETECTED!")
}

enum class AlertKind {
    INTRUDER,
    SMOKE_FRONT,
    SMOKE_REAR,
    SMOKE_BOTH,
    WARN_GAS,
    BLOCKED_FRONT,
    BLOCKED_REAR
}

data class PairedDevice(
    val name: String,
    val address: String,
    val isHcModule: Boolean
)

data class GasSample(
    val gf: Int,
    val gr: Int
)

data class GpsReading(
    val latitude: Double,
    val longitude: Double,
    val sats: Int?
)

data class TelemetryPoint(
    val timestampText: String,
    val mode: String,
    val status: GasStatus,
    val gf: Int,
    val deltaF: Int,
    val bf: Int,
    val gr: Int,
    val deltaR: Int,
    val br: Int,
    val dfCm: Int,
    val drCm: Int,
    val speed: Int,
    val action: String,
    val gpsLat: Double? = null,
    val gpsLon: Double? = null,
    val gpsSats: Int? = null
)

data class AlertEvent(
    val id: Long,
    val timestampText: String,
    val kind: AlertKind,
    val title: String,
    val detail: String,
    val isFront: Boolean? = null,
    val angleDeg: Int? = null,
    val distanceCm: Int? = null
)

data class SentrySectorTrigger(
    val isFront: Boolean,
    val angleDeg: Int,
    val distanceCm: Int,
    val timestampText: String
)

data class LogEntry(
    val id: Long,
    val timestampText: String,
    val direction: LogDirection,
    val text: String
)

data class RobotState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.Disconnected,
    val showConnectSheet: Boolean = false,
    val errorMessage: String? = null,
    val statusToast: String? = null,
    val mode: RobotMode = RobotMode.AUTO,
    val gasStatus: GasStatus = GasStatus.SAFE,
    val activeAlertBanner: String? = null,
    val isWarmingUp: Boolean = false,
    val warmupSeconds: Int = 0,
    val warmupTotalSeconds: Int = 5,
    val warmupGf: Int? = null,
    val warmupGr: Int? = null,

    val gf: Int? = null,
    val deltaF: Int? = null,
    val bf: Int? = null,
    val gr: Int? = null,
    val deltaR: Int? = null,
    val br: Int? = null,
    val dfCm: Int? = null,
    val drCm: Int? = null,
    val speedPwm: Int? = null,
    val action: String = "--",
    val peakGf: Int? = null,
    val peakGr: Int? = null,
    val gasHistory: List<GasSample> = emptyList(),
    val lastServoAngleDeg: Int = 90,
    val gpsReading: GpsReading? = null,

    val sentryState: SentryState = SentryState.DISARMED,
    val activeSweepIsFront: Boolean = true,
    val activeSweepAngleDeg: Int = 90,
    val triggeredSector: SentrySectorTrigger? = null,
    val alertHistory: List<AlertEvent> = emptyList(),

    val isFrontBlocked: Boolean = false,
    val isRearBlocked: Boolean = false,

    val driveSpeed: Int = PreferencesRepository.DEFAULT_DRIVE_SPEED,
    val turnSpeed: Int = PreferencesRepository.DEFAULT_TURN_SPEED,
    val stopDistanceCm: Int = PreferencesRepository.DEFAULT_STOP_CM,
    val collisionGuardEnabled: Boolean = true,
    val buzzerMuted: Boolean = false,
    val warnDelta: Int = PreferencesRepository.DEFAULT_WARN_DELTA,
    val hazDelta: Int = PreferencesRepository.DEFAULT_HAZ_DELTA,
    val swapLeftRight: Boolean = false,
    val invertForwardBack: Boolean = false,
    val autoReconnect: Boolean = true,
    val alarmSoundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,

    val pairedDevices: List<PairedDevice> = emptyList(),
    val lastDeviceAddress: String? = null,
    val logEntries: List<LogEntry> = emptyList(),
    val logFilter: LogFilter = LogFilter.ALL,
    val autoScrollLogs: Boolean = true,
    val sessionSampleCount: Int = 0
)

object SerialCommands {
    val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    const val BAUD_RATE = 9600

    const val CMD_AUTO = "A"
    const val CMD_MANUAL = "M"
    const val CMD_SENTRY = "H"
    const val CMD_FORWARD = "F"
    const val CMD_BACKWARD = "B"
    const val CMD_LEFT = "L"
    const val CMD_RIGHT = "R"
    const val CMD_STOP = "S"
    const val CMD_SERVO_LEFT = "Q"
    const val CMD_SERVO_CENTER = "C"
    const val CMD_SERVO_RIGHT = "E"
    const val CMD_HORN = "Z"
    const val CMD_MUTE = "U"
    const val CMD_UNMUTE = "Y"
    const val CMD_GUARD_ON = "W"
    const val CMD_GUARD_OFF = "X"
    const val CMD_RECALIBRATE = "K"

    const val DRIVE_MIN = 100
    const val DRIVE_MAX = 255
    const val TURN_MIN = 120
    const val TURN_MAX = 255
    const val STOP_CM_MIN = 15
    const val STOP_CM_MAX = 400
    const val WARN_DELTA_MIN = 20
    const val WARN_DELTA_MAX = 584
    const val HAZ_DELTA_MIN = 36
    const val HAZ_DELTA_MAX = 600

    const val PRESET_SLOW = 135
    const val PRESET_PATROL = 175
    const val PRESET_FAST = 225

    fun driveSpeed(pwm: Int): String = "V${pwm.coerceIn(DRIVE_MIN, DRIVE_MAX)}\n"
    fun turnSpeed(pwm: Int): String = "G${pwm.coerceIn(TURN_MIN, TURN_MAX)}\n"
    fun stopDistance(cm: Int): String = "P${cm.coerceIn(STOP_CM_MIN, STOP_CM_MAX)}\n"

    fun validateGasThresholds(warn: Int, haz: Int): String? {
        return when {
            warn < WARN_DELTA_MIN || warn > WARN_DELTA_MAX ->
                "Warn Delta must be between $WARN_DELTA_MIN and $WARN_DELTA_MAX"
            haz > HAZ_DELTA_MAX ->
                "Hazard Delta cannot exceed $HAZ_DELTA_MAX"
            haz <= warn + 15 ->
                "Hazard Delta must be greater than Warn + 15 (min ${warn + 16})"
            else -> null
        }
    }

    fun gasThresholds(warn: Int, haz: Int): String {
        val safeWarn = warn.coerceIn(WARN_DELTA_MIN, WARN_DELTA_MAX)
        val safeHaz = haz.coerceIn(safeWarn + 16, HAZ_DELTA_MAX)
        return "T$safeWarn,$safeHaz\n"
    }

    fun rearStopCm(stopCm: Int): Int = maxOf(15, stopCm - 5)

    fun cautionCm(stopCm: Int): Int = minOf(400, maxOf(80, stopCm + 55))

    fun resolveDriveDirection(
        logical: DriveDirection,
        swapLeftRight: Boolean,
        invertForwardBack: Boolean
    ): DriveDirection {
        return when (logical) {
            DriveDirection.FORWARD -> if (invertForwardBack) DriveDirection.BACKWARD else DriveDirection.FORWARD
            DriveDirection.BACKWARD -> if (invertForwardBack) DriveDirection.FORWARD else DriveDirection.BACKWARD
            DriveDirection.LEFT -> if (swapLeftRight) DriveDirection.RIGHT else DriveDirection.LEFT
            DriveDirection.RIGHT -> if (swapLeftRight) DriveDirection.LEFT else DriveDirection.RIGHT
            DriveDirection.STOP -> DriveDirection.STOP
        }
    }
}

object CsvExporter {
    private const val HEADER = "timestamp,mode,status,gf,delta_f,bf,gr,delta_r,br,df_cm,dr_cm,speed,action"

    fun toCsv(points: List<TelemetryPoint>): String {
        val sb = StringBuilder(points.size * 64 + HEADER.length + 1)
        sb.append(HEADER).append('\n')
        for (p in points) {
            sb.append(escape(p.timestampText)).append(',')
                .append(escape(p.mode)).append(',')
                .append(p.status.name).append(',')
                .append(p.gf).append(',')
                .append(p.deltaF).append(',')
                .append(p.bf).append(',')
                .append(p.gr).append(',')
                .append(p.deltaR).append(',')
                .append(p.br).append(',')
                .append(p.dfCm).append(',')
                .append(p.drCm).append(',')
                .append(p.speed).append(',')
                .append(escape(p.action))
                .append('\n')
        }
        return sb.toString()
    }

    private fun escape(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
