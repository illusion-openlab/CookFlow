package tech.illusion.cookflow.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 调整时长的粗步进（1 分钟）。 */
const val TIMER_STEP_SECONDS = 60

/** 调整时长的细步进（10 秒）。爆香、焯水这类短工序需要秒级精度。 */
const val TIMER_FINE_STEP_SECONDS = 10

/** 计时器时长下限。低于这个值没有实用意义。 */
const val TIMER_MIN_SECONDS = 10

/** 计时器时长上限，4 小时。 */
const val TIMER_MAX_SECONDS = 4 * 3600

/**
 * 没有可用建议值时的默认预填。
 *
 * 步骤文本里的时间既不完整（很多该计时的步骤没写时间）也不准确，
 * 所以它只是建议值，不是判断「要不要计时器」的依据。
 */
const val TIMER_DEFAULT_SECONDS = 5 * 60

/**
 * 一个独立的厨房计时器。
 *
 * 每个计时器活在自己的 WindowContainer 里，因此天然满足：
 * - 多个计时器同时跑
 * - 切换烹饪步骤不影响它
 * - 用户可以把每个计时器单独摆在厨房对应位置
 *
 * @param scope 计时协程所在作用域。调用方负责在窗口关闭时调用 dispose()。
 */
class KitchenTimer(
    initialSeconds: Int = TIMER_DEFAULT_SECONDS,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<TimerState>(
        TimerState.Ready(clampDuration(initialSeconds))
    )
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private var tickJob: Job? = null
    private var disposed = false

    /** Ready → Running。用户点「开始」时调用。 */
    fun start() {
        if (disposed) return
        val current = _state.value
        if (current !is TimerState.Ready) return
        startTicking(current.seconds, current.seconds)
    }

    fun pause() {
        val current = _state.value
        if (current !is TimerState.Running) return
        stopTicking()
        _state.value = TimerState.Paused(current.remainingSeconds, current.totalSeconds)
    }

    fun resume() {
        val current = _state.value
        if (current !is TimerState.Paused) return
        startTicking(current.remainingSeconds, current.totalSeconds)
    }

    /**
     * 增减时长。Ready / Running / Paused 三态都可调。
     *
     * 预填值只是建议——实际火力、锅具、食材量都会影响，用户必须能在
     * 开始前和进行中随时改。
     */
    fun adjust(deltaSeconds: Int) {
        if (disposed) return
        when (val current = _state.value) {
            is TimerState.Ready ->
                _state.value = TimerState.Ready(clampDuration(current.seconds + deltaSeconds))

            is TimerState.Running -> {
                val next = clampDuration(current.remainingSeconds + deltaSeconds)
                startTicking(next, maxOf(current.totalSeconds, next))
            }

            is TimerState.Paused -> {
                val next = clampDuration(current.remainingSeconds + deltaSeconds)
                _state.value = TimerState.Paused(next, maxOf(current.totalSeconds, next))
            }

            TimerState.Idle, TimerState.Finished -> Unit
        }
    }

    /** 归零后再给一段时间：菜还没好是常事。 */
    fun restart(seconds: Int = TIMER_STEP_SECONDS) {
        if (disposed) return
        val duration = clampDuration(seconds)
        startTicking(duration, duration)
    }

    /** 回到可重新设定的状态，保留上一次的总时长作为预填。 */
    fun reset() {
        if (disposed) return
        val previousTotal = when (val current = _state.value) {
            is TimerState.Running -> current.totalSeconds
            is TimerState.Paused -> current.totalSeconds
            is TimerState.Ready -> current.seconds
            TimerState.Idle, TimerState.Finished -> TIMER_DEFAULT_SECONDS
        }
        stopTicking()
        _state.value = TimerState.Ready(clampDuration(previousTotal))
    }

    /** 取消计时协程。必须在窗口关闭时调用。 */
    fun dispose() {
        disposed = true
        stopTicking()
    }

    private fun startTicking(remaining: Int, total: Int) {
        stopTicking()
        _state.value = TimerState.Running(remaining, total)
        tickJob = scope.launch {
            var left = remaining
            while (isActive && left > 0) {
                delay(MILLIS_PER_SECOND)
                left -= 1
                _state.value = if (left > 0) {
                    TimerState.Running(left, total)
                } else {
                    TimerState.Finished
                }
            }
        }
    }

    private fun stopTicking() {
        tickJob?.cancel()
        tickJob = null
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}

private fun clampDuration(seconds: Int): Int =
    seconds.coerceIn(TIMER_MIN_SECONDS, TIMER_MAX_SECONDS)
