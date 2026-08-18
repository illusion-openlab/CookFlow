package com.illusion.cookflow.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CookingSessionTest {

    private fun step(index: Int, seconds: Int? = null, longWait: Boolean = false) =
        Step(index, "第 $index 步", seconds, longWait, null)

    private fun recipe(vararg steps: Step) = Recipe(
        id = "test__0000000000",
        name = "测试菜",
        category = "meat_dish",
        brief = "",
        difficulty = 2,
        calories = null,
        tools = emptyList(),
        amounts = emptyList(),
        steps = steps.toList(),
        tips = emptyList(),
        heroAsset = null,
        thumbAsset = null,
        totalSeconds = 600,
        hasLongWait = steps.any { it.longWait },
    )

    private fun TestScope.session(recipe: Recipe, clock: () -> Long = { 0L }) =
        CookingSession(recipe, this, clock)

    @Test
    fun `starts at first step`() = runTest {
        val s = session(recipe(step(1), step(2)))
        assertEquals(0, s.currentIndex.value)
        assertEquals("第 1 步", s.currentStep.text)
        s.dispose()
    }

    @Test
    fun `next advances and previous goes back`() = runTest {
        val s = session(recipe(step(1), step(2), step(3)))
        s.next()
        assertEquals(1, s.currentIndex.value)
        s.previous()
        assertEquals(0, s.currentIndex.value)
        s.dispose()
    }

    @Test
    fun `previous on first step is a no-op`() = runTest {
        val s = session(recipe(step(1), step(2)))
        s.previous()
        assertEquals(0, s.currentIndex.value)
        assertFalse(s.isFinished.value)
        s.dispose()
    }

    @Test
    fun `next on last step finishes instead of overflowing`() = runTest {
        val s = session(recipe(step(1), step(2)))
        s.next()
        s.next()
        assertTrue(s.isFinished.value)
        assertEquals(1, s.currentIndex.value)   // 索引不越界
        s.dispose()
    }

    @Test
    fun `goTo clamps out of range values`() = runTest {
        val s = session(recipe(step(1), step(2), step(3)))
        s.goTo(99)
        assertEquals(2, s.currentIndex.value)
        s.goTo(-3)
        assertEquals(0, s.currentIndex.value)
        s.dispose()
    }

    @Test
    fun `timed step starts its timer automatically`() = runTest {
        // 不推进虚拟时间：Running 是 startTicking 同步设置的。
        // 用 advanceUntilIdle() 会把每秒 delay 的循环一路推到 Finished。
        val s = session(recipe(step(1, seconds = 180)))
        val state = s.timer.value
        assertTrue("期望 Running，实际 $state", state is TimerState.Running)
        assertEquals(180, (state as TimerState.Running).remainingSeconds)
        s.dispose()
    }

    @Test
    fun `untimed step leaves the timer idle`() = runTest {
        val s = session(recipe(step(1)))
        runCurrent()
        assertEquals(TimerState.Idle, s.timer.value)
        s.dispose()
    }

    @Test
    fun `longWait step does not start a countdown`() = runTest {
        // 给「冷藏过夜」弹倒计时是荒谬的
        val s = session(recipe(step(1, seconds = 28800, longWait = true)))
        runCurrent()
        assertEquals(TimerState.Idle, s.timer.value)
        s.dispose()
    }

    @Test
    fun `timer ticks down once per second`() = runTest {
        val s = session(recipe(step(1, seconds = 5)))
        advanceTimeBy(3_100)
        assertEquals(2, s.timer.value.remainingOrZero)
        s.dispose()
    }

    @Test
    fun `timer reaches Finished at zero`() = runTest {
        val s = session(recipe(step(1, seconds = 2)))
        advanceTimeBy(2_100)
        assertEquals(TimerState.Finished, s.timer.value)
        s.dispose()
    }

    @Test
    fun `switching step cancels the previous timer`() = runTest {
        val s = session(recipe(step(1, seconds = 600), step(2)))
        advanceTimeBy(1_100)
        assertTrue(s.timer.value is TimerState.Running)
        s.next()
        runCurrent()
        // 第 2 步没有时长，上一步的计时器必须已被取消
        assertEquals(TimerState.Idle, s.timer.value)
        s.dispose()
    }

    @Test
    fun `pause freezes remaining time and resume continues`() = runTest {
        val s = session(recipe(step(1, seconds = 10)))
        advanceTimeBy(2_100)
        s.pauseTimer()
        val frozen = s.timer.value.remainingOrZero
        advanceTimeBy(5_000)
        assertEquals(frozen, s.timer.value.remainingOrZero)
        assertTrue(s.timer.value is TimerState.Paused)
        s.resumeTimer()
        advanceTimeBy(1_100)
        assertEquals(frozen - 1, s.timer.value.remainingOrZero)
        s.dispose()
    }

    @Test
    fun `addMinute extends the running timer`() = runTest {
        val s = session(recipe(step(1, seconds = 10)))
        runCurrent()
        s.addMinute()
        assertEquals(70, s.timer.value.remainingOrZero)
        s.dispose()
    }

    @Test
    fun `addMinute revives a finished timer`() = runTest {
        val s = session(recipe(step(1, seconds = 1)))
        advanceTimeBy(1_100)
        assertEquals(TimerState.Finished, s.timer.value)
        s.addMinute()
        assertTrue(s.timer.value is TimerState.Running)
        assertEquals(TIMER_ADD_SECONDS, s.timer.value.remainingOrZero)
        s.dispose()
    }

    @Test
    fun `dismissTimer stops it without changing step`() = runTest {
        val s = session(recipe(step(1, seconds = 600)))
        runCurrent()
        s.dismissTimer()
        advanceTimeBy(5_000)
        assertEquals(TimerState.Idle, s.timer.value)
        assertEquals(0, s.currentIndex.value)
        s.dispose()
    }

    @Test
    fun `dispose stops the ticking`() = runTest {
        val s = session(recipe(step(1, seconds = 600)))
        runCurrent()
        val before = s.timer.value.remainingOrZero
        s.dispose()
        advanceTimeBy(10_000)
        assertEquals(before, s.timer.value.remainingOrZero)
    }

    @Test
    fun `elapsedSeconds measures wall clock from construction`() = runTest {
        var now = 1_000_000L
        val s = session(recipe(step(1)), clock = { now })
        now += 95_000
        assertEquals(95, s.elapsedSeconds())
        s.dispose()
    }

    @Test
    fun `revisiting a timed step restarts its timer from full duration`() = runTest {
        val s = session(recipe(step(1, seconds = 10), step(2)))
        advanceTimeBy(4_100)
        s.next()
        runCurrent()
        s.previous()
        runCurrent()
        assertEquals(10, s.timer.value.remainingOrZero)
        s.dispose()
    }
}
