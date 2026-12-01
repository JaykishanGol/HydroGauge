package com.example

import com.example.data.model.AcStateSanitizer
import com.example.data.model.AcStatus
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AcStateSanitizerTest {

    @Test
    fun parsesExact22FieldFirmwareJson() {
        val sampleJson = """
            {
              "power": false,
              "temp": 28,
              "mode": "cool",
              "fan": "low",
              "swing_v": true,
              "turbo": false,
              "econo": false,
              "sleep": false,
              "silent": false,
              "timer_off": 0,
              "convertible": 0,
              "sleep_lock": true,
              "light": true,
              "rssi": -51,
              "uptime": 125140,
              "free_heap": 194180,
              "reset_reason": "POWERON",
              "wifi_drops": 0,
              "boot_count": 3,
              "source": "Web Dashboard",
              "version": "v4.15-stable",
              "power_watts": 0.7
            }
        """.trimIndent()

        val moshi = Moshi.Builder().build()
        val status = moshi.adapter(AcStatus::class.java).fromJson(sampleJson)!!

        assertFalse(status.power)
        assertEquals(28, status.temp)
        assertEquals("cool", status.mode)
        assertEquals("low", status.fan)
        assertTrue(status.swingV)
        assertTrue(status.sleepLock)
        assertTrue(status.light)
        assertEquals(-51, status.rssi)
        assertEquals(125140L, status.uptime)
        assertEquals(194180L, status.freeHeap)
        assertEquals("POWERON", status.resetReason)
        assertEquals(3L, status.bootCount)
        assertEquals("Web Dashboard", status.source)
        assertEquals("v4.15-stable", status.version)
        assertEquals(0.7, status.powerWatts, 0.001)
        assertTrue(status.isStandbyWattage)
    }

    @Test
    fun ecoAndConvertibleCoexistWhileClearingTurboAndSleep() {
        val initial = AcStatus(power = true, mode = "cool", turbo = true, convertible = 0)
        val withC3 = AcStateSanitizer.applyConvertible(initial, 3)
        assertEquals(3, withC3.convertible)
        assertFalse(withC3.turbo)

        val withEcoAndC3 = AcStateSanitizer.applyEco(withC3, true)
        assertTrue(withEcoAndC3.econo)
        assertEquals(3, withEcoAndC3.convertible)
        assertFalse(withEcoAndC3.turbo)
        assertFalse(withEcoAndC3.sleep)
    }

    @Test
    fun tappingActiveConvertibleOrSilentDisablesConvertible() {
        val silentActive = AcStatus(power = true, mode = "cool", silent = true, convertible = 0)
        assertTrue(silentActive.isSilentOrC7)

        val toggledOff = AcStateSanitizer.applyConvertible(silentActive, 7)
        assertEquals(0, toggledOff.convertible)
        assertFalse(toggledOff.silent)
        assertFalse(toggledOff.isSilentOrC7)
    }

    @Test
    fun powerOffClearsAllTransientPresetsAndOffTimer() {
        val running = AcStatus(
            power = true,
            mode = "cool",
            turbo = true,
            econo = true,
            sleep = true,
            silent = true,
            convertible = 4,
            timerOff = 60
        )
        val off = AcStateSanitizer.applyPower(running, false)
        assertFalse(off.power)
        assertFalse(off.turbo)
        assertFalse(off.econo)
        assertFalse(off.sleep)
        assertFalse(off.silent)
        assertEquals(0, off.convertible)
        assertEquals(0, off.timerOff)
    }

    @Test
    fun switchingAwayFromCoolClearsCoolOnlyModes() {
        val coolState = AcStatus(
            power = true,
            mode = "cool",
            econo = true,
            convertible = 2
        )
        val dryState = AcStateSanitizer.applyMode(coolState, "dry")
        assertEquals("dry", dryState.mode)
        assertFalse(dryState.econo)
        assertEquals(0, dryState.convertible)
        assertFalse(dryState.sleep)
        assertFalse(dryState.turbo)
        assertFalse(dryState.silent)
    }
}
