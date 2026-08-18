# CookFlow 设计文档

**日期**：2026-08-18
**平台**：PICO OS 6 / PICO Spatial SDK 6.0（Kotlin + SpatialUI）
**状态**：已批准，待实现计划

---

## 1. 产品定义

CookFlow 是一个 PICO OS 6 空间应用：用户戴上头显，在**真实厨房**里一边做饭一边看菜谱步骤，不需要拿手机、不需要碰屏幕。

**核心流程**

1. 搜索菜谱
2. 点进详情，查看食材与预计时间
3. 点「开始烹饪」
4. 进入 Cooking Mode，每一步以空间 UI 大字呈现
5. 用手眼交互（注视 + 捏合）切换步骤
6. 遇到需要等待的步骤，自动启动 Timer
7. 完成后显示结果页

**交互范式**：PICO OS 6 的系统级手眼交互（gaze + pinch）。SpatialUI 的可点击组件原生支持，**不自研手势识别层**。实现职责仅限于把热区做得足够大。

---

## 2. 关键设计决策与依据

### 2.1 Shared Space + WindowContainer，不用 Stage / Full Space

用户在**真实厨房**操作真实的锅、灶、刀。Full Space 会用虚拟环境盖掉厨房——这是功能性错误，不是风格偏好。

依据（SDK 6.0 官方文档 `spatial-sdk_understand-pico-spatial-sdk-and-spatial-apps.md`）：Shared Space 下各应用与容器自由排布于用户周围的真实世界；Full Space 独占整个空间，用于深度沉浸场景。CookFlow 属于前者。

同时，纯文字步骤应用不需要 3D 场景，引入 Stage + ECS 是纯粹的额外复杂度。

### 2.2 单容器分页导航，但状态为双窗演进预留

一个默认 `WindowContainer`（Planar，1280x720dp），内部 `Browse → Detail → Cooking → Done` 分页切换。

「当前烹饪会话」状态放在独立于 UI 的 `CookingSession` 持有者中，**不塞进页面 Composable 的 `remember`**。将来若要把 Cooking 拆成独立的非默认 `WindowContainer`（让用户单独把步骤窗拖到灶台上方），只需换容器承载同一个 session，不必重写。

### 2.3 Timer 用 Subwindow，不用 Dialog / Sheet

做饭时步骤正文**不能被遮挡**。`Subwindow` 侧挂于主窗（宽度固定 360dp，高度跟随主窗），是唯一满足「计时器常驻可见且不压正文」的组件。

依据：`spatial-ui_spatial-window-related_subwindow.md`。

### 2.4 纯排版驱动，无菜品图片

MIRecipe 的 239,973 张步骤图**全部失效**（见 3.2）。且经确认，做饭场景下 1.5 米外的大字比小图更实用。

因此：列表卡片 = 菜名 + 食材 Chip + 步骤数/时长；步骤屏 = 特大字正文 + 本步食材高亮。视觉承重全靠字号层级、Chip、进度指示与配色。

副作用（正面）：应用 100% 离线，无网络权限，无图片缓存与加载失败降级，无二次版权风险。

### 2.5 不使用 Spatial Editor

CookFlow 不产生任何 3D 内容。按插件规则，这属于「用户明确选择不使用」的例外情形（用户选定纯排版方案）。

记录：当前环境 `pico-cli doctor` 报告 Spatial Editor 安装不完整（`pico-cli editor install -y` 可修）。本项目不阻塞；若后续要加 3D 菜品模型需先修复。

---

## 3. 数据源

### 3.1 选定：MIRecipe（`bimissing/recipeData`）

中文菜谱数据集，来自论文 *MIRecipe: A Recipe Dataset for Stage-Aware Recognition of Changes in Appearance of Ingredients*（ACM MMAsia'21）。

仓库文件：`recipeData.zip`（9.3MB）、`recipeData-new1.json.zip`（5.0MB）。

原始 schema：

