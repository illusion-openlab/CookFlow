package tech.illusion.cookflow.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationTest {

    @Test
    fun `formatMmSs pads both fields`() {
        assertEquals("00:00", formatMmSs(0))
        assertEquals("00:09", formatMmSs(9))
        assertEquals("01:30", formatMmSs(90))
        assertEquals("10:00", formatMmSs(600))
    }

    @Test
    fun `formatMmSs shows hours only when needed`() {
        assertEquals("59:59", formatMmSs(3599))
        assertEquals("01:00:00", formatMmSs(3600))
        assertEquals("01:30:05", formatMmSs(5405))
    }

    @Test
    fun `formatMmSs clamps negatives to zero`() {
        assertEquals("00:00", formatMmSs(-5))
    }

    @Test
    fun `formatApproxMinutes rounds up to whole minutes`() {
        assertEquals("约1分钟", formatApproxMinutes(1))
        assertEquals("约1分钟", formatApproxMinutes(60))
        assertEquals("约2分钟", formatApproxMinutes(61))
        assertEquals("约35分钟", formatApproxMinutes(2100))
    }

    @Test
    fun `formatApproxMinutes switches to hours past sixty minutes`() {
        assertEquals("约1小时", formatApproxMinutes(3600))
        assertEquals("约1小时30分钟", formatApproxMinutes(5400))
        assertEquals("约2小时", formatApproxMinutes(7200))
    }

    @Test
    fun `formatStepDuration omits the approx prefix`() {
        assertEquals("30秒", formatStepDuration(30))
        assertEquals("10分钟", formatStepDuration(600))
        assertEquals("1小时", formatStepDuration(3600))
        assertEquals("1小时30分钟", formatStepDuration(5400))
    }

    @Test
    fun `timer progress reports elapsed fraction`() {
        assertEquals(0f, TimerState.Running(100, 100).progress, 0.001f)
        assertEquals(0.5f, TimerState.Running(50, 100).progress, 0.001f)
        assertEquals(1f, TimerState.Running(0, 100).progress, 0.001f)
        assertEquals(0f, TimerState.Idle.progress, 0.001f)
        assertEquals(1f, TimerState.Finished.progress, 0.001f)
    }

    @Test
    fun `timer progress survives zero total`() {
        // 不得除零崩溃
        assertEquals(0f, TimerState.Running(0, 0).progress, 0.001f)
    }

    @Test
    fun `remainingOrZero reads through every state`() {
        assertEquals(0, TimerState.Idle.remainingOrZero)
        assertEquals(42, TimerState.Running(42, 100).remainingOrZero)
        assertEquals(7, TimerState.Paused(7, 100).remainingOrZero)
        assertEquals(0, TimerState.Finished.remainingOrZero)
    }
}
