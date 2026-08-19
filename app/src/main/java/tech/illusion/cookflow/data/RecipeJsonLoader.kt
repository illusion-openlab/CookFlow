package tech.illusion.cookflow.data

import android.content.res.AssetManager
import tech.illusion.cookflow.domain.Recipe
import java.io.IOException

/**
 * 从 assets 读取 recipes.json。
 *
 * 362 KB，一次性全量读入内存。失败时抛 RecipeParseException，
 * 由上层显示错误态——绝不静默返回空列表（spec §10）。
 */
class RecipeJsonLoader(private val assets: AssetManager) {

    fun load(): List<Recipe> {
        val json = try {
            assets.open(ASSET_NAME).use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (e: IOException) {
            throw RecipeParseException("读取 $ASSET_NAME 失败", e)
        }
        val recipes = RecipeDto.parseAll(json)
        if (recipes.isEmpty()) {
            throw RecipeParseException("$ASSET_NAME 里没有任何菜谱")
        }
        return recipes
    }

    companion object {
        const val ASSET_NAME = "recipes.json"
    }
}
