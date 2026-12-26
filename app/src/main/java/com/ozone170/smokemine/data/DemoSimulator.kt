package com.ozone170.smokemine.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

class DemoSimulator(
    private val onLineEmitted: (String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var simJob: Job? = null

    @Volatile
    private var mode = RobotMode.AUTO

    @Volatile
    private var driveSpeed = 175

    @Volatile
    private var turnSpeed = 190

    @Volatile
    private var stopCm = 35

    @Volatile
    private var warnDelta = 70

    @Volatile
    private var hazDelta = 140

    @Volatile
    private var guardEnabled = true

    @Volatile
    private var muted = false

    @Volatile
    private var manualAction = "STOP"

    @Volatile
    private var baseF = 240

    @Volatile
    private var baseR = 236

    @Volatile
    private var tick = 0

    @Volatile
    private var sentryTick = 0

    fun start() {
        stop()
        tick = 0
        sentryTick = 0
        mode = RobotMode.AUTO
        manualAction = "STOP"

        simJob = scope.launch {
            // 5-second warm-up sequence matching v5.1 boot
            for (sec in 5 downTo 1) {
                if (!isActive) return@launch
                onLineEmitted("WARMUP ${sec}s | GF:${252 + sec * 3} GR:${246 + sec * 2}")
                delay(700L)
            }
            onLineEmitted("READY | BF:$baseF BR:$baseR")
            onLineEmitted("MODE: AUTO SCOUT")

            while (isActive) {
                emitTick()
                tick++
                delay(500L)
            }
        }
    }

    fun stop() {
        simJob?.cancel()
        simJob = null
    }

    fun handleCommand(rawCmd: String) {
        val cmd = rawCmd.trim()
        if (cmd.isEmpty()) return

        when {
            cmd == SerialCommands.CMD_AUTO -> {
                mode = RobotMode.AUTO
                onLineEmitted("MODE: AUTO SCOUT")
            }
            cmd == SerialCommands.CMD_MANUAL -> {
                mode = RobotMode.MANUAL
                manualAction = "STOP"
                onLineEmitted("MODE: MANUAL")
            }
            cmd == SerialCommands.CMD_SENTRY -> {
                mode = RobotMode.SENTRY
                sentryTick = 0
                onLineEmitted("MODE: SENTRY")
                onLineEmitted("[SNTY] SAFE | GF:$baseF (+0) | GR:$baseR (+0) | BF:$baseF | BR:$baseR | DF:160cm | DR:195cm | SPD:$driveSpeed | ACT:SMAP")
                onLineEmitted("ACK: SENTRY ARMED")
            }
            cmd == SerialCommands.CMD_FORWARD -> {
                mode = RobotMode.MANUAL
                manualAction = "MAN FWD"
            }
            cmd == SerialCommands.CMD_BACKWARD -> {
                mode = RobotMode.MANUAL
                manualAction = "MAN BACK"
            }
            cmd == SerialCommands.CMD_LEFT -> {
                mode = RobotMode.MANUAL
                manualAction = "MAN LEFT"
            }
            cmd == SerialCommands.CMD_RIGHT -> {
                mode = RobotMode.MANUAL
                manualAction = "MAN RIGHT"
            }
            cmd == SerialCommands.CMD_STOP -> {
                manualAction = "STOP"
            }
            cmd == SerialCommands.CMD_SERVO_LEFT -> {
                onLineEmitted("ACK: SERVO L")
            }
            cmd == SerialCommands.CMD_SERVO_CENTER -> {
                onLineEmitted("ACK: SERVO C")
            }
            cmd == SerialCommands.CMD_SERVO_RIGHT -> {
                onLineEmitted("ACK: SERVO R")
            }
            cmd == SerialCommands.CMD_HORN -> {
                onLineEmitted("ACK: HORN")
            }
            cmd == SerialCommands.CMD_MUTE -> {
                muted = true
                onLineEmitted("ACK: MUTE")
            }
            cmd == SerialCommands.CMD_UNMUTE -> {
                muted = false
                onLineEmitted("ACK: UNMUTE")
            }
            cmd == SerialCommands.CMD_GUARD_ON -> {
                guardEnabled = true
                onLineEmitted("ACK: GUARD ON")
            }
            cmd == SerialCommands.CMD_GUARD_OFF -> {
                guardEnabled = false
                onLineEmitted("ACK: GUARD OFF")
            }
            cmd == SerialCommands.CMD_RECALIBRATE -> {
                baseF = 242
                baseR = 237
                onLineEmitted("READY | BF:$baseF BR:$baseR")
            }
            cmd.startsWith("V") -> {
                cmd.drop(1).toIntOrNull()?.let { v ->
                    driveSpeed = v.coerceIn(100, 255)
                    onLineEmitted("ACK: DRV SPD=$driveSpeed")
                }
            }
            cmd.startsWith("G") -> {
                cmd.drop(1).toIntOrNull()?.let { v ->
                    turnSpeed = v.coerceIn(120, 255)
                    onLineEmitted("ACK: TURN SPD=$turnSpeed")
                }
            }
            cmd.startsWith("P") -> {
                cmd.drop(1).toIntOrNull()?.let { v ->
                    stopCm = v.coerceIn(15, 400)
                    onLineEmitted("ACK: STOP CM=$stopCm")
                }
            }
            cmd.startsWith("T") -> {
                val parts = cmd.drop(1).split(',')
                if (parts.size == 2) {
                    val w = parts[0].toIntOrNull()
                    val h = parts[1].toIntOrNull()
                    if (w != null && h != null) {
                        warnDelta = w
                        hazDelta = h
                        onLineEmitted("ACK: THR $warnDelta,$hazDelta")
                    }
                }
            }
        }
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun emitTick() {
        val phase = tick % 40

        // Simulate periodic gas plumes on Front or Rear MQ-135
        val deltaF = when (phase) {
            in 12..15 -> warnDelta + 12
            in 16..19 -> hazDelta + 28
            in 28..30 -> hazDelta + 18
            else -> (5 + 6 * sin(tick * 0.35)).roundToInt()
        }
        val deltaR = when (phase) {
            in 20..23 -> warnDelta + 8
            in 24..30 -> hazDelta + 22
            else -> (3 + 4 * sin(tick * 0.28 + 1.1)).roundToInt()
        }

        val gf = baseF + deltaF
        val gr = baseR + deltaR

        val dfCm = when {
            phase in 8..10 -> (stopCm - 6).coerceAtLeast(14)
            else -> (145 + 95 * sin(tick * 0.22)).roundToInt().coerceIn(18, 390)
        }
        val drCm = (220 + 130 * sin(tick * 0.17 + 2.0)).roundToInt().coerceIn(22, 395)

        var status = when {
            deltaF >= hazDelta && deltaR >= hazDelta -> GasStatus.HAZB
            deltaF >= hazDelta -> GasStatus.HAZF
            deltaR >= hazDelta -> GasStatus.HAZR
            deltaF >= warnDelta || deltaR >= warnDelta -> GasStatus.WARN
            else -> GasStatus.SAFE
        }

        var action = when (mode) {
            RobotMode.AUTO -> when {
                dfCm <= stopCm -> "BACK+180"
                phase % 9 == 0 -> "LKL"
                phase % 9 == 4 -> "LKR"
                else -> "FWD"
            }
            RobotMode.MANUAL -> manualAction
            RobotMode.SENTRY -> "SENTRY SWEEP"
        }

        if (mode == RobotMode.SENTRY) {
            sentryTick++
            if (sentryTick % 12 == 6) {
                status = GasStatus.INTR
                action = "SENTRY ALERT"
                val frontHit = (sentryTick / 12) % 2 == 0
                val angles = intArrayOf(30, 90, 150)
                val angle = angles[(sentryTick / 6) % angles.size]
                val dist = if (frontHit) 44 else 39
                onLineEmitted("ALERT: SENTRY ${if (frontHit) "FRONT" else "REAR"} ${angle}deg ${dist}cm")
            }
        }

        if (phase == 12) onLineEmitted("ALERT: WARN GAS")
        if (phase == 16) onLineEmitted("ALERT: HAZ! FRONT GAS")
        if (phase == 28) onLineEmitted("ALERT: HAZ! FRONT+REAR GAS")
        if (phase == 32) onLineEmitted("ALERT: AIR SAFE")
        if (mode == RobotMode.MANUAL && manualAction == "MAN FWD" && guardEnabled && dfCm <= stopCm) {
            manualAction = "STOP"
            action = "STOP"
            onLineEmitted("ALERT: FRONT BLOCKED")
        }

        val deltaFStr = if (deltaF >= 0) "+$deltaF" else "$deltaF"
        val deltaRStr = if (deltaR >= 0) "+$deltaR" else "$deltaR"
        val line = "[${mode.shortCode}] ${status.name} | GF:$gf ($deltaFStr) | GR:$gr ($deltaRStr) | " +
            "BF:$baseF | BR:$baseR | DF:${dfCm}cm | DR:${drCm}cm | SPD:$driveSpeed | ACT:$action"
        onLineEmitted(line)
    }
}
