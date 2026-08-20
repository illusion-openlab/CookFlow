package tech.illusion.cookflow.ui.detail

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.pico.spatial.ui.design.Badge
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.Divider
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.ScrollIndicator
import com.pico.spatial.ui.design.Text
import tech.illusion.cookflow.data.AssetImageLoader
import tech.illusion.cookflow.domain.Recipe
import tech.illusion.cookflow.domain.Step
import tech.illusion.cookflow.domain.formatApproxMinutes
import tech.illusion.cookflow.domain.formatStepDuration
import tech.illusion.cookflow.ui.theme.CookFlowDimens

private val SECTION_GAP = 20.dp
private val STEP_NUMBER_WIDTH = 28.dp
private const val MAX_STARS = 5

/**
 * 菜谱详情页。
 *
 * 用 `LazyColumn` 而不是 `verticalScroll`：SpatialUI 的 `ScrollIndicator`
 * 只接受 `LazyListState` 等状态，不接受 `rememberScrollState()` 的
 * `ScrollState`。指示器在这里是必需的而非装饰——**用户曾因为看不出下面还有
 * 内容而以为详情页只有原料、没有步骤**。
 *
 * 「开始烹饪」固定在底部不随内容滚动：放在滚动区内会被面板底边裁掉，
 * 主行动按钮首屏不可见是缺陷。
 */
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
    val listState = rememberLazyListState()


    Column(modifier = modifier.fillMaxSize().padding(CookFlowDimens.screenPadding)) {
        ButtonChip(label = { Text("← 返回") }, onClick = onBack)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(end = 24.dp),
                verticalArrangement = Arrangement.spacedBy(SECTION_GAP),
            ) {
                if (hero != null) {
                    item {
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
                }

                item {
                    Text(
                        text = recipe.name,
                        style = PicoTheme.typography.headlineLarge,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                }

                if (recipe.brief.isNotBlank()) {
                    item {
                        Text(
                            text = recipe.brief,
                            style = PicoTheme.typography.bodyLarge,
                            color = PicoTheme.colorScheme.labelSecondary,
                        )
                    }
                }

                item {
                    Text(
                        text = buildMetaLine(recipe),
                        style = PicoTheme.typography.titleMedium,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                }

                if (recipe.hasLongWait) {
                    item {
                        // longWait 步骤不计入预计时长，必须单独告知，
                        // 否则用户会以为半小时就能吃上
                        Text(
                            text = "注意：这道菜含长时间等待的步骤（如冷藏过夜），需提前准备",
                            style = PicoTheme.typography.bodyMedium,
                            color = PicoTheme.colorScheme.labelSecondary,
                        )
                    }
                }

                item { Divider() }

                item {
                    Text(
                        text = "原料",
                        style = PicoTheme.typography.titleLarge,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                }

                if (recipe.amounts.isNotEmpty()) {
                    items(recipe.amounts.size) { position ->
                        val ingredient = recipe.amounts[position]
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
                } else {
                    // 少数菜谱没有「## 计算」章节，退回展示原料清单
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            recipe.tools.forEach { tool ->
                                Badge {
                                    Text(text = tool, style = PicoTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                item { Divider() }

                // 步骤预览：用户需要先看完整流程再决定要不要动手。
                // 不截断任何步骤正文——「大概要做什么」正是他滑到这里想知道的。
                item {
                    Text(
                        text = "步骤（共${recipe.steps.size}步）",
                        style = PicoTheme.typography.titleLarge,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                }

                items(recipe.steps.size) { position ->
                    StepPreviewRow(recipe.steps[position])
                }

                if (recipe.tips.isNotEmpty()) {
                    item { Divider() }
                    item {
                        ButtonChip(
                            label = {
                                Text(
                                    if (tipsExpanded) {
                                        "收起小贴士"
                                    } else {
                                        "展开小贴士（${recipe.tips.size}）"
                                    }
                                )
                            },
                            onClick = { tipsExpanded = !tipsExpanded },
                        )
                    }
                    if (tipsExpanded) {
                        items(recipe.tips.size) { position ->
                            Text(
                                text = "· ${recipe.tips[position]}",
                                style = PicoTheme.typography.bodyMedium,
                                color = PicoTheme.colorScheme.labelSecondary,
                            )
                        }
                    }
                }
            }

            ScrollIndicator(state = listState, alignment = Alignment.CenterEnd)
        }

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

/**
 * 详情页里的一条步骤预览。
 *
 * 与 Cooking 页的 StepCard 刻意不同：这里是「扫一遍全流程」，用小一号的
 * 字号、不配步骤图；Cooking 页才是一步一屏的特大字 + 配图。
 */
@Composable
private fun StepPreviewRow(step: Step, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "${step.index}",
            style = PicoTheme.typography.titleMedium,
            color = PicoTheme.colorScheme.labelSecondary,
            modifier = Modifier.width(STEP_NUMBER_WIDTH),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = step.text,
                style = PicoTheme.typography.bodyLarge,
                color = PicoTheme.colorScheme.labelPrimary,
            )
            step.previewMarker()?.let { marker ->
                Text(
                    text = marker,
                    style = PicoTheme.typography.labelSmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
            }
        }
    }
}

/** 时长/长等待标记；两者都没有时返回 null，不占行。 */
private fun Step.previewMarker(): String? = when {
    longWait -> "需长时间等待"
    durationSeconds != null -> "⏱ " + formatStepDuration(durationSeconds)
    else -> null
}

private fun buildMetaLine(recipe: Recipe): String = buildString {
    append("难度 ")
    append("★".repeat(recipe.difficulty.coerceIn(1, MAX_STARS)))
    recipe.calories?.let {
        append(" · ")
        append("${it.toInt()} 大卡")
    }
    append(" · 共${recipe.steps.size}步 · ")
    append(formatApproxMinutes(recipe.totalSeconds))
}
