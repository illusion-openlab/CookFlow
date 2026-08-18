package com.illusion.cookflow.ui.cooking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.illusion.cookflow.domain.TIMER_ADD_SECONDS
import com.illusion.cookflow.domain.TimerState
import com.illusion.cookflow.domain.formatMmSs
import com.illusion.cookflow.domain.progress
import com.illusion.cookflow.domain.remainingOrZero
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.CircularProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.windows.Subwindow
import com.pico.spatial.ui.design.Text

private const val RING_SIZE_DP = 200

/**
 * 计时器侧窗。
 *
 * 宽度由组件固定为 360dp，高度跟随主窗——这是 Subwindow 的既定行为，
 * 不要试图覆盖。
 */
@Composable
fun TimerSubwindow(
    state: TimerState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAddMinute: () -> Unit,
    onDismiss: () -> Unit,
) {
    Subwindow {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = if (state == TimerState.Finished) "时间到" else "计时中",
                style = PicoTheme.typography.titleLarge,
                color = PicoTheme.colorScheme.labelPrimary,
            )

            Box(
                modifier = Modifier.size(RING_SIZE_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxSize(),
                )
                Text(
                    text = formatMmSs(state.remainingOrZero),
                    style = PicoTheme.typography.displayMedium,
                    color = PicoTheme.colorScheme.labelPrimary,
                    textAlign = TextAlign.Center,
                )
            }

            when (state) {
                is TimerState.Running -> ButtonChip(
                    label = { Text("暂停") },
                    onClick = onPause,
                )

                is TimerState.Paused -> ButtonChip(
                    label = { Text("继续") },
                    onClick = onResume,
                )

                TimerState.Finished -> Text(
                    text = "该看看锅里了",
                    style = PicoTheme.typography.bodyLarge,
                    color = PicoTheme.colorScheme.labelSecondary,
                )

                TimerState.Idle -> Unit
            }

            ButtonChip(
                label = { Text("+${TIMER_ADD_SECONDS / 60}分钟") },
                onClick = onAddMinute,
            )

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("关闭计时器")
            }
        }
    }
}
