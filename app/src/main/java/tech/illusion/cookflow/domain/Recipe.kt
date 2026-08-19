package tech.illusion.cookflow.domain

import kotlin.math.ceil

/** 一种原料及其用量。用量可能为空串——上游数据里有 24% 的菜谱没有用量章节。 */
data class Ingredient(val name: String, val amount: String)

/**
 * 一个烹饪步骤。
 *
 * @param index 1-based，与界面上的「第 N 步」一致
 * @param durationSeconds 可解析出的时长；null 表示这步没有明确时间
 * @param longWait 过夜/超长等待。为 true 时**不得启动前台计时器**
 * @param imageAsset assets 内相对路径；null 表示这步没有配图（69% 的步骤如此）
 */
data class Step(
    val index: Int,
    val text: String,
    val durationSeconds: Int?,
    val longWait: Boolean,
    val imageAsset: String?,
)

data class Recipe(
    val id: String,
    val name: String,
    val category: String,
    val brief: String,
    val difficulty: Int,
    val calories: Double?,
    val tools: List<String>,
    val amounts: List<Ingredient>,
    val steps: List<Step>,
    val tips: List<String>,
    val heroAsset: String?,
    val thumbAsset: String?,
    val totalSeconds: Int,
    val hasLongWait: Boolean,
)

/** 列表页用的投影。不持久化，由 Recipe 在内存中算出。 */
data class RecipeSummary(
    val id: String,
    val name: String,
    val difficulty: Int,
    val stepCount: Int,
    val totalMinutes: Int,
    val topIngredients: List<String>,
    val thumbAsset: String?,
)

private const val SUMMARY_INGREDIENT_COUNT = 3
private const val SECONDS_PER_MINUTE = 60

fun Recipe.toSummary(): RecipeSummary {
    // amounts 更精确（带用量），但 24% 的菜谱没有该章节，退回 tools
    val names = if (amounts.isNotEmpty()) amounts.map { it.name } else tools
    return RecipeSummary(
        id = id,
        name = name,
        difficulty = difficulty,
        stepCount = steps.size,
        totalMinutes = ceil(totalSeconds.toDouble() / SECONDS_PER_MINUTE).toInt(),
        topIngredients = names.take(SUMMARY_INGREDIENT_COUNT),
        thumbAsset = thumbAsset,
    )
}
