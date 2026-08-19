package tech.illusion.cookflow.ui.cooking

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import tech.illusion.cookflow.data.AssetImageLoader
import tech.illusion.cookflow.domain.Step
import tech.illusion.cookflow.domain.formatStepDuration
import tech.illusion.cookflow.ui.theme.CookFlowDimens
import com.pico.spatial.ui.design.Badge
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.ScrollIndicator
import com.pico.spatial.ui.design.Text

/**
 * 一屏一步。
 *
 * 正文用 displaySmall 而非 bodyLarge：观看距离约 1.5 米，Body 级字号读不清。
 * 正文区可滚动且**不截断**——1% 的步骤超过 120 字（最长 417 字），
 * 做饭时看不到后半句是功能缺陷（spec §8.3）。
 */
@Composable
fun StepCard(
    step: Step,
    imageLoader: AssetImageLoader,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(step.imageAsset) { imageLoader.load(step.imageAsset) }
    // 用 LazyColumn 而不是 verticalScroll：SpatialUI 的 ScrollIndicator 只接受
    // LazyListState / LazyGridState / LazyStaggeredGridState / ScrollIndicatorState，
    // 不接受 rememberScrollState() 的 ScrollState。滚动指示器必须留着——
    // 用户得知道下面还有没读完的正文。
    val scroll = rememberLazyListState()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            step.durationSeconds?.let { seconds ->
                if (!step.longWait) {
                    Badge {
                        Text(
                            text = "⏱ ${formatStepDuration(seconds)}",
                            style = PicoTheme.typography.labelLarge,
                        )
                    }
                }
            }
            if (step.longWait) {
                Badge {
                    Text(
                        text = "需长时间等待",
                        style = PicoTheme.typography.labelLarge,
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            LazyColumn(state = scroll, modifier = Modifier.fillMaxWidth()) {
                item {
                    Text(
                        text = step.text,
                        style = PicoTheme.typography.displaySmall,
                        color = PicoTheme.colorScheme.labelPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 24.dp),
                    )
                }
            }
            ScrollIndicator(state = scroll, alignment = Alignment.CenterEnd)
        }

        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CookFlowDimens.stepImageHeight)
                    .clip(RoundedCornerShape(16.dp)),
            )
        }
    }
}
