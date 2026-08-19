package tech.illusion.cookflow.domain

sealed interface TimerState {
    /** 这一步没有计时器（无可解析时长，或属于 longWait 的超长等待）。 */
    data object Idle : TimerState

    /**
     * 已备好时长但**还没开始跑**，等用户点「开始」。
     *
     * 计时器不自动启动：步骤文本里的时间只是参考值，实际几分钟取决于
     * 火力、锅具和食材，用户需要先按自己的情况调整再开始。
     */
    data class Ready(val seconds: Int) : TimerState

    data class Running(val remainingSeconds: Int, val totalSeconds: Int) : TimerState

    data class Paused(val remainingSeconds: Int, val totalSeconds: Int) : TimerState

    /** 倒计时归零，等待用户确认。 */
    data object Finished : TimerState
}

val TimerState.remainingOrZero: Int
    get() = when (this) {
        is TimerState.Ready -> seconds
        is TimerState.Running -> remainingSeconds
        is TimerState.Paused -> remainingSeconds
        TimerState.Idle, TimerState.Finished -> 0
    }

/** 已流逝比例，0f..1f，直接喂给 CircularProgressIndicator。 */
val TimerState.progress: Float
    get() = when (this) {
        TimerState.Idle -> 0f
        is TimerState.Ready -> 0f
        TimerState.Finished -> 1f
        is TimerState.Running -> elapsedFraction(remainingSeconds, totalSeconds)
        is TimerState.Paused -> elapsedFraction(remainingSeconds, totalSeconds)
    }

/** 时长是否可调。归零后不再调整，只能重新计时。 */
val TimerState.isAdjustable: Boolean
    get() = this is TimerState.Ready || this is TimerState.Running || this is TimerState.Paused

private fun elapsedFraction(remaining: Int, total: Int): Float =
    if (total <= 0) 0f else ((total - remaining).toFloat() / total).coerceIn(0f, 1f)
