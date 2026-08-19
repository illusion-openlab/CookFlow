package tech.illusion.cookflow.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KitchenTimerTest {

    private fun TestScope.timer(seconds: Int = 180) = KitchenTimer(seconds, this)

    @Test
    fun `starts armed but not running`() {
        // 计时器不自动跑：预填的时间只是建议值，用户要先按火力调整
        runTest {
            val t = timer(180)
            assertEquals(TimerState.Ready(180), t.state.value)
            advanceTimeBy(10_000)
            assertEquals(TimerState.Ready(180), t.state.value)
            t.dispose()
        }
    }

    @Test
    fun `start moves Ready to Running and ticks once per second`() = runTest {
        val t = timer(10)
        t.start()
        assertEquals(TimerState.Running(10, 10), t.state.value)
        advanceTimeBy(3_100)
        assertEquals(7, t.state.value.remainingOrZero)
        t.dispose()
    }

    @Test
    fun `reaches Finished at zero`() = runTest {
        // 用 TIMER_MIN_SECONDS：更短的初值会被钳到下限，测试会跑不完
        val t = timer(TIMER_MIN_SECONDS)
        t.start()
        advanceTimeBy(TIMER_MIN_SECONDS * 1_000L + 100)
        assertEquals(TimerState.Finished, t.state.value)
        t.dispose()
    }

    @Test
    fun `start is a no-op unless Ready`() = runTest {
        val t = timer(TIMER_MIN_SECONDS)
        t.start()
        advanceTimeBy(TIMER_MIN_SECONDS * 1_000L + 100)
        assertEquals(TimerState.Finished, t.state.value)
        t.start()
        assertEquals(TimerState.Finished, t.state.value)
        t.dispose()
    }

    @Test
    fun `initial seconds are clamped into range`() = runTest {
        assertEquals(TimerState.Ready(TIMER_MIN_SECONDS), timer(1).state.value)
        assertEquals(TimerState.Ready(TIMER_MAX_SECONDS), timer(99_999).state.value)
    }

    @Test
    fun `adjust changes the armed duration before starting`() = runTest {
        val t = timer(180)
        t.adjust(TIMER_STEP_SECONDS)
        assertEquals(TimerState.Ready(240), t.state.value)
        t.adjust(-TIMER_STEP_SECONDS * 2)
        assertEquals(TimerState.Ready(120), t.state.value)
        t.dispose()
    }

    @Test
    fun `adjust supports ten second fine steps`() = runTest {
        // 爆香、焯水这类短工序需要秒级精度
        val t = timer(120)
        t.adjust(TIMER_FINE_STEP_SECONDS)
        assertEquals(TimerState.Ready(130), t.state.value)
        t.adjust(-TIMER_FINE_STEP_SECONDS * 3)
        assertEquals(TimerState.Ready(100), t.state.value)
        t.dispose()
    }

    @Test
    fun `fine step works while running`() = runTest {
        val t = timer(120)
        t.start()
        advanceTimeBy(2_100)
        t.adjust(TIMER_FINE_STEP_SECONDS)
        assertEquals(118 + TIMER_FINE_STEP_SECONDS, t.state.value.remainingOrZero)
        t.dispose()
    }

    @Test
    fun `adjust clamps to both bounds`() = runTest {
        val low = timer(60)
        low.adjust(-TIMER_STEP_SECONDS * 10)
        assertEquals(TimerState.Ready(TIMER_MIN_SECONDS), low.state.value)
        low.dispose()

        val high = timer(3600)
        high.adjust(TIMER_MAX_SECONDS)
        assertEquals(TimerState.Ready(TIMER_MAX_SECONDS), high.state.value)
        high.dispose()
    }

    @Test
    fun `adjust extends a running timer`() = runTest {
        val t = timer(180)
        t.start()
        advanceTimeBy(5_100)
        t.adjust(TIMER_STEP_SECONDS)
        assertEquals(175 + TIMER_STEP_SECONDS, t.state.value.remainingOrZero)
        t.dispose()
    }

    @Test
    fun `adjust shortens a paused timer and keeps it paused`() = runTest {
        val t = timer(300)
        t.start()
        advanceTimeBy(1_100)
        t.pause()
        t.adjust(-TIMER_STEP_SECONDS)
        assertTrue(t.state.value is TimerState.Paused)
        assertEquals(299 - TIMER_STEP_SECONDS, t.state.value.remainingOrZero)
        t.dispose()
    }

    @Test
    fun `adjust does nothing when finished`() = runTest {
        val t = timer(TIMER_MIN_SECONDS)
        t.start()
        advanceTimeBy(TIMER_MIN_SECONDS * 1_000L + 100)
        t.adjust(TIMER_STEP_SECONDS)
        assertEquals(TimerState.Finished, t.state.value)
        t.dispose()
    }

    @Test
    fun `pause freezes and resume continues`() = runTest {
        val t = timer(10)
        t.start()
        advanceTimeBy(2_100)
        t.pause()
        val frozen = t.state.value.remainingOrZero
        advanceTimeBy(5_000)
        assertEquals(frozen, t.state.value.remainingOrZero)
        t.resume()
        advanceTimeBy(1_100)
        assertEquals(frozen - 1, t.state.value.remainingOrZero)
        t.dispose()
    }

    @Test
    fun `restart revives a finished timer`() = runTest {
        val t = timer(TIMER_MIN_SECONDS)
        t.start()
        advanceTimeBy(TIMER_MIN_SECONDS * 1_000L + 100)
        assertEquals(TimerState.Finished, t.state.value)
        t.restart()
        assertEquals(TimerState.Running(TIMER_STEP_SECONDS, TIMER_STEP_SECONDS), t.state.value)
        t.dispose()
    }

    @Test
    fun `reset returns to Ready keeping the previous total`() = runTest {
        val t = timer(600)
        t.start()
        advanceTimeBy(3_100)
        t.reset()
        advanceTimeBy(5_000)
        assertEquals(TimerState.Ready(600), t.state.value)
        t.dispose()
    }

    @Test
    fun `reset after finishing restores the duration the user set`() = runTest {
        // Finished 不携带时长。只看当前状态的话会跳回默认 5 分钟，
        // 而不是回到用户刚才设的时间——实测在真机上踩到过。
        val t = timer(TIMER_MIN_SECONDS)
        t.start()
        advanceTimeBy(TIMER_MIN_SECONDS * 1_000L + 100)
        assertEquals(TimerState.Finished, t.state.value)
        t.reset()
        assertEquals(TimerState.Ready(TIMER_MIN_SECONDS), t.state.value)
        t.dispose()
    }

    @Test
    fun `reset remembers an adjusted duration`() = runTest {
        val t = timer(120)
        t.adjust(TIMER_STEP_SECONDS)          // -> 180
        t.start()
        advanceTimeBy(5_100)
        t.reset()
        assertEquals(TimerState.Ready(180), t.state.value)
        t.dispose()
    }

    @Test
    fun `reset after restart keeps the restart duration`() = runTest {
        val t = timer(TIMER_MIN_SECONDS)
        t.start()
        advanceTimeBy(TIMER_MIN_SECONDS * 1_000L + 100)
        t.restart()                            // -> Running(60, 60)
        t.reset()
        assertEquals(TimerState.Ready(TIMER_STEP_SECONDS), t.state.value)
        t.dispose()
    }

    @Test
    fun `dispose stops the ticking`() = runTest {
        val t = timer(600)
        t.start()
        advanceTimeBy(1_100)
        val before = t.state.value.remainingOrZero
        t.dispose()
        advanceTimeBy(10_000)
        assertEquals(before, t.state.value.remainingOrZero)
    }

    @Test
    fun `two timers run independently`() = runTest {
        // 核心需求：多个计时器同时跑（饭在焖、菜在炒）
        val rice = timer(600)
        val stirFry = timer(120)
        rice.start()
        advanceTimeBy(5_100)
        stirFry.start()
        advanceTimeBy(3_100)
        assertEquals(592, rice.state.value.remainingOrZero)
        assertEquals(117, stirFry.state.value.remainingOrZero)
        rice.dispose()
        stirFry.dispose()
    }

    @Test
    fun `pausing one timer does not affect another`() = runTest {
        val a = timer(300)
        val b = timer(300)
        a.start()
        b.start()
        advanceTimeBy(2_100)
        a.pause()
        advanceTimeBy(3_000)
        assertEquals(298, a.state.value.remainingOrZero)
        assertEquals(295, b.state.value.remainingOrZero)
        a.dispose()
        b.dispose()
    }
}
