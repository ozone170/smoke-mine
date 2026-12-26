package com.ozone170.smokemine.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SerialProtocolAndCsvTest {

    @Test
    fun `formats parameterized commands cleanly`() {
        assertEquals("V100\n", SerialCommands.driveSpeed(50))
        assertEquals("V200\n", SerialCommands.driveSpeed(200))
        assertEquals("V255\n", SerialCommands.driveSpeed(300))

        assertEquals("G120\n", SerialCommands.turnSpeed(80))
        assertEquals("G190\n", SerialCommands.turnSpeed(190))

        assertEquals("P15\n", SerialCommands.stopDistance(5))
        assertEquals("P35\n", SerialCommands.stopDistance(35))
        assertEquals("P400\n", SerialCommands.stopDistance(500))

        assertEquals("T70,140\n", SerialCommands.gasThresholds(70, 140))
    }

    @Test
    fun `validates gas thresholds rule`() {
        assertNotNull(SerialCommands.validateGasThresholds(19, 140))
        assertNotNull(SerialCommands.validateGasThresholds(70, 85))
        assertNotNull(SerialCommands.validateGasThresholds(70, 601))
        assertNull(SerialCommands.validateGasThresholds(70, 140))
        assertNull(SerialCommands.validateGasThresholds(20, 36))
    }

    @Test
    fun `computes derived sonar thresholds and drive remapping`() {
        assertEquals(30, SerialCommands.rearStopCm(35))
        assertEquals(15, SerialCommands.rearStopCm(15))
        assertEquals(90, SerialCommands.cautionCm(35))
        assertEquals(400, SerialCommands.cautionCm(380))

        assertEquals(
            DriveDirection.BACKWARD,
            SerialCommands.resolveDriveDirection(DriveDirection.FORWARD, swapLeftRight = false, invertForwardBack = true)
        )
        assertEquals(
            DriveDirection.RIGHT,
            SerialCommands.resolveDriveDirection(DriveDirection.LEFT, swapLeftRight = true, invertForwardBack = false)
        )
    }

    @Test
    fun `exports session telemetry csv with expected columns`() {
        val points = listOf(
            TelemetryPoint(
                timestampText = "12:00:01.000",
                mode = "AUTO",
                status = GasStatus.SAFE,
                gf = 245,
                deltaF = 5,
                bf = 240,
                gr = 238,
                deltaR = 2,
                br = 236,
                dfCm = 142,
                drCm = 380,
                speed = 175,
                action = "FWD"
            )
        )

        val expected = "timestamp,mode,status,gf,delta_f,bf,gr,delta_r,br,df_cm,dr_cm,speed,action\n" +
            "12:00:01.000,AUTO,SAFE,245,5,240,238,2,236,142,380,175,FWD\n"

        assertEquals(expected, CsvExporter.toCsv(points))
    }
}
