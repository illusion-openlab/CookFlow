package com.illusion.cookflow.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme

/**
 * CookFlow 的主题入口。
 *
 * 只是 PicoTheme 的薄包装：颜色与排版全部沿用 PicoTheme 的角色，
 * 不覆盖、不硬编码。本文件存在的意义是集中管理本应用的尺寸常量。
 */
@Composable
fun CookFlowTheme(content: @Composable () -> Unit) {
    PicoTheme(content = content)
}

/**
 * 为「做饭时使用」这个场景专门放大的尺寸。
 *
 * 依据 spec §8.6：视线抖动、观看距离约 1.5 米、手上可能有油，
 * 因此热区远大于常规 2D 应用。
 */
object CookFlowDimens {
    /** 任何可点击元素的最小边长。 */
    val hitTargetMin: Dp = 72.dp

    /** Cooking 页上一步/下一步按钮的高度——比 hitTargetMin 更大。 */
    val navButtonHeight: Dp = 96.dp

    val screenPadding: Dp = 40.dp
    val gridSpacing: Dp = 24.dp
    val cardWidth: Dp = 280.dp

    /** 卡片图片区固定高宽比，避免不同原图比例把网格撑得参差。 */
    val cardImageHeight: Dp = 158.dp

    val heroImageHeight: Dp = 320.dp
    val stepImageHeight: Dp = 280.dp
}
