package tech.illusion.cookflow.data

import tech.illusion.cookflow.domain.Ingredient
import tech.illusion.cookflow.domain.Recipe
import tech.illusion.cookflow.domain.Step
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** 数据损坏时抛这个，让上层显示错误态而不是静默空列表。 */
class RecipeParseException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

/**
 * recipes.json 的反序列化。
 *
 * 用平台自带的 org.json：零新增依赖，结构固定且只有 274 KB。
 * 字段名在构建期就压短了（t/d/lw/img），映射在此处一次性完成。
 */
object RecipeDto {

    private const val IMAGE_PREFIX = "images/"

    fun parseAll(json: String): List<Recipe> = try {
        val array = JSONArray(json)
        (0 until array.length()).map { parseRecipe(array.getJSONObject(it)) }
    } catch (e: JSONException) {
        throw RecipeParseException("recipes.json 解析失败: ${e.message}", e)
    }

    private fun parseRecipe(node: JSONObject): Recipe {
        val id = node.requireString("id")
        val steps = parseSteps(node.getJSONArray("steps"))
        if (steps.isEmpty()) {
            throw RecipeParseException("菜谱 $id 没有步骤")
        }
        return Recipe(
            id = id,
            name = node.requireString("name"),
            category = node.requireString("cat"),
            brief = node.optString("brief", ""),
            difficulty = node.optInt("diff", 1),
            calories = if (node.isNull("cal")) null else node.getDouble("cal"),
            tools = node.stringList("tools"),
            amounts = parseAmounts(node.optJSONArray("amounts")),
            steps = steps,
            tips = node.stringList("tips"),
            heroAsset = node.assetPath("hero"),
            thumbAsset = node.assetPath("thumb"),
            totalSeconds = node.optInt("total", 0),
            hasLongWait = node.optBoolean("longWait", false),
        )
    }

    private fun parseSteps(array: JSONArray): List<Step> =
        (0 until array.length()).map { position ->
            val node = array.getJSONObject(position)
            Step(
                index = position + 1,
                text = node.requireString("t"),
                durationSeconds = if (node.isNull("d")) null else node.getInt("d"),
                longWait = node.optBoolean("lw", false),
                imageAsset = node.assetPath("img"),
            )
        }

    private fun parseAmounts(array: JSONArray?): List<Ingredient> {
        if (array == null) return emptyList()
        return (0 until array.length()).map {
            val node = array.getJSONObject(it)
            Ingredient(node.optString("n", ""), node.optString("w", ""))
        }
    }

    private fun JSONObject.requireString(key: String): String {
        if (!has(key) || isNull(key)) throw RecipeParseException("缺少必需字段 $key")
        val value = getString(key)
        if (value.isBlank()) throw RecipeParseException("字段 $key 为空")
        return value
    }

    private fun JSONObject.stringList(key: String): List<String> {
        val array = optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).map { array.getString(it) }
    }

    /** JSON 里存的是 hero/xxx.webp，运行期要的是 assets 内完整相对路径。 */
    private fun JSONObject.assetPath(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = getString(key)
        return if (value.isBlank()) null else IMAGE_PREFIX + value
    }
}
