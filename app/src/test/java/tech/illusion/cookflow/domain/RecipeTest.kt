package tech.illusion.cookflow.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeTest {

    private fun recipe(
        amounts: List<Ingredient> = listOf(
            Ingredient("鸡胸肉", "300g"),
            Ingredient("花生", "50g"),
            Ingredient("干辣椒", "10g"),
            Ingredient("葱", "2根"),
        ),
        tools: List<String> = listOf("鸡胸肉", "花生", "干辣椒", "葱"),
        totalSeconds: Int = 2100,
    ) = Recipe(
        id = "meat_dish__abc1234567",
        name = "宫保鸡丁",
        category = "meat_dish",
        brief = "经典川菜",
        difficulty = 3,
        calories = 385.0,
        tools = tools,
        amounts = amounts,
        steps = listOf(
            Step(1, "切鸡肉", null, false, null),
            Step(2, "炒 3 分钟", 180, false, null),
        ),
        tips = emptyList(),
        heroAsset = "images/hero/meat_dish__abc1234567.webp",
        thumbAsset = "images/thumb/meat_dish__abc1234567.webp",
        totalSeconds = totalSeconds,
        hasLongWait = false,
    )

    @Test
    fun `summary keeps only the first three ingredients`() {
        assertEquals(listOf("鸡胸肉", "花生", "干辣椒"), recipe().toSummary().topIngredients)
    }

    @Test
    fun `summary falls back to tools when amounts are missing`() {
        // 24% 的菜谱没有「## 计算」章节
        val summary = recipe(amounts = emptyList()).toSummary()
        assertEquals(listOf("鸡胸肉", "花生", "干辣椒"), summary.topIngredients)
    }

    @Test
    fun `summary tolerates fewer than three ingredients`() {
        val summary = recipe(amounts = listOf(Ingredient("盐", "1g")), tools = listOf("盐")).toSummary()
        assertEquals(listOf("盐"), summary.topIngredients)
    }

    @Test
    fun `summary rounds total seconds up to minutes`() {
        assertEquals(35, recipe(totalSeconds = 2100).toSummary().totalMinutes)
        assertEquals(1, recipe(totalSeconds = 1).toSummary().totalMinutes)
        assertEquals(2, recipe(totalSeconds = 61).toSummary().totalMinutes)
    }

    @Test
    fun `summary carries step count and thumbnail`() {
        val summary = recipe().toSummary()
        assertEquals(2, summary.stepCount)
        assertEquals("images/thumb/meat_dish__abc1234567.webp", summary.thumbAsset)
    }
}
