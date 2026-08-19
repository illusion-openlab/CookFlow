package tech.illusion.cookflow.ui.nav

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

sealed interface Route {
    data object Browse : Route
    data class Detail(val recipeId: String) : Route
    data class Cooking(val recipeId: String) : Route
    data class Done(val recipeId: String, val elapsedSeconds: Int) : Route
}

/**
 * 四页之间的导航。
 *
 * 刻意不用 Navigation 组件：只有四个页面、层级只有一层，
 * 引入导航库要多一个依赖（还得验证它没引回被排除的 Compose 产物）。
 */
class NavState {
    var current: Route by mutableStateOf(Route.Browse)
        private set

    fun openDetail(recipeId: String) {
        current = Route.Detail(recipeId)
    }

    fun startCooking(recipeId: String) {
        current = Route.Cooking(recipeId)
    }

    fun finish(recipeId: String, elapsedSeconds: Int) {
        current = Route.Done(recipeId, elapsedSeconds)
    }

    /** @return false 表示已在根页面，调用方可据此决定是否关闭容器。 */
    fun back(): Boolean = when (val route = current) {
        Route.Browse -> false
        is Route.Detail -> { current = Route.Browse; true }
        is Route.Cooking -> { current = Route.Detail(route.recipeId); true }
        // 做完了退回菜谱库，不退回步骤流程
        is Route.Done -> { current = Route.Browse; true }
    }

    fun backToBrowse() {
        current = Route.Browse
    }
}
