package com.ozone170.smokemine.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelemetryParserTest {

    @Test
    fun `parses SAFE v5_1 telemetry line`() {
        val line = "[AUTO] SAFE | GF:245 (+5) | GR:238 (+2) | BF:240 | BR:236 | DF:142cm | DR:380cm | SPD:175 | ACT:FWD"
        val parsed = TelemetryParser.parse(line)

        assertTrue(parsed is ParsedLine.Telemetry)
        val t = parsed as ParsedLine.Telemetry
        assertEquals(RobotMode.AUTO, t.mode)
        assertEquals(GasStatus.SAFE, t.status)
        assertEquals(245, t.gf)
        assertEquals(5, t.deltaF)
        assertEquals(238, t.gr)
        assertEquals(2, t.deltaR)
        assertEquals(240, t.bf)
        assertEquals(236, t.br)
        assertEquals(142, t.dfCm)
        assertEquals(380, t.drCm)
        assertEquals(175, t.speed)
        assertEquals("FWD", t.action)
        assertNull(t.gps)
    }

    @Test
    fun `parses HAZF HAZR HAZB and INTR telemetry statuses`() {
        val hazf = TelemetryParser.parse(
            "[AUTO] HAZF | GF:410 (+170) | GR:240 (+4) | BF:240 | BR:236 | DF:85cm | DR:200cm | SPD:175 | ACT:BACK+180"
        ) as ParsedLine.Telemetry
        assertEquals(GasStatus.HAZF, hazf.status)
        assertEquals("BACK+180", hazf.action)

        val hazr = TelemetryParser.parse(
            "[MAN] HAZR | GF:242 (+2) | GR:425 (+189) | BF:240 | BR:236 | DF:110cm | DR:45cm | SPD:190 | ACT:MAN FWD"
        ) as ParsedLine.Telemetry
        assertEquals(RobotMode.MANUAL, hazr.mode)
        assertEquals(GasStatus.HAZR, hazr.status)
        assertEquals("MAN FWD", hazr.action)

        val hazb = TelemetryParser.parse(
            "[AUTO] HAZB | GF:430 (+190) | GR:418 (+182) | BF:240 | BR:236 | DF:35cm | DR:32cm | SPD:135 | ACT:STOP"
        ) as ParsedLine.Telemetry
        assertEquals(GasStatus.HAZB, hazb.status)

        val intr = TelemetryParser.parse(
            "[SNTY] INTR | GF:244 (+4) | GR:237 (+1) | BF:240 | BR:236 | DF:44cm | DR:210cm | SPD:175 | ACT:SENTRY ALERT"
        ) as ParsedLine.Telemetry
        assertEquals(RobotMode.SENTRY, intr.mode)
        assertEquals(GasStatus.INTR, intr.status)
    }

    @Test
    fun `parses optional trailing GPS and SATS fields`() {
        val withSats = TelemetryParser.parse(
            "[AUTO] SAFE | GF:245 (+5) | GR:238 (+2) | BF:240 | BR:236 | DF:142cm | DR:380cm | SPD:175 | ACT:FWD | GPS:12.971600,77.594600 | SATS:9"
        ) as ParsedLine.Telemetry

        assertEquals("FWD", withSats.action)
        assertNotNull(withSats.gps)
        assertEquals(12.9716, withSats.gps!!.latitude, 0.00001)
        assertEquals(77.5946, withSats.gps!!.longitude, 0.00001)
        assertEquals(9, withSats.gps!!.sats)

        val withoutSats = TelemetryParser.parse(
            "[MAN] WARN | GF:315 (+75) | GR:240 (-2) | BF:240 | BR:242 | DF:60cm | DR:120cm | SPD:175 | ACT:STOP | GPS:-33.8688,151.2093"
        ) as ParsedLine.Telemetry
        assertNotNull(withoutSats.gps)
        assertEquals(-33.8688, withoutSats.gps!!.latitude, 0.0001)
        assertEquals(151.2093, withoutSats.gps!!.longitude, 0.0001)
        assertNull(withoutSats.gps!!.sats)
        assertEquals(-2, withoutSats.deltaR)
    }

    @Test
    fun `parses WARMUP READY MODE and ACK lines`() {
        val warmup = TelemetryParser.parse("WARMUP 4s | GF:265 GR:258") as ParsedLine.Warmup
        assertEquals(4, warmup.secondsRemaining)
        assertEquals(265, warmup.gf)
        assertEquals(258, warmup.gr)

        val ready = TelemetryParser.parse("READY | BF:240 BR:236") as ParsedLine.Ready
        assertEquals(240, ready.bf)
        assertEquals(236, ready.br)

        val mAuto = TelemetryParser.parse("MODE: AUTO SCOUT") as ParsedLine.ModeSync
        assertEquals(RobotMode.AUTO, mAuto.mode)

        val mMan = TelemetryParser.parse("MODE: MANUAL") as ParsedLine.ModeSync
        assertEquals(RobotMode.MANUAL, mMan.mode)

        val mSentry = TelemetryParser.parse("MODE: SENTRY") as ParsedLine.ModeSync
        assertEquals(RobotMode.SENTRY, mSentry.mode)

        val ack = TelemetryParser.parse("ACK: SENTRY ARMED") as ParsedLine.Ack
        assertEquals("SENTRY ARMED", ack.message)
    }

    @Test
    fun `parses blocked gas and sentry intruder alerts`() {
        assertTrue(TelemetryParser.parse("ALERT: FRONT BLOCKED") is ParsedLine.Alert.FrontBlocked)
        assertTrue(TelemetryParser.parse("ALERT: REAR BLOCKED") is ParsedLine.Alert.RearBlocked)
        assertTrue(TelemetryParser.parse("ALERT: HAZ! FRONT+REAR GAS") is ParsedLine.Alert.HazBoth)
        assertTrue(TelemetryParser.parse("ALERT: HAZ! FRONT GAS") is ParsedLine.Alert.HazFront)
        assertTrue(TelemetryParser.parse("ALERT: HAZ! REAR GAS") is ParsedLine.Alert.HazRear)
        assertTrue(TelemetryParser.parse("ALERT: WARN GAS") is ParsedLine.Alert.WarnGas)
        assertTrue(TelemetryParser.parse("ALERT: AIR SAFE") is ParsedLine.Alert.AirSafe)

        val frontIntr = TelemetryParser.parse(
            "ALERT: SENTRY FRONT 150deg 46cm"
        ) as ParsedLine.Alert.SentryIntruder
        assertTrue(frontIntr.isFront)
        assertEquals(150, frontIntr.angleDeg)
        assertEquals(46, frontIntr.distanceCm)

        val rearIntr = TelemetryParser.parse(
            "ALERT: SENTRY REAR 30deg 38cm"
        ) as ParsedLine.Alert.SentryIntruder
        assertEquals(false, rearIntr.isFront)
        assertEquals(30, rearIntr.angleDeg)
        assertEquals(38, rearIntr.distanceCm)
    }
}
