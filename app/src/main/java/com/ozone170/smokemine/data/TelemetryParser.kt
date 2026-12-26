package com.ozone170.smokemine.data

sealed class ParsedLine {
    data class Telemetry(
        val mode: RobotMode,
        val status: GasStatus,
        val gf: Int,
        val deltaF: Int,
        val gr: Int,
        val deltaR: Int,
        val bf: Int,
        val br: Int,
        val dfCm: Int,
        val drCm: Int,
        val speed: Int,
        val action: String,
        val gps: GpsReading? = null,
        val raw: String
    ) : ParsedLine()

    data class Warmup(
        val secondsRemaining: Int,
        val gf: Int,
        val gr: Int,
        val raw: String
    ) : ParsedLine()

    data class Ready(
        val bf: Int,
        val br: Int,
        val raw: String
    ) : ParsedLine()

    data class ModeSync(
        val mode: RobotMode,
        val label: String,
        val raw: String
    ) : ParsedLine()

    sealed class Alert(val raw: String, val message: String) : ParsedLine() {
        class HazBoth(raw: String, message: String) : Alert(raw, message)
        class HazFront(raw: String, message: String) : Alert(raw, message)
        class HazRear(raw: String, message: String) : Alert(raw, message)
        class WarnGas(raw: String, message: String) : Alert(raw, message)
        class AirSafe(raw: String, message: String) : Alert(raw, message)
        class FrontBlocked(raw: String, message: String) : Alert(raw, message)
        class RearBlocked(raw: String, message: String) : Alert(raw, message)
        class SentryIntruder(
            val isFront: Boolean,
            val angleDeg: Int,
            val distanceCm: Int,
            raw: String,
            message: String
        ) : Alert(raw, message)
        class Generic(val level: GasStatus, raw: String, message: String) : Alert(raw, message)
    }

    data class Ack(
        val message: String,
        val raw: String
    ) : ParsedLine()

    data class Unknown(val raw: String) : ParsedLine()
}

