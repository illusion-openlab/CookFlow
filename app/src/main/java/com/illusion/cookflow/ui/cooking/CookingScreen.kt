package com.illusion.cookflow.ui.cooking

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
import com.pico.spatial.ui.design.PageControl
import com.pico.spatial.ui.design.PageControlDefaults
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
            PageControl(
                currentIndex = index,
                onClickAction = { session.goTo(it) },
                totalDots = steps.size,
                colors = PageControlDefaults.pageControlColors(),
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
