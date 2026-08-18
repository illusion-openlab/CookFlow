# CookFlow

PICO OS 6 空间菜谱应用：戴上头显，在真实厨房里一边做饭一边看步骤，
免手持、自动计时。

用户流程：搜索菜谱 → 查看食材与预计时间 → 开始烹饪 → 一步一屏的大字
步骤（手眼交互切换）→ 遇到需等待的步骤自动起计时器 → 完成页。

## 数据来源

菜谱数据与照片来自开源项目
[《程序员在家做饭方法指南》](https://github.com/Anduin2017/HowToCook)，
该项目以 Unlicense 释出至公有领域。照片版权归各位贡献者所有，在此致谢。

## 构建

    python3 -m pip install -r tools/requirements.txt
    python3 tools/build_recipe_db.py --out app/src/main/assets
    ./gradlew :app:assembleDebug

`tools/build_recipe_db.py` 把 HowToCook 的 Markdown 菜谱转成
`app/src/main/assets/recipes.json` 与 WebP 图片。应用 100% 离线，
不申请任何权限。

## 设计与计划

- 设计文档：`docs/superpowers/specs/2026-08-18-cookflow-design.md`
- 实现计划：`docs/superpowers/plans/2026-08-18-cookflow.md`
