package tech.illusion.cookflow

import androidx.compose.ui.unit.dp
import tech.illusion.cookflow.ui.CookFlowApp
import tech.illusion.cookflow.ui.theme.CookFlowTheme
import tech.illusion.cookflow.ui.timer.TIMER_WINDOW_ID
import tech.illusion.cookflow.ui.timer.TimerWindow
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize

/**
 * 两个容器，都是 Planar，都在 Shared Space。
 *
 * 不声明 Stage、不进 Full Space——用户在真实厨房做饭，必须看得见锅和灶。
 */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            CookFlowTheme {
                CookFlowApp()
            }
        }

        // 计时器窗口。每次用不同 tag 打开就会新开一个，因此可以同时跑多个
        // 计时器，而且它们的生命周期独立于烹饪页——切换步骤不会让计时器消失。
        WindowContainer(
            id = TIMER_WINDOW_ID,
            form = Form.Planar,
            defaultSize = WindowContainerSize(width = 420.dp, height = 620.dp),
        ) {
            CookFlowTheme {
                TimerWindow(bundle)
            }
        }
    }
