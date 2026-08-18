package com.illusion.cookflow.ui.browse

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.illusion.cookflow.data.AssetImageLoader
import com.illusion.cookflow.domain.RecipeSummary
import com.illusion.cookflow.ui.theme.CookFlowDimens
import com.pico.spatial.ui.design.Badge
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import androidx.compose.foundation.shape.RoundedCornerShape

private const val CARD_CORNER = 16
private const val MAX_STARS = 5

/**
 * 菜谱卡片。181 道菜全部有成品图，因此只有一种形态（spec §2.4）。
 *
 * 图片区高度固定（CookFlowDimens.cardImageHeight）：不同原图比例差异很大，
 * 不固定会让网格参差不齐。
 */
@Composable
fun RecipeCard(
    summary: RecipeSummary,
    imageLoader: AssetImageLoader,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(summary.thumbAsset) { imageLoader.load(summary.thumbAsset) }

    Column(
        modifier = modifier
            .width(CookFlowDimens.cardWidth)
            .clip(RoundedCornerShape(CARD_CORNER.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(CookFlowDimens.cardImageHeight)
                .clip(RoundedCornerShape(CARD_CORNER.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = summary.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                // 缺图防御：不显示破图，只留一块干净的底
                Text(
                    text = summary.name.take(1),
                    style = PicoTheme.typography.displaySmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
            }
        }

        Text(
            text = summary.name,
            style = PicoTheme.typography.titleLarge,
            color = PicoTheme.colorScheme.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "★".repeat(summary.difficulty.coerceIn(1, MAX_STARS)),
                style = PicoTheme.typography.labelMedium,
                color = PicoTheme.colorScheme.labelSecondary,
            )
            Text(
                text = "${summary.stepCount}步 · 约${summary.totalMinutes}分钟",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Badge 而不是 Chip：食材标签不可点击，Chip 的三个变体全是交互式的
            summary.topIngredients.forEach { ingredient ->
                Badge { Text(text = ingredient, style = PicoTheme.typography.labelSmall) }
            }
        }
    }
}
