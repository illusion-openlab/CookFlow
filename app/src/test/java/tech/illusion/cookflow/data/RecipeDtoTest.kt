package tech.illusion.cookflow.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeDtoTest {

    private val oneRecipe = """
    [{"id":"meat_dish__abc1234567","name":"宫保鸡丁","cat":"meat_dish",
      "brief":"经典川菜","diff":3,"cal":385.0,
      "tools":["鸡胸肉","花生"],
      "amounts":[{"n":"鸡胸肉","w":"300g"},{"n":"花生","w":"50g"}],
      "steps":[
        {"t":"切鸡肉丁","d":null,"lw":false,"img":null},
        {"t":"小火翻炒 3 分钟","d":180,"lw":false,"img":"step/meat_dish__abc1234567_2.webp"}],
      "tips":["火候是关键"],
      "hero":"hero/meat_dish__abc1234567.webp",
      "thumb":"thumb/meat_dish__abc1234567.webp",
      "total":900,"longWait":false}]
    """.trimIndent()

    @Test
    fun `parses all scalar fields`() {
        val recipe = RecipeDto.parseAll(oneRecipe).single()
        assertEquals("meat_dish__abc1234567", recipe.id)
        assertEquals("宫保鸡丁", recipe.name)
        assertEquals("meat_dish", recipe.category)
        assertEquals("经典川菜", recipe.brief)
        assertEquals(3, recipe.difficulty)
        assertEquals(385.0, recipe.calories!!, 0.001)
        assertEquals(900, recipe.totalSeconds)
        assertEquals(false, recipe.hasLongWait)
    }

    @Test
    fun `prefixes asset paths with images directory`() {
        val recipe = RecipeDto.parseAll(oneRecipe).single()
        assertEquals("images/hero/meat_dish__abc1234567.webp", recipe.heroAsset)
        assertEquals("images/thumb/meat_dish__abc1234567.webp", recipe.thumbAsset)
        assertEquals("images/step/meat_dish__abc1234567_2.webp", recipe.steps[1].imageAsset)
    }

    @Test
    fun `assigns one based step indices`() {
        val steps = RecipeDto.parseAll(oneRecipe).single().steps
        assertEquals(1, steps[0].index)
        assertEquals(2, steps[1].index)
    }

    @Test
    fun `maps null duration and null image`() {
        val first = RecipeDto.parseAll(oneRecipe).single().steps.first()
        assertNull(first.durationSeconds)
        assertNull(first.imageAsset)
        assertEquals(180, RecipeDto.parseAll(oneRecipe).single().steps[1].durationSeconds)
    }

    @Test
    fun `parses ingredients and tools`() {
        val recipe = RecipeDto.parseAll(oneRecipe).single()
        assertEquals(listOf("鸡胸肉", "花生"), recipe.tools)
        assertEquals("鸡胸肉", recipe.amounts[0].name)
        assertEquals("300g", recipe.amounts[0].amount)
    }

    @Test
    fun `tolerates missing optional fields`() {
        // 24% 的菜谱没有用量、37% 没有贴士、部分没有卡路里
        val minimal = """
        [{"id":"soup__0000000000","name":"清汤","cat":"soup","brief":"",
          "diff":1,"cal":null,"tools":[],"amounts":[],
          "steps":[{"t":"加水煮开","d":null,"lw":false,"img":null}],
          "tips":[],"hero":"hero/x.webp","thumb":"thumb/x.webp",
          "total":120,"longWait":false}]
        """.trimIndent()
        val recipe = RecipeDto.parseAll(minimal).single()
        assertNull(recipe.calories)
        assertTrue(recipe.amounts.isEmpty())
        assertTrue(recipe.tips.isEmpty())
    }

    @Test
    fun `maps longWait flags`() {
        val json = """
        [{"id":"dessert__1111111111","name":"慕斯","cat":"dessert","brief":"",
          "diff":3,"cal":null,"tools":[],"amounts":[],
          "steps":[{"t":"冷藏过夜","d":null,"lw":true,"img":null}],
          "tips":[],"hero":"hero/x.webp","thumb":"thumb/x.webp",
          "total":120,"longWait":true}]
        """.trimIndent()
        val recipe = RecipeDto.parseAll(json).single()
        assertTrue(recipe.hasLongWait)
        assertTrue(recipe.steps.single().longWait)
    }

    @Test(expected = RecipeParseException::class)
    fun `malformed json raises typed exception`() {
        RecipeDto.parseAll("{ not json at all")
    }

    @Test(expected = RecipeParseException::class)
    fun `missing required field raises typed exception`() {
        RecipeDto.parseAll("""[{"name":"没有 id 的菜"}]""")
    }

    @Test(expected = RecipeParseException::class)
    fun `recipe without steps raises typed exception`() {
        // 构建期已保证非空，运行期仍不裸奔
        val json = """
        [{"id":"x__0","name":"空步骤","cat":"soup","brief":"","diff":1,"cal":null,
          "tools":[],"amounts":[],"steps":[],"tips":[],
          "hero":"h.webp","thumb":"t.webp","total":0,"longWait":false}]
        """.trimIndent()
        RecipeDto.parseAll(json)
    }
}
