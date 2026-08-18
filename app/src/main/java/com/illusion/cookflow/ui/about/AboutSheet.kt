package com.illusion.cookflow.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.illusion.cookflow.ui.theme.CookFlowDimens
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text

/**
 * 数据来源署名。spec §3.4 把这个列为硬性交付要求，不是可选项。
 */
@Composable
fun AboutSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(CookFlowDimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "关于 CookFlow",
            style = PicoTheme.typography.headlineMedium,
            color = PicoTheme.colorScheme.labelPrimary,
        )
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
        Button(onClick = onDismiss) { Text("关闭") }
    }
}
