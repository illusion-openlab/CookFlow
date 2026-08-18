package com.illusion.cookflow.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 「+1分钟」一次加的秒数。 */
const val TIMER_ADD_SECONDS = 60

private const val MILLIS_PER_SECOND = 1_000L

/**
 * 一次烹饪会话：步骤游标 + 计时器。
 *
 * 刻意不依赖 Compose 或 Android：状态活在 UI 之外，将来若把 Cooking 页
 * 拆成独立的 WindowContainer，换个容器承载同一个 session 即可（spec §2.2）。
 *
 * @param scope 计时协程所在的作用域。调用方负责在容器关闭时调用 dispose()。
 * @param nowMillis 墙钟时间源，测试时可注入。
 */
class CookingSession(
    val recipe: Recipe,
    private val scope: CoroutineScope,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val startedAtMillis: Long = nowMillis()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _timer = MutableStateFlow<TimerState>(TimerState.Idle)
    val timer: StateFlow<TimerState> = _timer.asStateFlow()

    private val _isFinished = MutableStateFlow(false)
    val isFinished: StateFlow<Boolean> = _isFinished.asStateFlow()

    private var tickJob: Job? = null
    private var disposed = false

    val currentStep: Step
        get() = recipe.steps[_currentIndex.value]

    init {
        armTimerForCurrentStep()
    }

    fun next() {
        if (disposed) return
        val last = recipe.steps.lastIndex
        if (_currentIndex.value >= last) {
            stopTimer()
            _isFinished.value = true
            return
        }
        moveTo(_currentIndex.value + 1)
    }

    fun previous() {
        if (disposed) return
        if (_currentIndex.value == 0) return
        moveTo(_currentIndex.value - 1)
    }

    fun goTo(index: Int) {
        if (disposed) return
        moveTo(index.coerceIn(0, recipe.steps.lastIndex))
    }

    fun pauseTimer() {
        val state = _timer.value
        if (state !is TimerState.Running) return
        stopTimer()
        _timer.value = TimerState.Paused(state.remainingSeconds, state.totalSeconds)
    }

    fun resumeTimer() {
        val state = _timer.value
        if (state !is TimerState.Paused) return
        startTicking(state.remainingSeconds, state.totalSeconds)
    }

    fun addMinute() {
        if (disposed) return
        val state = _timer.value
        val (remaining, total) = when (state) {
            is TimerState.Running -> state.remainingSeconds to state.totalSeconds
            is TimerState.Paused -> state.remainingSeconds to state.totalSeconds
            // 计时结束后按「+1分钟」是常见操作：菜还没好，再给一分钟
            TimerState.Finished -> 0 to 0
            TimerState.Idle -> return
        }
        val extended = remaining + TIMER_ADD_SECONDS
        startTicking(extended, maxOf(total, extended))
    }

    fun dismissTimer() {
        stopTimer()
        _timer.value = TimerState.Idle
    }

    /** 从会话创建到现在的墙钟秒数，供 Done 页显示「实际用时」。 */
    fun elapsedSeconds(): Int = ((nowMillis() - startedAtMillis) / MILLIS_PER_SECOND).toInt()

    /**
     * 取消所有协程。必须在容器关闭 / onStop 时调用。
     *
     * 只取消自己起的 tickJob，不动传入的 scope——scope 的生命周期归调用方。
     */
    fun dispose() {
        disposed = true
        stopTimer()
    }

    private fun moveTo(index: Int) {
        stopTimer()
        _timer.value = TimerState.Idle
        _currentIndex.value = index
        _isFinished.value = false
        armTimerForCurrentStep()
    }

    /**
     * 进入某步时自动起表——但 longWait 步骤除外。
     *
     * longWait 是「腌制一晚」「冷藏过夜」这类，给它弹倒计时没有意义。
     */
    private fun armTimerForCurrentStep() {
        if (disposed) return
        val step = currentStep
        val seconds = step.durationSeconds
        if (seconds == null || seconds <= 0 || step.longWait) {
            _timer.value = TimerState.Idle
            return
        }
        startTicking(seconds, seconds)
    }

    private fun startTicking(remaining: Int, total: Int) {
        stopTimer()
        _timer.value = TimerState.Running(remaining, total)
        tickJob = scope.launch {
            var left = remaining
            while (isActive && left > 0) {
                delay(MILLIS_PER_SECOND)
                left -= 1
                _timer.value = if (left > 0) {
                    TimerState.Running(left, total)
                } else {
                    TimerState.Finished
                }
            }
        }
    }

    private fun stopTimer() {
        tickJob?.cancel()
        tickJob = null
    }
}