```json
{
  "recipeID": "7003883",
  "recipeName": "香葱肉松蛋糕",
  "briefDes": "古早味蛋糕，加入了新鲜的葱花和美味肉松……",
  "ingredients": [{ "name": "鸡蛋", "weight": "6个" }],
  "seasonings": ["盐1克", "白醋0少许"],
  "instructions": [{ "description": "水浴法150度烤60分钟", "imgLink": "https://res.hoto.cn/….jpg!default" }],
  "tips": ["1.如果想使蛋糕厚一些……"]
}
```

**实测规模**（本机验证，非估算）

| 指标 | 值 |
|---|---|
| 两文件合并去重后菜谱总数 | 26,725 |
| 可用（3–14 步 + 完整食材 + 步骤文本非空） | 23,964 |
| 至少含一个可解析时间的步骤 | 10,052（41.9%） |
| 平均步骤数 | 8.1 |
| 步骤文本长度 中位数 / p90 / max | 14 / 37 / 449 字 |
| 归一化 JSON | 23.6 MB（gzip 8.5 MB） |

步骤文本中位数 14 字，天然适合「一步一屏」的大字卡片，无需再做步骤切分。

### 3.2 已知缺陷：图片 CDN 全部失效

`res.hoto.cn` 与 `res1.hoto.cn` 均已成为停放域名。实测任意图片 URL（http 与 https 均试）返回 114 字节：

```html
<!DOCTYPE html><html><head><script>window.onload=function(){window.location.href="/lander"}</script></head></html>
```

**结论**：239,973 张步骤图一张都拿不到。构建期直接丢弃 `imgLink` 字段。

### 3.3 已知缺陷：seasonings 字段脏数据

分隔符被写成字面 `0`：`"白醋0少许"`、`"小葱0适量"`。构建期以正则修正为 `白醋 少许`。

### 3.4 版权风险（必须知晓）

仓库**无 LICENSE 文件**，README 明确说明数据爬自 `haodou.com/recipe`（README 开头还误粘了 mini-ImageNet 项目的描述文字）。

- 自用 / demo / 内部演示：可接受
- **上架 PICO 商店：需替换为授权干净的数据源**

---

## 4. 数据管线（构建期，一次性）

`tools/build_recipe_db.py`：输入 MIRecipe 两个 zip，输出 `app/src/main/assets/cookflow.db` 与 `build_report.md`。

### 4.1 清洗规则

1. 丢弃全部 `imgLink`
2. 修正 seasonings 的字面 `0` 分隔符
3. 剔除：步骤文本为空的步骤；步骤数不在 3–14 的菜谱；无食材的菜谱
4. 步骤文本 trim，去首尾多余标点
5. `briefDes` 截断至 120 字，`tips` 保留前 2 条、每条截断至 300 字

### 4.2 时间抽取规则（已实测）

| 输入 | 输出 | 规则 |
|---|---|---|
| `烤60分钟` | 3600s | 基本情形 |
| `蒸8-10分钟` | 600s | 范围取**上界**——宁可多计时，不可少计时 |
| `煮1个半小时` | 5400s | 处理 `半` 修饰词 |
| `煮半小时` | 1800s | 中文数字，**4192 个步骤命中，必须处理** |
| `腌制一晚` / `冷藏过夜` | `longWait=true` | **518 个步骤命中，不自动启动前台计时器** |

一个步骤内出现多个时间时取最大值。

`longWait` 是独立标记而非时长：给「冷藏过夜」弹倒计时是荒谬的，这类步骤只显示等待提示文案。

超过 4 小时的可解析时长同样归入 `longWait`。

### 4.3 精选打分

首版取 Top 2000（**实测 3.2 MB SQLite**，平均 7.8 步、3.9 食材、98.2% 有简介）。

> 这组数字是用**初版权重**实测的。按下方校准要求降低 timer 权重后，各项指标会小幅变化，体积仍在 3–4 MB 量级。以 `build_report.md` 的实际输出为准。

