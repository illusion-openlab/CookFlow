package tech.illusion.cookflow.ui.done

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tech.illusion.cookflow.data.AssetImageLoader
import tech.illusion.cookflow.domain.Recipe
import tech.illusion.cookflow.domain.formatMmSs
import tech.illusion.cookflow.ui.theme.CookFlowDimens
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text

@Composable
fun DoneScreen(
    recipe: Recipe,
    elapsedSeconds: Int,
    imageLoader: AssetImageLoader,
    onCookAgain: () -> Unit,
    onBackToBrowse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hero = remember(recipe.heroAsset) { imageLoader.load(recipe.heroAsset) }

    Box(
        modifier = modifier.fillMaxSize().padding(CookFlowDimens.screenPadding),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = "完成",
                style = PicoTheme.typography.displayLarge,
                color = PicoTheme.colorScheme.labelPrimary,
            )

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
                textAlign = TextAlign.Center,
            )

            // 「实际用时」是墙钟时长，与详情页的「预计时长」是不同的东西
            Text(
                text = "实际用时 ${formatMmSs(elapsedSeconds)} · 共${recipe.steps.size}步",
                style = PicoTheme.typography.titleMedium,
                color = PicoTheme.colorScheme.labelSecondary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Button(
                    onClick = onCookAgain,
                    modifier = Modifier.weight(1f).height(CookFlowDimens.navButtonHeight),
                ) {
                    Text(text = "再做一次", style = PicoTheme.typography.titleLarge)
                }
                Button(
                    onClick = onBackToBrowse,
                    modifier = Modifier.weight(1f).height(CookFlowDimens.navButtonHeight),
                ) {
                    Text(text = "回到菜谱库", style = PicoTheme.typography.titleLarge)
                }
            }
        }
    }
}
