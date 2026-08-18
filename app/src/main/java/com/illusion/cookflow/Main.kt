package com.illusion.cookflow

import com.illusion.cookflow.ui.CookFlowApp
import com.illusion.cookflow.ui.theme.CookFlowTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope

/**
 * 唯一的容器：planar 模板的默认 WindowContainer。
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
    }
