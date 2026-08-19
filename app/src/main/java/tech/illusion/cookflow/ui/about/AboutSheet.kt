package tech.illusion.cookflow.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.AlertDialog

/**
 * 数据来源署名。spec §3.4 把这个列为硬性交付要求，不是可选项。
 *
 * 用 SpatialUI 的 AlertDialog 而不是自己搭遮罩层：实测手搓的 Box 叠加层
 * 无论用透明背景还是 fillPrimary，文字都会与下层 Browse 内容混在一起。
 * AlertDialog 自带正确的系统材质背景与模态行为。
 */
@Composable
fun AboutSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = {
            Text(
                text = "关于 CookFlow",
                style = PicoTheme.typography.headlineSmall,
                color = PicoTheme.colorScheme.labelPrimary,
            )
        },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "菜谱数据与照片来自开源项目《程序员在家做饭方法指南》",
                    style = PicoTheme.typography.bodyLarge,
                    color = PicoTheme.colorScheme.labelPrimary,
                )
                Text(
                    text = "github.com/Anduin2017/HowToCook",
                    style = PicoTheme.typography.bodyMedium,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
                Text(
                    text = "该项目以 Unlicense 释出至公有领域。照片版权归各位贡献者所有，" +
                        "在此一并致谢。",
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
            }
        },
        buttons = {
            Button(onClick = onDismiss) { Text("关闭") }
        },
    )
}