打分维度：步骤数落在 4–10 加分；有可计时步骤加分；食材数 3–8 加分；有简介/贴士加分；步骤平均字长 8–40 加分；存在过短（<6 字）或过长（>70 字）步骤扣分。

**权重校准要求**：初版打分给「有 timer」+3，导致 Top 2000 中 100% 都带计时器，系统性排掉了爆炒类快手菜，产品上不自然。**实现时须将该权重降至 +1，使带 timer 的菜谱占比落在 60–70%**，并通过 `build_report.md` 人工抽查确认。

放量到全量 23,964 道（约 37 MB）只需改一个参数。

### 4.4 输出结构

```sql
CREATE TABLE recipe(
  id TEXT PRIMARY KEY,
  name TEXT,          -- 搜索用
  brief TEXT,
  ing_names TEXT,     -- 空格分隔，搜索用
  steps INT,          -- 步骤数，列表展示
  total INT,          -- 预计总时长（秒），构建期算好，列表展示
  json TEXT           -- 完整 Recipe 序列化，详情页读
);
CREATE INDEX idx_name ON recipe(name);
```

列表页只查前 6 列，不载入 `json`；点进详情才反序列化。

### 4.5 「预计时长」的定义

仅累加可计时步骤会严重低估——洗切、翻炒、装盘都要真实时间。构建期按以下规则算 `total`，避免运行期各处口径不一：

```
total = Σ(可计时步骤的 durationSeconds)
      + 120s × (非计时步骤数)      # 每个普通步骤按 2 分钟估
longWait 步骤不计入 total，改在详情页单独标注（例：「另需冷藏过夜」）
```

展示时向上取整到分钟，写作 `约35分钟`。

「预计时长」是构建期的静态估算；Done 页的「实际用时」是**运行期从点击「开始烹饪」到进入 Done 的墙钟时长**，两者定义不同，不得混用同一字段。

---

## 5. 搜索策略

**用 `LIKE`，不用 FTS5。**

理由：FTS5 默认 `unicode61` 分词器无法切分中文；`trigram` 分词器在桌面 SQLite 3.45 可用，但 **Android 内置 SQLite 版本随 OS 变化，不可依赖**。

实测 `LIKE` 在 24k 行上的耗时：

| 查询 | 命中 | 耗时 |
|---|---|---|
| `%红烧%` | 40（截断） | 4.6 ms |
| `%鸡蛋%` | 40（截断） | 0.3 ms |
| `%番茄炒蛋%` | 18 | 25.0 ms |
| `%土豆%` | 40（截断） | 1.0 ms |

最坏 25 ms，远低于交互感知阈值。同时匹配 `name` 与 `ing_names`，菜名命中排前。

---

## 6. 数据模型

```kotlin
data class Recipe(
    val id: String,
    val name: String,
    val brief: String,
    val ingredients: List<Ingredient>,
    val seasonings: List<String>,
    val steps: List<Step>,
    val tips: List<String>,
)

data class Ingredient(val name: String, val amount: String)

data class Step(
    val index: Int,
    val text: String,
    val durationSeconds: Int?,   // null = 无可解析时长
    val longWait: Boolean,       // true = 过夜/超长等待，不自动计时
)

data class RecipeSummary(
    val id: String,
    val name: String,
    val stepCount: Int,
    val totalMinutes: Int,
    val topIngredients: List<String>,   // 前 3 个，列表页 Chip 用
)
```

---

## 7. 状态与生命周期

```kotlin
sealed interface TimerState {
    data object Idle : TimerState
    data class Running(val remainingSeconds: Int, val totalSeconds: Int) : TimerState
    data class Paused(val remainingSeconds: Int, val totalSeconds: Int) : TimerState
    data object Finished : TimerState
}

class CookingSession(
    val recipe: Recipe,
    private val scope: CoroutineScope,
) {
    val currentIndex: StateFlow<Int>
    val timer: StateFlow<TimerState>

    fun next()
    fun prev()
    fun goTo(index: Int)
    fun pauseTimer()
    fun resumeTimer()
    fun addMinute()
    fun dismissTimer()
    fun dispose()   // 取消所有协程 —— 必须
}
```

