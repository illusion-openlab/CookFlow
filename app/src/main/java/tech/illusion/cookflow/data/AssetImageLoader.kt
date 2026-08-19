package tech.illusion.cookflow.data

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.IOException

/**
 * 从 assets 解码 WebP。
 *
 * 双尺寸是刻意的：网格一次显示十几张卡片，用 320px 缩略图每张只占
 * 0.3 MB 解码内存；若直接用 800px 图则每张 1.9 MB（spec §4.4）。
 *
 * 图片缺失或解码失败返回 null 而不是抛异常——调用方退化为纯排版布局，
 * 不显示破图占位符（spec §10）。
 */
class AssetImageLoader(
    private val assets: AssetManager,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    // LinkedHashMap + accessOrder=true 就是一个 LRU；网格滚动时旧缩略图自动淘汰
    private val cache = object : LinkedHashMap<String, ImageBitmap>(
        maxEntries, LOAD_FACTOR, true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, ImageBitmap>?,
        ): Boolean = size > this@AssetImageLoader.maxEntries
    }

    fun load(assetPath: String?): ImageBitmap? {
        if (assetPath.isNullOrBlank()) return null
        cache[assetPath]?.let { return it }
        val decoded = decode(assetPath) ?: return null
        cache[assetPath] = decoded
        return decoded
    }

    fun clear() = cache.clear()

    private fun decode(assetPath: String): ImageBitmap? = try {
        assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    } catch (e: IOException) {
        null          // 缺图不是崩溃条件
    }

    private companion object {
        const val DEFAULT_MAX_ENTRIES = 24
        const val LOAD_FACTOR = 0.75f
    }
}
