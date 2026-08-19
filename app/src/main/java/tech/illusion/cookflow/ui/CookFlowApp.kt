package tech.illusion.cookflow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import tech.illusion.cookflow.data.AssetImageLoader
import tech.illusion.cookflow.data.RecipeJsonLoader
import tech.illusion.cookflow.data.RecipeRepository
import tech.illusion.cookflow.domain.CookingSession
import tech.illusion.cookflow.ui.about.AboutSheet
import tech.illusion.cookflow.ui.browse.BrowseScreen
import tech.illusion.cookflow.ui.cooking.CookingScreen
import tech.illusion.cookflow.ui.detail.DetailScreen
import tech.illusion.cookflow.ui.done.DoneScreen
import tech.illusion.cookflow.ui.nav.NavState
import tech.illusion.cookflow.ui.nav.Route
import tech.illusion.cookflow.ui.theme.CookFlowDimens
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.CircularProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface LoadState {
    data object Loading : LoadState
    data class Ready(val repository: RecipeRepository) : LoadState
    data class Failed(val message: String) : LoadState
}

@Composable
fun CookFlowApp() {
    val context = LocalContext.current
    val assets = context.assets
    var reloadToken by remember { mutableIntStateOf(0) }

    val imageLoader = remember(assets) { AssetImageLoader(assets) }
    DisposableEffect(imageLoader) {
        // 容器关闭时释放解码出的位图缓存
        onDispose { imageLoader.clear() }
    }

    val state by produceState<LoadState>(LoadState.Loading, assets, reloadToken) {
        value = LoadState.Loading
        value = withContext(Dispatchers.IO) {
            runCatching { RecipeJsonLoader(assets).load() }
                .fold(
                    onSuccess = { LoadState.Ready(RecipeRepository(it)) },
                    onFailure = { LoadState.Failed(it.message ?: "菜谱数据读取失败") },
                )
        }
    }

    when (val current = state) {
        LoadState.Loading -> CenteredMessage {
            CircularProgressIndicator()
            Text(
                text = "正在准备菜谱…",
                style = PicoTheme.typography.bodyLarge,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        is LoadState.Failed -> CenteredMessage {
            Text(
                text = "菜谱数据加载失败",
                style = PicoTheme.typography.headlineMedium,
                color = PicoTheme.colorScheme.labelPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = current.message,
                style = PicoTheme.typography.bodyMedium,
                color = PicoTheme.colorScheme.labelSecondary,
                textAlign = TextAlign.Center,
            )
            Button(onClick = { reloadToken += 1 }) { Text("重试") }
        }

        is LoadState.Ready -> CookFlowContent(current.repository, imageLoader)
    }
}

@Composable
private fun CenteredMessage(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(CookFlowDimens.screenPadding),
        ) { content() }
    }
}

@Composable
private fun CookFlowContent(
    repository: RecipeRepository,
    imageLoader: AssetImageLoader,
) {
    val nav = remember { NavState() }
    var showAbout by remember { mutableStateOf(false) }

    when (val route = nav.current) {
        Route.Browse -> BrowseScreen(
            repository = repository,
            imageLoader = imageLoader,
            onOpenRecipe = { nav.openDetail(it) },
            onShowAbout = { showAbout = true },
        )

        is Route.Detail -> {
            val recipe = repository.byId(route.recipeId)
            if (recipe == null) {
                // 数据与导航不一致时不崩溃，退回列表
                nav.backToBrowse()
            } else {
                DetailScreen(
                    recipe = recipe,
                    imageLoader = imageLoader,
                    onStartCooking = { nav.startCooking(recipe.id) },
                    onBack = { nav.back() },
                )
            }
        }

        is Route.Cooking -> {
            val recipe = repository.byId(route.recipeId)
            if (recipe == null) {
                nav.backToBrowse()
            } else {
                val scope = rememberCoroutineScope()
                val session = remember(recipe.id) { CookingSession(recipe, scope) }
                DisposableEffect(session) {
                    // 硬规则：起了协程就必须有配对清理
                    onDispose { session.dispose() }
                }
                CookingScreen(
                    session = session,
                    imageLoader = imageLoader,
                    onFinish = { elapsed -> nav.finish(recipe.id, elapsed) },
                    onBack = { nav.back() },
                )
            }
        }

        is Route.Done -> {
            val recipe = repository.byId(route.recipeId)
            if (recipe == null) {
                nav.backToBrowse()
            } else {
                DoneScreen(
                    recipe = recipe,
                    elapsedSeconds = route.elapsedSeconds,
                    imageLoader = imageLoader,
                    onCookAgain = { nav.startCooking(recipe.id) },
                    onBackToBrowse = { nav.backToBrowse() },
                )
            }
        }
    }

    if (showAbout) {
        AboutSheet(onDismiss = { showAbout = false })
    }
}
