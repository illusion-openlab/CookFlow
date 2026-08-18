# CookFlow 设计文档

**日期**：2026-08-18
**平台**：PICO OS 6 / PICO Spatial SDK 6.0（Kotlin + SpatialUI）
**状态**：已批准，待实现计划
**修订**：v2 — 数据源由 MIRecipe 改为 HowToCook（见 §3）

---

## 1. 产品定义

CookFlow 是一个 PICO OS 6 空间应用：用户戴上头显，在**真实厨房**里一边做饭一边看菜谱步骤，不需要拿手机、不需要碰屏幕。

**核心流程**

1. 搜索菜谱
2. 点进详情，查看食材、难度、卡路里与预计时间
3. 点「开始烹饪」
4. 进入 Cooking Mode，每一步以空间 UI 大字呈现，有步骤图时配图
5. 用手眼交互（注视 + 捏合）切换步骤
6. 遇到需要等待的步骤，自动启动 Timer
7. 完成后显示结果页

**交互范式**：PICO OS 6 的系统级手眼交互（gaze + pinch）。SpatialUI 的可点击组件原生支持，**不自研手势识别层**。实现职责仅限于把热区做得足够大。

---

## 2. 关键设计决策与依据

### 2.1 Shared Space + WindowContainer，不用 Stage / Full Space

用户在**真实厨房**操作真实的锅、灶、刀。Full Space 会用虚拟环境盖掉厨房——这是功能性错误，不是风格偏好。

依据（SDK 6.0 官方文档 `spatial-sdk_understand-pico-spatial-sdk-and-spatial-apps.md`）：Shared Space 下各应用与容器自由排布于用户周围的真实世界；Full Space 独占整个空间，用于深度沉浸场景。CookFlow 属于前者。

同时，以文字与图片为主的步骤应用不需要 3D 场景，引入 Stage + ECS 是纯粹的额外复杂度。

### 2.2 单容器分页导航，但状态为双窗演进预留

一个默认 `WindowContainer`（Planar，1280x720dp），内部 `Browse → Detail → Cooking → Done` 分页切换。

「当前烹饪会话」状态放在独立于 UI 的 `CookingSession` 持有者中，**不塞进页面 Composable 的 `remember`**。将来若要把 Cooking 拆成独立的非默认 `WindowContainer`（让用户单独把步骤窗拖到灶台上方），只需换容器承载同一个 session，不必重写。

### 2.3 Timer 用 Subwindow，不用 Dialog / Sheet

做饭时步骤正文与步骤图**不能被遮挡**。`Subwindow` 侧挂于主窗（宽度固定 360dp，高度跟随主窗），是唯一满足「计时器常驻可见且不压正文」的组件。

依据：`spatial-ui_spatial-window-related_subwindow.md`。

### 2.4 图片是增强，不是依赖

数据源 368 道菜中 179 道（49%）有成品图、56 道（15%）有步骤图。因此：

- **有图**：卡片显示成品图，Cooking Mode 在该步有图时配图
- **无图**：走排版卡片形态（菜名 + 食材 Chip + 难度 + 步骤数/时长）

这不是妥协而是必要设计——降级路径必须存在，因为它覆盖一半的菜谱。两种卡片形态都要按「首屏就好看」来设计，无图卡片不能看起来像加载失败。

图片全部**内置进 APK**（见 §4.4），维持 100% 离线、无网络权限。

### 2.5 不使用 Spatial Editor

CookFlow 不产生任何 3D 内容。按插件规则，这属于「用户明确选择不使用」的例外情形。

记录：当前环境 `pico-cli doctor` 报告 Spatial Editor 安装不完整（`pico-cli editor install -y` 可修）。本项目不阻塞；若后续要加 3D 菜品模型需先修复。

---

## 3. 数据源

### 3.1 选定：HowToCook

