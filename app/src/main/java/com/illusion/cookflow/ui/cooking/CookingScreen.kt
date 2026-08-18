package com.illusion.cookflow.ui.cooking

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.illusion.cookflow.data.AssetImageLoader
import com.illusion.cookflow.domain.CookingSession
import com.illusion.cookflow.domain.TimerState
import com.illusion.cookflow.ui.theme.CookFlowDimens
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text

@Composable
fun CookingScreen(
    session: CookingSession,
    imageLoader: AssetImageLoader,
    onFinish: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val index by session.currentIndex.collectAsState()
    val finished by session.isFinished.collectAsState()
    val timer by session.timer.collectAsState()
    val steps = session.recipe.steps

    LaunchedEffect(finished) {
        if (finished) onFinish(session.elapsedSeconds())
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(CookFlowDimens.screenPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonChip(label = { Text("← 退出") }, onClick = onBack)
            Text(
                text = session.recipe.name,
                style = PicoTheme.typography.titleMedium,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 步骤数最多 37，超过 PageControl 默认上限 9 时点会自动缩小，
            // 这是组件的既定降级行为，可接受
            StepDots(
                total = steps.size,
                currentIndex = index,
                onSelect = { session.goTo(it) },
            )
            Text(
                text = "第${index + 1}步 / 共${steps.size}步",
                style = PicoTheme.typography.labelLarge,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        StepCard(
            step = steps[index],
            imageLoader = imageLoader,
            modifier = Modifier.weight(1f),
        )

        // 上一步/下一步固定在底部同一位置，不随正文长度或有无步骤图跳动——
        // 用户不必重新寻找按钮（spec §8.6）
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Button(
                onClick = { session.previous() },
                enabled = index > 0,
                modifier = Modifier.weight(1f).height(CookFlowDimens.navButtonHeight),
            ) {
                Text(text = "上一步", style = PicoTheme.typography.titleLarge)
            }
            Button(
                onClick = { session.next() },
                modifier = Modifier.weight(1f).height(CookFlowDimens.navButtonHeight),
            ) {
                Text(
                    text = if (index == steps.lastIndex) "完成" else "下一步",
                    style = PicoTheme.typography.titleLarge,
                )
            }
        }
    }

    // 计时器不是 Idle 时才挂出侧窗
    if (timer != TimerState.Idle) {
        TimerSubwindow(
            state = timer,
            onPause = { session.pauseTimer() },
            onResume = { session.resumeTimer() },
            onAddMinute = { session.addMinute() },
            onDismiss = { session.dismissTimer() },
        )
    }
}

/**
 * 步骤进度圆点，可点击跳转。
 *
 * 这里没有用 SpatialUI 的 PageControl：实测在 PICO 模拟器上它不渲染任何
 * 内容，也不占布局空间（试过显式 colors、enabled、以及 dotRadius 从 6dp
 * 到 20dp）。spec §8.3 要求「圆点 + 可点击跳转」，因此用基础元件自建。
 *
 * 步骤数最多可达 37，圆点会挤在一行里，因此超过 MAX_DOTS 时退化为
 * 只显示当前位置附近的一段窗口。
 */
@Composable
private fun StepDots(
    total: Int,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val window = dotWindow(total, currentIndex)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(DOT_SPACING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        window.forEach { position ->
            val selected = position == currentIndex
            Box(
                modifier = Modifier
                    .size(if (selected) DOT_SIZE_SELECTED else DOT_SIZE)
                    .clip(CircleShape)
                    .background(
                        if (selected) {
                            PicoTheme.colorScheme.labelPrimary
                        } else {
                            PicoTheme.colorScheme.labelSecondary
                        }
                    )
                    .clickable { onSelect(position) },
            )
        }
    }
}

/** 圆点太多时只显示当前位置附近的一段。 */
private fun dotWindow(total: Int, currentIndex: Int): IntRange {
    if (total <= MAX_DOTS) return 0 until total
    val half = MAX_DOTS / 2
    val start = (currentIndex - half).coerceIn(0, total - MAX_DOTS)
    return start until (start + MAX_DOTS)
}

private const val MAX_DOTS = 12
private val DOT_SIZE = 10.dp
private val DOT_SIZE_SELECTED = 16.dp
private val DOT_SPACING = 12.dp
