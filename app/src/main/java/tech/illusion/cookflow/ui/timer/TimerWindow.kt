package tech.illusion.cookflow.ui.timer

import android.os.Bundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import tech.illusion.cookflow.data.TimerAlarm
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tech.illusion.cookflow.domain.KitchenTimer
import tech.illusion.cookflow.domain.TIMER_DEFAULT_SECONDS
import tech.illusion.cookflow.domain.TIMER_FINE_STEP_SECONDS
import tech.illusion.cookflow.domain.TIMER_STEP_SECONDS
import tech.illusion.cookflow.domain.TimerState
import tech.illusion.cookflow.domain.formatMmSs
import tech.illusion.cookflow.domain.isAdjustable
import tech.illusion.cookflow.domain.progress
import tech.illusion.cookflow.domain.remainingOrZero
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.CircularProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator

/** 计时器窗口的 WindowContainer id，需与 AndroidManifest 中的声明一致。 */
const val TIMER_WINDOW_ID = "CookFlowTimerWindow"

/** Bundle key：预填秒数。 */
const val TIMER_ARG_SECONDS = "seconds"

/** Bundle key：这个计时器是给哪一步用的，仅作标签显示。 */
const val TIMER_ARG_LABEL = "label"

private const val RING_SIZE_DP = 220
private const val FIVE_MINUTES = 5 * 60
private const val MILLIS_PER_SECOND = 1_000L

/**
 * 一个独立窗口 = 一个计时器。
 *
 * 每次从烹饪页点计时器按钮都会开一个新窗口，因此可以同时跑多个计时器
 * （饭在焖、菜在炒），而且它们不随步骤切换消失——窗口的生命周期与
 * 烹饪页的路由完全无关。
 */
@Composable
fun TimerWindow(bundle: Bundle? = null) {
    val prefill = bundle?.getInt(TIMER_ARG_SECONDS, TIMER_DEFAULT_SECONDS)
        ?: TIMER_DEFAULT_SECONDS
    val label = bundle?.getString(TIMER_ARG_LABEL).orEmpty()

    val spatialNavigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val timer = remember(prefill) { KitchenTimer(prefill, scope) }
    DisposableEffect(timer) {
        // 硬规则：起了协程就必须有配对清理
        onDispose { timer.dispose() }
    }
    val state by timer.state.collectAsState()

    val assets = LocalContext.current.assets
    val alarm = remember(assets) { TimerAlarm(assets) }
    DisposableEffect(alarm) {
        // 硬规则：MediaPlayer 必须释放，否则窗口关了声音还在响
        onDispose { alarm.stop() }
    }

    // 计时归零就响铃。厨房有噪音、人可能背对面板，视觉提示不够。
    // 超过 MAX_RING_SECONDS 自动停，避免用户走开后一直吵。
    val finished = state is TimerState.Finished
    LaunchedEffect(finished) {
        if (!finished) {
            alarm.stop()
            return@LaunchedEffect
        }
        alarm.start()
        delay(TimerAlarm.MAX_RING_SECONDS * MILLIS_PER_SECOND)
        alarm.stop()
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = state.headline(),
            style = PicoTheme.typography.titleLarge,
            color = PicoTheme.colorScheme.labelPrimary,
        )

        if (label.isNotBlank()) {
            Text(
                text = label,
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
                textAlign = TextAlign.Center,
            )
        }

        Box(modifier = Modifier.size(RING_SIZE_DP.dp), contentAlignment = Alignment.Center) {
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

        // 时长可调：预填只是建议值，火力和锅具不同结果差很多。
        // 顺序按使用频率排：秒级微调最常用（爆香、焯水），5 分钟级最少用。
        // 每对「减」在前、「加」在后，与数轴方向一致。
        if (state.isAdjustable) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ButtonChip(
                        label = { Text("−10秒") },
                        onClick = { timer.adjust(-TIMER_FINE_STEP_SECONDS) },
                    )
                    ButtonChip(
                        label = { Text("+10秒") },
                        onClick = { timer.adjust(TIMER_FINE_STEP_SECONDS) },
                    )
                    ButtonChip(
                        label = { Text("−1分") },
                        onClick = { timer.adjust(-TIMER_STEP_SECONDS) },
                    )
                    ButtonChip(
                        label = { Text("+1分") },
                        onClick = { timer.adjust(TIMER_STEP_SECONDS) },
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ButtonChip(
                        label = { Text("−5分") },
                        onClick = { timer.adjust(-FIVE_MINUTES) },
                    )
                    ButtonChip(
                        label = { Text("+5分") },
                        onClick = { timer.adjust(FIVE_MINUTES) },
                    )
                }
            }
        }

        when (state) {
            is TimerState.Ready -> PrimaryAction("开始计时") { timer.start() }
            is TimerState.Running -> PrimaryAction("暂停") { timer.pause() }
            is TimerState.Paused -> PrimaryAction("继续") { timer.resume() }
            TimerState.Finished -> {
                Text(
                    text = "该看看锅里了",
                    style = PicoTheme.typography.bodyLarge,
                    color = PicoTheme.colorScheme.labelPrimary,
                    textAlign = TextAlign.Center,
                )
                PrimaryAction("再计 1 分钟") { alarm.stop(); timer.restart() }
            }
            TimerState.Idle -> Unit
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state !is TimerState.Ready) {
                ButtonChip(label = { Text("重新设定") }, onClick = { alarm.stop(); timer.reset() })
            }
            // 关掉这个计时器窗口。无参 closeWindowContainer() 关的是当前容器，
            // 这也是唯一能关掉自身的方式（见 SDK 的 open-or-close 文档）。
            ButtonChip(
                label = { Text("关闭") },
                onClick = {
                    alarm.stop()
                    spatialNavigator.closeWindowContainer()
                },
            )
        }
    }
}

@Composable
private fun PrimaryAction(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(text = label, style = PicoTheme.typography.titleMedium)
    }
}

private fun TimerState.headline(): String = when (this) {
    TimerState.Idle -> "计时器"
    is TimerState.Ready -> "设定时间"
    is TimerState.Running -> "计时中"
    is TimerState.Paused -> "已暂停"
    TimerState.Finished -> "时间到"
}
