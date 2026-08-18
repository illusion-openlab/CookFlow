package com.illusion.cookflow.domain

sealed interface TimerState {
    /** 当前步骤没有计时器，或计时器已被关闭。 */
    data object Idle : TimerState

    data class Running(val remainingSeconds: Int, val totalSeconds: Int) : TimerState

    data class Paused(val remainingSeconds: Int, val totalSeconds: Int) : TimerState

    /** 倒计时归零，等待用户确认。 */
    data object Finished : TimerState
}

val TimerState.remainingOrZero: Int
    get() = when (this) {
        is TimerState.Running -> remainingSeconds
        is TimerState.Paused -> remainingSeconds
        TimerState.Idle, TimerState.Finished -> 0
    }

/** 已流逝比例，0f..1f，直接喂给 CircularProgressIndicator。 */
val TimerState.progress: Float
    get() = when (this) {
        TimerState.Idle -> 0f
        TimerState.Finished -> 1f
        is TimerState.Running -> elapsedFraction(remainingSeconds, totalSeconds)
        is TimerState.Paused -> elapsedFraction(remainingSeconds, totalSeconds)
    }

private fun elapsedFraction(remaining: Int, total: Int): Float =
    if (total <= 0) 0f else ((total - remaining).toFloat() / total).coerceIn(0f, 1f)
