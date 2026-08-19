package tech.illusion.cookflow.data

import tech.illusion.cookflow.domain.Recipe
import tech.illusion.cookflow.domain.RecipeSummary
import tech.illusion.cookflow.domain.toSummary

/**
 * 类目菜谱数低于此值就不在分类栏里显示。
 *
 * 「只收录有图菜谱」的筛选把 breakfast 从 25 道砍到 1 道、condiment 从 9 砍到 3。
 * 一个做饭应用的「早餐」分类里只有一道菜是明显的产品缺陷，隐藏比展示更诚实。
 * 被隐藏类目的菜仍可通过搜索找到（spec §5.2）。
 */
const val MIN_CATEGORY_SIZE = 5

data class CategoryBucket(val key: String, val label: String, val count: Int)

private val CATEGORY_LABELS = mapOf(
    "meat_dish" to "荤菜",
    "vegetable_dish" to "素菜",
    "staple" to "主食",
    "aquatic" to "水产",
    "soup" to "汤羹",
    "dessert" to "甜点",
    "drink" to "饮品",
    "breakfast" to "早餐",
    "semi-finished" to "半成品",
    "condiment" to "调料",
)

/**
 * 181 道菜常驻内存，搜索就是列表过滤——不需要数据库，也就没有中文分词问题。
 */
class RecipeRepository(private val recipes: List<Recipe>) {

    private val byIdIndex: Map<String, Recipe> = recipes.associateBy { it.id }

    val all: List<RecipeSummary> = recipes.map { it.toSummary() }

    val visibleCategories: List<CategoryBucket> = recipes
        .groupingBy { it.category }
        .eachCount()
        .filter { (_, count) -> count >= MIN_CATEGORY_SIZE }
        .map { (key, count) -> CategoryBucket(key, CATEGORY_LABELS[key] ?: key, count) }
        .sortedByDescending { it.count }

    /**
     * 菜名命中排在食材命中之前——用户搜「土豆」时，「土豆炖排骨」
     * 比只是用到土豆的「地三鲜」更可能是他想要的。
     */
    fun search(query: String): List<RecipeSummary> {
        val needle = query.trim()
        if (needle.isEmpty()) return all

        val nameHits = mutableListOf<Recipe>()
        val ingredientHits = mutableListOf<Recipe>()
        for (recipe in recipes) {
            when {
                recipe.name.contains(needle, ignoreCase = true) -> nameHits += recipe
                recipe.matchesIngredient(needle) -> ingredientHits += recipe
            }
        }
        return (nameHits + ingredientHits).map { it.toSummary() }
    }

    fun byCategory(category: String): List<RecipeSummary> =
        recipes.filter { it.category == category }.map { it.toSummary() }

    fun byId(id: String): Recipe? = byIdIndex[id]

    private fun Recipe.matchesIngredient(needle: String): Boolean =
        tools.any { it.contains(needle, ignoreCase = true) } ||
            amounts.any { it.name.contains(needle, ignoreCase = true) }
}
