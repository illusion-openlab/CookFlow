package tech.illusion.cookflow.ui.detail

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import tech.illusion.cookflow.data.AssetImageLoader
import tech.illusion.cookflow.domain.Recipe
import tech.illusion.cookflow.domain.formatApproxMinutes
import tech.illusion.cookflow.ui.theme.CookFlowDimens
import com.pico.spatial.ui.design.Badge
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.Divider
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    recipe: Recipe,
    imageLoader: AssetImageLoader,
    onStartCooking: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hero = remember(recipe.heroAsset) { imageLoader.load(recipe.heroAsset) }
    var tipsExpanded by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()

    Column(modifier = modifier.fillMaxSize().padding(CookFlowDimens.screenPadding)) {
        ButtonChip(label = { Text("← 返回") }, onClick = onBack)

        // 可滚动的内容区。主行动按钮不在里面——见下方说明。
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Spacer(modifier = Modifier.height(4.dp))

        if (hero != null) {
            Image(
                bitmap = hero,
                contentDescription = recipe.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CookFlowDimens.heroImageHeight)
                    .clip(RoundedCornerShape(20.dp)),
            )
        }

        Text(
            text = recipe.name,
            style = PicoTheme.typography.headlineLarge,
            color = PicoTheme.colorScheme.labelPrimary,
        )

        if (recipe.brief.isNotBlank()) {
            Text(
                text = recipe.brief,
                style = PicoTheme.typography.bodyLarge,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        Text(
            text = buildMetaLine(recipe),
            style = PicoTheme.typography.titleMedium,
            color = PicoTheme.colorScheme.labelPrimary,
        )

        if (recipe.hasLongWait) {
            // longWait 步骤不计入预计时长，必须单独告知，否则用户会以为半小时能吃上
            Text(
                text = "注意：这道菜含长时间等待的步骤（如冷藏过夜），需提前准备",
                style = PicoTheme.typography.bodyMedium,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        Divider()

        Text(
            text = "原料",
            style = PicoTheme.typography.titleLarge,
            color = PicoTheme.colorScheme.labelPrimary,
        )

        if (recipe.amounts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                recipe.amounts.forEach { ingredient ->
                    Text(
                        text = if (ingredient.amount.isBlank()) {
                            ingredient.name
                        } else {
                            "${ingredient.name}　${ingredient.amount}"
                        },
                        style = PicoTheme.typography.bodyLarge,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                }
            }
        } else {
            // 24% 的菜谱没有「## 计算」章节，退回展示原料清单
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recipe.tools.forEach { tool ->
                    Badge { Text(text = tool, style = PicoTheme.typography.labelSmall) }
                }
            }
        }

        if (recipe.tips.isNotEmpty()) {
            Divider()
            ButtonChip(
                label = { Text(if (tipsExpanded) "收起小贴士" else "展开小贴士（${recipe.tips.size}）") },
                onClick = { tipsExpanded = !tipsExpanded },
            )
            if (tipsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recipe.tips.forEach { tip ->
                        Text(
                            text = "· $tip",
                            style = PicoTheme.typography.bodyMedium,
                            color = PicoTheme.colorScheme.labelSecondary,
                        )
                    }
                }
            }
        }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // 「开始烹饪」固定在底部，不随内容滚动。
        // 实测放在滚动区内时会被面板底边裁掉——主行动按钮首屏不可见是缺陷。
        Button(
            onClick = onStartCooking,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
                .height(CookFlowDimens.navButtonHeight),
        ) {
            Text(text = "开始烹饪", style = PicoTheme.typography.titleLarge)
        }
    }
}

private fun buildMetaLine(recipe: Recipe): String = buildString {
    append("难度 ")
    append("★".repeat(recipe.difficulty.coerceIn(1, 5)))
    recipe.calories?.let {
        append(" · ")
        append("${it.toInt()} 大卡")
    }
    append(" · 共${recipe.steps.size}步 · ")
    append(formatApproxMinutes(recipe.totalSeconds))
}