**行为契约**

- 进入某步时，若 `durationSeconds != null && !longWait` → **自动启动** Timer
- 若 `longWait == true` → 不启动 Timer，改为显示等待提示文案
- 切换步骤时，取消上一步未完成的 Timer
- 在最后一步点「下一步」→ 进入 Done
- Timer 实现为**单个 1 秒 tick 的 coroutine**，不是每帧回调
- Timer 归零：交互音效 + `Snack` 提示 + Subwindow 变色（全为 2D UI 能力，不涉及 ECS）

**生命周期清理（SDK 硬规则）**

`dispose()` 必须在容器关闭 / `onStop` 时调用，取消所有协程。任何启动协程、注册监听、打开容器的代码都必须有配对的清理路径。

---

## 8. 界面

### 8.1 Browse

`TitleBar("CookFlow")` + `SearchField` + 卡片网格。

每张卡片：菜名 `TitleLarge` / 前 3 个食材 `Chip` / `8步 · 约35分钟` `BodySmall`。

### 8.2 Detail

菜名 `HeadlineLarge` + 简介 `BodyLarge` + 食材列表（名称 + 用量）+ 调料 + `共8步 · 预计35分钟` + tips 可折叠 + 超大 `Button「开始烹饪」`。

### 8.3 Cooking

顶部 `PageControl`（步骤圆点，可点击跳转）+ `第3步 / 共8步` `LabelLarge` + **步骤正文 `DisplaySmall` 特大字** + 本步涉及食材高亮 `Chip` + 底部两个超大 `Button`（上一步 / 下一步）。

若本步有时长，显示 `⏱ 15分钟` 角标；若 `longWait`，显示等待提示而非计时器。

### 8.4 Timer（Subwindow）

`CircularProgressIndicator` + 剩余 `mm:ss` `DisplayMedium` + 暂停 / +1分钟 / 关闭。

### 8.5 Done

`完成` `DisplayLarge` + 菜名 + 实际用时 + `再做一次` / `回到菜谱库`。

### 8.6 为做饭场景专门做的取舍

- 热区远超常规尺寸——视线抖动、观看距离远、手上可能有油
- 步骤正文用 `Display` 级字号而非 `Body`——保证 1.5 米外可读
- 上一步 / 下一步固定在底部同一位置，**不随内容长度跳动**——用户不必重新寻找按钮

### 8.7 SpatialUI 约束（强制）

全部 2D UI 使用 SpatialUI（`com.pico.spatial.ui.*`）并包裹在 `PicoTheme` 中。**禁止 Material / Material3**（`androidx.compose.material`、`material3`、`MaterialTheme`）。

已确认 CookFlow 所需组件全部为 SpatialUI 原生提供，无需自研控件：
`SearchField`、`ListItem`、`Chip`、`Button`、`IconButton`、`PageControl`、`CircularProgressIndicator`、`LinearProgressIndicator`、`Subwindow`、`TitleBar`、`Divider`、`Sheet`、`Snack`、`AlertDialog`。

排版使用 `PicoTheme` 的 Typography 角色（`DisplayLarge/Medium/Small`、`HeadlineLarge/Medium/Small`、`TitleLarge/Medium/Small`、`LabelLarge/Medium/Small`、`BodyLarge/Medium/Small`），不硬编码字号。

---

## 9. 模块结构