object TelemetryParser {
    // Matches v5.1 telemetry lines plus optional trailing GPS:<lat>,<lon> | SATS:<n>
    private val TELEMETRY_REGEX = Regex(
        """^\[(AUTO|SNTY|MAN)]\s+(SAFE|WARN|HAZF|HAZR|HAZB|INTR)\s*\|\s*GF:(-?\d+)\s*\(([+-]?\d+)\)\s*\|\s*GR:(-?\d+)\s*\(([+-]?\d+)\)\s*\|\s*BF:(-?\d+)\s*\|\s*BR:(-?\d+)\s*\|\s*DF:(-?\d+)\s*cm\s*\|\s*DR:(-?\d+)\s*cm\s*\|\s*SPD:(\d+)\s*\|\s*ACT:(.+?)(?:\s*\|\s*GPS:([-+]?\d+(?:\.\d+)?)\s*,\s*([-+]?\d+(?:\.\d+)?)(?:\s*\|\s*SATS:(\d+))?)?\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val WARMUP_REGEX = Regex(
        """^WARMUP\s+(\d+)\s*s\s*\|\s*GF:(-?\d+)\s+GR:(-?\d+).*$""",
        RegexOption.IGNORE_CASE
    )

    private val READY_REGEX = Regex(
        """^READY\s*\|\s*BF:(-?\d+)\s+BR:(-?\d+).*$""",
        RegexOption.IGNORE_CASE
    )

    private val MODE_REGEX = Regex("""^MODE:\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val ACK_REGEX = Regex("""^ACK:\s*(.*)$""", RegexOption.IGNORE_CASE)
    private val ALERT_REGEX = Regex("""^ALERT:\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val SENTRY_ALERT_REGEX = Regex(
        """^SENTRY\s+(FRONT|REAR|BACK)\s+(\d+)\s*deg\s+(\d+)\s*cm.*$""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawLine: String): ParsedLine {
        val line = rawLine.trim()
        if (line.isEmpty()) return ParsedLine.Unknown(rawLine)

        TELEMETRY_REGEX.matchEntire(line)?.let { m ->
            val mode = RobotMode.fromToken(m.groupValues[1])
            val status = GasStatus.fromToken(m.groupValues[2])
            val gf = m.groupValues[3].toIntOrNull() ?: return ParsedLine.Unknown(line)
            val deltaF = m.groupValues[4].toIntOrNull() ?: 0
            val gr = m.groupValues[5].toIntOrNull() ?: return ParsedLine.Unknown(line)
            val deltaR = m.groupValues[6].toIntOrNull() ?: 0
            val bf = m.groupValues[7].toIntOrNull() ?: 0
            val br = m.groupValues[8].toIntOrNull() ?: 0
            val dfCm = (m.groupValues[9].toIntOrNull() ?: 0).coerceIn(0, 400)
            val drCm = (m.groupValues[10].toIntOrNull() ?: 0).coerceIn(0, 400)
            val speed = m.groupValues[11].toIntOrNull() ?: 0
            val action = m.groupValues[12].trim()

            val lat = m.groups[13]?.value?.toDoubleOrNull()
            val lon = m.groups[14]?.value?.toDoubleOrNull()
            val sats = m.groups[15]?.value?.toIntOrNull()
            val gps = if (lat != null && lon != null) GpsReading(lat, lon, sats) else null

            return ParsedLine.Telemetry(
                mode = mode,
                status = status,
                gf = gf,
                deltaF = deltaF,
                gr = gr,
                deltaR = deltaR,
                bf = bf,
                br = br,
                dfCm = dfCm,
                drCm = drCm,
                speed = speed,
                action = action,
                gps = gps,
                raw = line
            )
        }

        WARMUP_REGEX.matchEntire(line)?.let { m ->
            val sec = m.groupValues[1].toIntOrNull() ?: 0
            val gf = m.groupValues[2].toIntOrNull() ?: 0
            val gr = m.groupValues[3].toIntOrNull() ?: 0
            return ParsedLine.Warmup(secondsRemaining = sec, gf = gf, gr = gr, raw = line)
        }

        READY_REGEX.matchEntire(line)?.let { m ->
            val bf = m.groupValues[1].toIntOrNull() ?: 0
            val br = m.groupValues[2].toIntOrNull() ?: 0
            return ParsedLine.Ready(bf = bf, br = br, raw = line)
        }

        MODE_REGEX.matchEntire(line)?.let { m ->
            val label = m.groupValues[1].trim()
            return ParsedLine.ModeSync(
                mode = RobotMode.fromToken(label),
                label = label,
                raw = line
            )
        }

        ALERT_REGEX.matchEntire(line)?.let { m ->
            val msg = m.groupValues[1].trim()
            val upper = msg.uppercase()

            SENTRY_ALERT_REGEX.matchEntire(msg)?.let { sm ->
                val isFront = sm.groupValues[1].equals("FRONT", ignoreCase = true)
                val angle = sm.groupValues[2].toIntOrNull() ?: 90
                val dist = sm.groupValues[3].toIntOrNull() ?: 0
                return ParsedLine.Alert.SentryIntruder(
                    isFront = isFront,
                    angleDeg = angle,
                    distanceCm = dist,
                    raw = line,
                    message = msg
                )
            }

            return when {
                upper.contains("FRONT+REAR GAS") || upper.contains("BOTH") ->
                    ParsedLine.Alert.HazBoth(line, msg)
                upper.contains("FRONT GAS") ->
                    ParsedLine.Alert.HazFront(line, msg)
                upper.contains("REAR GAS") ->
                    ParsedLine.Alert.HazRear(line, msg)
                upper.contains("WARN") ->
                    ParsedLine.Alert.WarnGas(line, msg)
                upper.contains("AIR SAFE") || upper == "SAFE" ->
                    ParsedLine.Alert.AirSafe(line, msg)
                upper.contains("FRONT BLOCKED") ->
                    ParsedLine.Alert.FrontBlocked(line, msg)
                upper.contains("REAR BLOCKED") ->
                    ParsedLine.Alert.RearBlocked(line, msg)
                upper.contains("HAZ") ->
                    ParsedLine.Alert.Generic(GasStatus.HAZB, line, msg)
                else ->
                    ParsedLine.Alert.Generic(GasStatus.WARN, line, msg)
            }
        }

        ACK_REGEX.matchEntire(line)?.let { m ->
            return ParsedLine.Ack(message = m.groupValues[1].trim(), raw = line)
        }

        return ParsedLine.Unknown(line)
    }
}
