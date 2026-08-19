package tech.illusion.cookflow.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 一次烹饪会话：只管步骤游标。
 *
 * **不管计时器。** 计时器是独立的 WindowContainer（见 KitchenTimer 与
 * TimerWindow），因为：
 * - 用户需要同时跑多个计时器（饭在焖、菜在炒）
 * - 计时器不能随着切换步骤而消失
 * - 每个计时器可以单独摆在厨房里对应的位置
 *
 * 刻意不依赖 Compose 或 Android：状态活在 UI 之外，将来若把 Cooking 页
 * 拆成独立的 WindowContainer，换个容器承载同一个 session 即可（spec §2.2）。
 *
 * @param scope 预留给将来需要协程的会话级行为；当前实现不启动协程。
 */
class CookingSession(
    val recipe: Recipe,
    @Suppress("unused") private val scope: CoroutineScope,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val startedAtMillis: Long = nowMillis()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isFinished = MutableStateFlow(false)
    val isFinished: StateFlow<Boolean> = _isFinished.asStateFlow()

    private var disposed = false

    val currentStep: Step
        get() = recipe.steps[_currentIndex.value]

    fun next() {
        if (disposed) return
        if (_currentIndex.value >= recipe.steps.lastIndex) {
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

    /** 从会话创建到现在的墙钟秒数，供 Done 页显示「实际用时」。 */
    fun elapsedSeconds(): Int = ((nowMillis() - startedAtMillis) / MILLIS_PER_SECOND).toInt()

    /**
     * 标记会话结束。
     *
     * 当前实现不持有协程或监听器，但保留这个方法：调用方的
     * DisposableEffect 已经接好，将来加入会话级异步行为时不需要改接线。
     */
    fun dispose() {
        disposed = true
    }

    private fun moveTo(index: Int) {
        _currentIndex.value = index
        _isFinished.value = false
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}