```
Cookbook/
├── tools/
│   └── build_recipe_db.py          # 构建期数据管线
├── docs/superpowers/specs/
│   └── 2026-08-18-cookflow-design.md
└── app/src/main/
    ├── assets/cookflow.db          # 构建产物
    └── java/…/cookflow/
        ├── platform/               # SpatialApplication, LaunchActivity, mainApp DSL
        ├── data/                   # RecipeDao, RecipeDatabase, RecipeRepository, mapper
        ├── domain/                 # Recipe, Step, Ingredient, CookingSession, TimerState
        ├── nav/                    # Route, CookFlowNav 状态持有者
        └── ui/
            ├── theme/              # CookFlowTheme(PicoTheme 包裹), 设计 token
            ├── browse/             # BrowseScreen, RecipeCard, SearchBar
            ├── detail/             # DetailScreen, IngredientList
            ├── cooking/            # CookingScreen, StepCard, StepNav, TimerSubwindow
            └── done/               # DoneScreen
```

单元职责清晰，每个 `ui/` 子包只依赖 `domain` 与 `ui/theme`，不直接触碰 `data`。

---

## 10. 错误处理

| 情形 | 行为 |
|---|---|
| assets DB 打开 / 读取失败 | 全屏错误态 + 重试按钮。**不静默显示空列表** |
| 搜索无结果 | 空态引导（`试试搜「土豆」`） |
| 菜谱步骤为空 | 运行期 defensive check（构建期已剔除，但不裸奔） |
| 应用切后台 / 容器关闭 | session `dispose()`，计时器取消 |

**明确不做**：后台计时通知。应用不在前台时计时器不继续——超出本期范围，且需要额外的通知权限与前台服务设计。

---

## 11. 测试策略

### 11.1 构建脚本（pytest）

- 时间抽取全部边界：`60分钟`、`8-10分钟`（取上界）、`1个半小时`、`半小时`（中文数字）、`一晚`/`过夜`（→ `longWait`）、`>4小时`（→ `longWait`）、多时间取最大
- seasonings 字面 `0` 清洗
- 打分排序与 Top-N 截取
- 输出 DB 的 schema 与行数

### 11.2 JVM 单元测试

- `CookingSession`：步骤边界（首步 prev 无效、末步 next 进 Done）、Timer 自动启动条件、`longWait` 不启动 Timer、切步取消旧 Timer、`dispose()` 真正取消协程
- 时长格式化（`mm:ss`、`约35分钟`）
- `RecipeRepository`：搜索命中、空结果、`LIKE` 转义

### 11.3 运行期验证

PICO 模拟器实跑，逐界面截图取证，走 `spatial-app-dev-workflow`：实现一个需求 → 构建 → 安装启动 → 截图 → 查 logcat → 修复 → 下一个。

**不允许仅凭代码通过编译就宣称功能可用。**

---

## 12. 风险登记

| 风险 | 影响 | 处理 |
|---|---|---|
| MIRecipe 无 LICENSE，数据爬自 haodou.com | 无法上架商店 | 已记录。demo 可用；上架前须换数据源 |
| 图片 CDN 全部失效 | 无菜品图 | 已采纳纯排版方案规避 |
| 打分权重导致 100% 菜谱带 timer | 菜谱库不自然 | 实现时降权至 +1，目标 60–70%，人工抽查 |
| Android 内置 SQLite 版本不定 | FTS5 trigram 不可靠 | 已改用 `LIKE`，实测最坏 25 ms |
| Spatial Editor 安装不完整 | 不影响本期 | 已记录；加 3D 内容前需 `pico-cli editor install -y` |
| 中文数字时间形式繁多 | 部分 Timer 漏抽 | 覆盖 `半`/一二三十 等高频形式（4192 步骤命中）；漏抽退化为无 Timer 的普通步骤，不崩溃 |

---

## 13. 明确不在本期范围

- 后台/前台服务计时通知
- 语音控制（「下一步」）
- 收藏、购物清单、份量换算
- 多菜并行烹饪
- 3D 菜品模型与 Spatial Editor 内容
- 双 WindowContainer 摆放（架构已为此预留，但本期不实现）
- 中英双语（本期纯中文）
