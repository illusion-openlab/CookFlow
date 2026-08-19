package tech.illusion.cookflow.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tech.illusion.cookflow.data.AssetImageLoader
import tech.illusion.cookflow.data.RecipeRepository
import tech.illusion.cookflow.ui.theme.CookFlowDimens
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.ScrollIndicator
import com.pico.spatial.ui.design.SearchField
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TitleBar

private const val ALL_CATEGORIES = ""

@Composable
fun BrowseScreen(
    repository: RecipeRepository,
    imageLoader: AssetImageLoader,
    onOpenRecipe: (String) -> Unit,
    onShowAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ALL_CATEGORIES) }

    val results = remember(query, category, repository) {
        val base = if (query.isBlank()) repository.all else repository.search(query)
        if (category == ALL_CATEGORIES) {
            base
        } else {
            val allowed = repository.byCategory(category).map { it.id }.toSet()
            base.filter { it.id in allowed }
        }
    }

    val gridState = rememberLazyGridState()

    Column(modifier = modifier.fillMaxSize()) {
        TitleBar(title = { Text("CookFlow") })

        Column(
            modifier = Modifier.padding(
                horizontal = CookFlowDimens.screenPadding,
                vertical = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SearchField(
                value = query,
                onValueChange = { query = it },
                onSearch = {},
                placeholder = { Text("搜菜名或食材，比如「土豆」") },
                modifier = Modifier.fillMaxWidth(),
            )

            // 分类栏只显示菜谱数 >= 5 的类目：早餐只剩 1 道、调料 3 道，
            // 展示出来是产品缺陷（spec §5.2）
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ButtonChip(
                    label = { Text("全部") },
                    onClick = { category = ALL_CATEGORIES },
                )
                repository.visibleCategories.forEach { bucket ->
                    ButtonChip(
                        label = { Text("${bucket.label} ${bucket.count}") },
                        onClick = { category = bucket.key },
                    )
                }
                ButtonChip(label = { Text("关于") }, onClick = onShowAbout)
            }
        }

        if (results.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "没找到「$query」",
                        style = PicoTheme.typography.headlineSmall,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                    Text(
                        text = "试试搜「土豆」「鸡蛋」或「红烧」",
                        style = PicoTheme.typography.bodyMedium,
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = CookFlowDimens.cardWidth),
                    state = gridState,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = CookFlowDimens.screenPadding,
                        vertical = 8.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(CookFlowDimens.gridSpacing),
                    verticalArrangement = Arrangement.spacedBy(CookFlowDimens.gridSpacing),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(results, key = { it.id }) { summary ->
                        RecipeCard(
                            summary = summary,
                            imageLoader = imageLoader,
                            onClick = { onOpenRecipe(summary.id) },
                        )
                    }
                }
                ScrollIndicator(
                    state = gridState,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }
    }
}