仓库：[`Anduin2017/HowToCook`](https://github.com/Anduin2017/HowToCook)（《程序员在家做饭方法指南》，10.1 万星）

| 维度 | 实测值 |
|---|---|
| **授权** | **Unlicense（公有领域）** — 可商用，**可上架 PICO 商店** |
| 菜谱数 | 368（社区精选家常菜，非爬虫数据） |
| 图片 | 355 张真实照片，Git LFS 存储 |
| 分类 | meat_dish 110 / vegetable_dish 63 / staple 58 / aquatic 28 / breakfast 25 / drink 23 / soup 23 / dessert 19 / semi-finished 10 / condiment 9 |

**Markdown 结构**（每道菜一个 `.md`，格式由仓库 CI `.github/manual_lint.js` **强制校验**——这是解析可靠性的根本保障）：

```markdown
# 清蒸鲈鱼的做法

清蒸鲈鱼是一道粤式经典蒸菜……

预估烹饪难度：★★★

预估卡路里：385 大卡

## 必备原料和工具
- 鲈鱼
- 香葱

## 计算
每份：
- 鲈鱼 一条
- 香葱 三根

## 操作
1. 姜切片切丝、香葱的葱白切段……
2. 鲈鱼处理好后洗净……腌制 10 分钟以上。
4. ![改刀](./改刀.jpg)
8. 大火清蒸 10 分钟。

![清蒸鲈鱼-预览图-3](./清蒸鲈鱼.jpg)

## 附加内容
- 技术总结：
  - 这道菜属于有手就行，关键点在于火候……
```

### 3.2 解析器实测覆盖率

已在本机对全部 368 个文件跑通原型解析器：

| 指标 | 结果 |
|---|---|
| **解析成功 / 总数** | **368 / 368（零失败）** |
| 难度 ★ | 368（100%） |
| 卡路里 | 368（100%） |
| 至少一个可计时步骤 | **325（88%）** |
| 成品图 | 179（49%） |
| 步骤图 | 56（15%） |
| 每份用量（`## 计算`） | 288（78%） |
| 贴士（`## 附加内容`） | 232（63%） |
| 步骤数 min/中位/均值/max | 2 / 8 / 9.5 / 37 |

88% 的可计时覆盖率意味着自动 Timer 在绝大多数菜谱上都生效，**无需任何菜谱筛选来「凑」出这个功能**。

### 3.3 已放弃的数据源及原因（避免重复调研）

**MIRecipe / `bimissing/recipeData`**（26,725 道中文菜谱，ACM MMAsia'21 数据集）

- ❌ **239,973 张步骤图全部失效**：`res.hoto.cn`、`res1.hoto.cn` 已成停放域名，任意图片 URL（http/https 均试）返回 114 字节的 `/lander` 跳转 HTML
- ❌ **无 LICENSE**，README 明示数据爬自 `haodou.com` → 无法上架
- ❌ 可计时步骤覆盖率仅 41.9%（HowToCook 为 88%）
- ❌ 无难度、无卡路里字段
- ❌ 数据脏（seasonings 分隔符写成字面 `0`：`"白醋0少许"`）
- ✅ 唯一优势：体量大（23,964 道可用）

**TheMealDB 在线 API**

- ✅ 在线可用（实测），100% 有图，图片实测 111KB 真 JPEG
- ❌ 英文
- ❌ **步骤是一整段散文**，切不出可靠的「一步一屏」——这是本应用的核心交互
- ❌ 需联网权限 + 图片缓存 + 加载失败降级
- ❌ 图片版权归 TheMealDB

**混用 MIRecipe 文字 + HowToCook 图片**：99% 的卡片无图，视觉一致性比统一排版更差。

### 3.4 授权说明

HowToCook 采用 **Unlicense**（公有领域声明），无署名要求、无商用限制。出于社区礼节，应用内「关于」页仍应标注数据来源与仓库链接。

**MIRecipe 版本存在的「上架前必须换数据源」风险，在 v2 中已解除。**

---

## 4. 数据管线（构建期，一次性）

`tools/build_recipe_db.py`。输入 HowToCook 仓库，输出：

- `app/src/main/assets/cookflow.db`（SQLite）
- `app/src/main/assets/images/`（WebP 图片）
- `build_report.md`（人工抽查用）

### 4.1 获取源数据

```bash
GIT_LFS_SKIP_SMUDGE=1 git clone --depth 1 https://github.com/Anduin2017/HowToCook.git
```

跳过 LFS 平滑化，仓库仅 4.1 MB，拿到全部 Markdown。图片单独取（§4.4）。

> 注意：`GIT_LFS_SKIP_SMUDGE=1` 下首次 checkout 会因 LFS filter 报错而不完整。需补一次
> `git -c filter.lfs.smudge=cat -c filter.lfs.process= -c filter.lfs.required=false restore --source=HEAD :/`
> 才能拿到全部 369 个 Markdown 文件。（已实测）

### 4.2 Markdown 解析规则

| 目标字段 | 提取方式 |
|---|---|
| `name` | `^# (.+?)的做法$`，退化匹配 `^# (.+)$` |
| `brief` | 标题后至首个 `预估` 行之间的段落 |
| `difficulty` | `预估烹饪难度：(★+)` → 数星号，1–5 |
| `calories` | `预估卡路里：([\d.]+)` |
| `tools` | `## 必备原料和工具` 下的 `- ` 列表 |
| `amounts` | `## 计算` 下的 `- ` 列表（名称 + 用量） |
| `steps` | `## 操作` 下的有序列表项 |
| `heroImage` | 文件中最后一个图片引用；无则回退扫描该菜目录下的图片 |
| `tips` | `## 附加内容` 下的 `- ` 列表，取前 4 条 |

**章节切分**：`^##\s*{标题}\s*$` 到下一个 `^##\s` 之间。

**纯图片步骤并入前一步**：形如 `4. ![改刀](./改刀.jpg)` 的步骤没有文字，**不得单独成为一个步骤屏**（用户会看到一屏只有图没有说明）。将其图片附加到上一个有文字的步骤。

**成品图判定**：`heroImage` 为文件中最后一个图片引用。原型解析器由 Markdown 引用识别出 179 张，而按目录扫描得 183 道有图——差额是有图但未在 Markdown 中引用。构建期取两者并集，Markdown 引用优先。

### 4.3 步骤文本清洗（必需）

步骤正文内嵌 Markdown，必须清洗为纯文本，否则步骤卡上会出现 `**`、`>`、` ``` ` 等标记：

```
1. ```代码块``` 整块删除     ← 桂林十八酿的步骤里嵌了「桥接模式」类图玩笑（1011 字）
2. `行内代码` → 去掉反引号
3. #{1,6} 标题标记 → 删除
4. **粗体** / *斜体* → 保留文字
5. > 引用标记 → 删除
6. ![alt](path) → 抽出 path 作为步骤图，正文中移除
7. [text](url) → 保留 text
8. 连续空白 → 单空格
```

**实测清洗效果**

| 指标 | 清洗前 | 清洗后 |
|---|---|---|
| 中位字数 | 25 | 24 |
| p90 | 55 | 53 |
| p99 | — | 123 |
| 最长 | 1011 | 417 |
| >80 字占比 | 8.0% | **3.2%** |
| >120 字占比 | — | 1.0% |

清洗后 **96.8% 的步骤 ≤80 字**，适合大字卡片。超长步骤（集中在 19 道烘焙类菜谱）走可滚动卡片，见 §8.3。

### 4.4 图片管线

**获取**：Git LFS 内容从 `https://media.githubusercontent.com/media/Anduin2017/HowToCook/master/{URL编码路径}` 直取（已实测拿到 263KB 真 JPEG）。

**重编码为双尺寸**（实测数据，非估算）：

| 用途 | 规格 | 张数 | 单张均值 | 总计 | 单张解码内存 |
|---|---|---|---|---|---|
| 网格卡片缩略图 | 320px 宽 WebP q80 | 179（仅成品图） | 15 KB | **2.7 MB** | 0.3 MB |
| 详情页成品图 + 步骤图 | 800px 宽 WebP q80 | 355（全部） | 49 KB | **17.4 MB** | 1.9 MB |
| | | | | **合计约 20 MB** | |

缩略图只为 179 张成品图生成——步骤图从不出现在网格里，不需要缩略图。

原图 355 张共约 135 MB（均值 371 KB，最大 973 KB），必须重编码。800px q80 的画质已肉眼验证，在 VR 面板上清晰充分。

双尺寸是 VR 性能要求：网格一次显示 12 张卡片，用缩略图仅占 3.6 MB 解码内存；若直接用 800px 图则为 22.8 MB。

**命名与布局**

```
assets/images/
├── thumb/{recipeId}.webp        # 320px 成品图缩略图
├── hero/{recipeId}.webp         # 800px 成品图
└── step/{recipeId}_{n}.webp     # 800px 步骤图，n 为步骤序号
```

### 4.5 不做菜谱筛选

368 道全部收录，**不按步骤数或图片有无过滤**。

理由：数据源已是社区精选并经 CI 校验，与 MIRecipe 那种需要从 24k 条噪声中挑选的情况性质不同。步骤数 2 的菜（如 `蔗糖糖浆`）和 37 步的菜（如 `印度烤饼`）都是合法菜谱，UI 应当承载而非排除。

（v1 中为 MIRecipe 设计的「精选打分取 Top 2000」机制随数据源更换一并删除。）

### 4.6 「预计时长」的定义

仅累加可计时步骤会严重低估——洗切、翻炒、装盘都要真实时间。构建期按以下规则算好并存库，避免运行期各处口径不一：

```
total = Σ(可计时步骤的 durationSeconds)
      + 120s × (非计时步骤数)      # 每个普通步骤按 2 分钟估
longWait 步骤不计入 total，改在详情页单独标注（例：「另需冷藏过夜」）
```

展示时向上取整到分钟，写作 `约35分钟`。

「预计时长」是构建期静态估算；Done 页的「实际用时」是**运行期从点击「开始烹饪」到进入 Done 的墙钟时长**。两者定义不同，**不得共用同一字段**。

### 4.7 时间抽取规则（已实测）

| 输入 | 输出 | 规则 |
|---|---|---|
| `大火清蒸 10 分钟` | 600s | 基本情形 |
| `蒸 8-10 分钟` | 600s | 范围取**上界**——宁可多计时，不可少计时 |
| `煮 1 个半小时` | 5400s | 处理 `半` 修饰词 |
| `煮半小时` | 1800s | `半` 独立出现 |
| `静置一小时` | 3600s | 中文数字（一二两三…十） |
| `腌制 10 分钟以上` | 600s | 忽略 `以上`/`左右` 等后缀 |
| `腌制一晚` / `冷藏过夜` | `longWait=true` | **不自动启动前台计时器** |
| 可解析时长 > 4 小时 | `longWait=true` | 同上 |

一个步骤内出现多个时间时取最大值。

`longWait` 是独立布尔标记而非时长：给「冷藏过夜」弹倒计时是荒谬的，这类步骤只显示等待提示文案。

### 4.8 输出结构

```sql
CREATE TABLE recipe(
  id          TEXT PRIMARY KEY,   -- 由分类+菜名生成的稳定 slug
  name        TEXT,               -- 搜索用
  category    TEXT,               -- meat_dish / vegetable_dish / ...
  brief       TEXT,
  difficulty  INT,                -- 1-5（★ 数量）
  calories    REAL,
  ing_names   TEXT,               -- 空格分隔，搜索用
  steps       INT,                -- 步骤数，列表展示
  total       INT,                -- 预计总时长（秒），见 §4.6
  has_image   INT,                -- 0/1，决定卡片形态
  json        TEXT                -- 完整 Recipe 序列化，详情页读
);
CREATE INDEX idx_name ON recipe(name);
CREATE INDEX idx_category ON recipe(category);
```

列表页只查除 `json` 外的列；点进详情才反序列化 `json`。

---

## 5. 搜索策略

**用 `LIKE`，不用 FTS5。**

理由：FTS5 默认 `unicode61` 分词器无法切分中文；`trigram` 分词器在桌面 SQLite 3.45 可用，但 **Android 内置 SQLite 版本随 OS 变化，不可依赖**。

`LIKE` 在 24,000 行上实测最坏 25 ms（`%番茄炒蛋%`），最好 0.3 ms。**本数据源仅 368 行，性能余量极大。**

同时匹配 `name` 与 `ing_names`，菜名命中排前。另提供按 `category` 浏览。

---

## 6. 数据模型

```kotlin
data class Recipe(
    val id: String,
    val name: String,
    val category: String,
    val brief: String,
    val difficulty: Int,              // 1-5
    val calories: Double?,
    val tools: List<String>,          // 必备原料和工具
    val amounts: List<Ingredient>,    // 每份用量，78% 覆盖
    val steps: List<Step>,
    val tips: List<String>,
    val heroImage: String?,           // assets 相对路径，null = 无图
)

data class Ingredient(val name: String, val amount: String)

data class Step(
    val index: Int,
    val text: String,                 // 已清洗为纯文本
    val durationSeconds: Int?,        // null = 无可解析时长
    val longWait: Boolean,            // true = 过夜/超长等待，不自动计时
    val imageRef: String?,            // assets 相对路径，null = 该步无图
)

data class RecipeSummary(
    val id: String,
    val name: String,
    val difficulty: Int,
    val stepCount: Int,
    val totalMinutes: Int,
    val topIngredients: List<String>, // 前 3 个，列表页 Chip 用
    val thumbnail: String?,           // null = 走排版卡片形态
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
    val startedAtMillis: Long          // 用于 Done 页「实际用时」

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

`TitleBar("CookFlow")` + `SearchField` + 分类 `SegmentControl` + 卡片网格。

**卡片两种形态**（覆盖率各约一半，都要按「首屏好看」设计）：

- **有图**（179 道）：320px 缩略图 + 菜名 `TitleLarge` + 难度 ★ + `8步 · 约35分钟`
- **无图**（189 道）：菜名 `TitleLarge` + 前 3 个食材 `Chip` + 难度 ★ + `8步 · 约35分钟`，以分类配色作视觉锚点

无图卡片**不得看起来像图片加载失败**——它是一种独立的、完整的卡片形态。

### 8.2 Detail

成品图（有则 800px）+ 菜名 `HeadlineLarge` + 简介 `BodyLarge` + `难度 ★★★ · 385 大卡 · 共8步 · 约35分钟` + 必备原料 + 每份用量（有则）+ tips 可折叠 + 超大 `Button「开始烹饪」`。

若菜谱含 `longWait` 步骤，在时长旁标注「另需冷藏过夜」。

### 8.3 Cooking

顶部 `PageControl`（步骤圆点，可点击跳转）+ `第3步 / 共8步` `LabelLarge` + **步骤正文 `DisplaySmall` 特大字** + 该步步骤图（15% 的菜谱有）+ 底部两个超大 `Button`（上一步 / 下一步）。

若本步有时长，显示 `⏱ 10分钟` 角标；若 `longWait`，显示等待提示而非计时器。

**长步骤处理**：正文区超出可视高度时可滚动，配 `ScrollIndicator`。清洗后 96.8% 的步骤 ≤80 字无需滚动；1.0% 超过 120 字（集中在烘焙类菜谱）会触发滚动。**不得截断文本**——做饭时看不到后半句是功能缺陷。

### 8.4 Timer（Subwindow）

`CircularProgressIndicator` + 剩余 `mm:ss` `DisplayMedium` + 暂停 / +1分钟 / 关闭。

### 8.5 Done

`完成` `DisplayLarge` + 成品图（有则）+ 菜名 + 实际用时 + `再做一次` / `回到菜谱库`。

### 8.6 为做饭场景专门做的取舍

- 热区远超常规尺寸——视线抖动、观看距离远、手上可能有油
- 步骤正文用 `Display` 级字号而非 `Body`——保证 1.5 米外可读
- 上一步 / 下一步固定在底部同一位置，**不随内容长度或有无步骤图而跳动**——用户不必重新寻找按钮

### 8.7 SpatialUI 约束（强制）

全部 2D UI 使用 SpatialUI（`com.pico.spatial.ui.*`）并包裹在 `PicoTheme` 中。**禁止 Material / Material3**（`androidx.compose.material`、`material3`、`MaterialTheme`）。

已确认所需组件全部为 SpatialUI 原生提供，无需自研控件：
`SearchField`、`ListItem`、`Chip`、`Button`、`IconButton`、`SegmentControl`、`PageControl`、`ScrollIndicator`、`CircularProgressIndicator`、`LinearProgressIndicator`、`Subwindow`、`TitleBar`、`Divider`、`Sheet`、`Snack`、`AlertDialog`。

排版使用 `PicoTheme` 的 Typography 角色（`DisplayLarge/Medium/Small`、`HeadlineLarge/Medium/Small`、`TitleLarge/Medium/Small`、`LabelLarge/Medium/Small`、`BodyLarge/Medium/Small`），不硬编码字号。

---

## 9. 模块结构

```
Cookbook/
├── tools/
│   ├── build_recipe_db.py          # 构建期数据管线
│   └── tests/                      # pytest
├── docs/superpowers/specs/
│   └── 2026-08-18-cookflow-design.md
└── app/src/main/
    ├── assets/
    │   ├── cookflow.db             # 构建产物
    │   └── images/{thumb,hero,step}/
    └── java/…/cookflow/
        ├── platform/               # SpatialApplication, LaunchActivity, mainApp DSL
        ├── data/                   # RecipeDao, RecipeDatabase, RecipeRepository, AssetImageLoader
        ├── domain/                 # Recipe, Step, Ingredient, CookingSession, TimerState
        ├── nav/                    # Route, CookFlowNav 状态持有者
        └── ui/
            ├── theme/              # CookFlowTheme(PicoTheme 包裹), 设计 token
            ├── browse/             # BrowseScreen, RecipeCard(有图/无图两形态), SearchBar
            ├── detail/             # DetailScreen, IngredientList
            ├── cooking/            # CookingScreen, StepCard, StepNav, TimerSubwindow
            └── done/               # DoneScreen
```

每个 `ui/` 子包只依赖 `domain` 与 `ui/theme`，不直接触碰 `data`。

---

## 10. 错误处理

| 情形 | 行为 |
|---|---|
| assets DB 打开 / 读取失败 | 全屏错误态 + 重试按钮。**不静默显示空列表** |
| 图片文件缺失或解码失败 | 退化为该菜的无图卡片形态，**不显示破图占位符** |
| 搜索无结果 | 空态引导（`试试搜「土豆」`） |
| 菜谱步骤为空 | 运行期 defensive check（构建期已保证非空，但不裸奔） |
| 应用切后台 / 容器关闭 | session `dispose()`，计时器取消 |

**明确不做**：后台计时通知。应用不在前台时计时器不继续——超出本期范围，且需要额外的通知权限与前台服务设计。

---

## 11. 测试策略

### 11.1 构建脚本（pytest）

- **时间抽取全部边界**：`10 分钟`、`8-10 分钟`（取上界）、`1 个半小时`、`半小时`、`一小时`（中文数字）、`10 分钟以上`、`一晚`/`过夜`（→ `longWait`）、`>4小时`（→ `longWait`）、多时间取最大
- **Markdown 清洗**：代码块整块删除、`**粗体**` 保留文字、`>` 引用去除、图片引用抽出为 `imageRef`、链接保留文字
- **纯图片步骤并入前一步**
- **章节解析**：缺失 `## 计算` / `## 附加内容` 时不崩溃（分别有 22% / 37% 的菜谱缺失）
- **回归断言**：全量跑完后断言 `368 道解析成功、0 失败`，任何解析失败即构建失败
- 输出 DB 的 schema、行数、图片文件数

### 11.2 JVM 单元测试

- `CookingSession`：步骤边界（首步 prev 无效、末步 next 进 Done）、Timer 自动启动条件、`longWait` 不启动 Timer、切步取消旧 Timer、`dispose()` 真正取消协程
- 时长格式化（`mm:ss`、`约35分钟`）
- `RecipeRepository`：搜索命中、空结果、`LIKE` 转义、按分类筛选
- `RecipeSummary` 映射：`has_image=0` 时 `thumbnail` 为 null

### 11.3 运行期验证

PICO 模拟器实跑，逐界面截图取证，走 `spatial-app-dev-workflow`：实现一个需求 → 构建 → 安装启动 → 截图 → 查 logcat → 修复 → 下一个。

**必须覆盖两种卡片形态**（有图 / 无图）与长步骤滚动。

**不允许仅凭代码通过编译就宣称功能可用。**

---

## 12. 风险登记

| 风险 | 影响 | 处理 |
|---|---|---|
| 菜谱仅 368 道 | 搜索冷门菜会落空 | 接受。数据质量与授权优先于数量。空态给出引导 |
| 半数菜谱无图（189 道） | 视觉一致性 | 无图卡片按独立完整形态设计，非降级占位 |
| HowToCook 上游更新可能改格式 | 重跑构建可能失败 | 构建脚本断言「368 道全成功、0 失败」，格式变动会立即暴露而非静默丢数据 |
| 图片依赖 GitHub LFS 端点 | 构建期可能取不到图 | 仅构建期依赖，运行期全离线。取图失败则该菜退化为无图形态，构建不中断但需报告 |
| APK 增大约 20 MB（图片） | 下载体积 | 接受。已用双尺寸 WebP 从 135 MB 压到约 20 MB |
| 超长步骤（1.0% >120 字） | 步骤屏拥挤 | 可滚动卡片 + ScrollIndicator，**不截断** |
| Android 内置 SQLite 版本不定 | FTS5 trigram 不可靠 | 已改用 `LIKE`，368 行性能余量极大 |
| Spatial Editor 安装不完整 | 不影响本期 | 已记录；加 3D 内容前需 `pico-cli editor install -y` |
| 中文数字时间形式繁多 | 部分 Timer 漏抽 | 覆盖 `半`、一二两三…十等高频形式；漏抽退化为无 Timer 的普通步骤，不崩溃 |

---

## 13. 明确不在本期范围

- 后台/前台服务计时通知
- 语音控制（「下一步」）
- 收藏、购物清单、份量换算
- 多菜并行烹饪
- 3D 菜品模型与 Spatial Editor 内容
- 双 WindowContainer 摆放（架构已为此预留，但本期不实现）
- 中英双语（本期纯中文）
- 为无图菜谱补图（AI 生成或外部图源）
