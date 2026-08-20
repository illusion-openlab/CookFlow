# CookFlow 设计文档

**日期**：2026-08-18
**平台**：PICO OS 6 / PICO Spatial SDK 6.0（Kotlin + SpatialUI）
**状态**：已批准，待实现计划
**修订**：v11 — 应用图标换为菜谱书插画（见 §17）；v10 — 计时结束铃声、按钮顺序按使用频率、修复 reset 丢失时长（见 §16）；v9 — 详情页加步骤预览；修复项目符号解析（19% 菜谱原料丢失）（见 §15）；v8 — 计时器重构为独立 WindowContainer、可多个并存、手动开始、时长可调；修复复合中文数字解析；卡片去掉食材标签（见 §14）；v7 — 记录实现期发现的平台事实（见 §8.7）；v6 — 体积与图片数改用构建实跑实测值；v5 — 覆盖率数字改用最终解析器实测值（原为原型值）；v4 — 数据层由 SQLite/Room 改为单 JSON asset + 内存搜索（274 KB，见 §4.8/§5）；v3 — 仅收录有图菜谱（181 道）；v2 — 数据源由 MIRecipe 改为 HowToCook（见 §3）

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

### 2.4 只收录有图菜谱

HowToCook 368 道菜中，**181 道有真实本地图片文件**（见 §4.2 的判定细节）。本期**只收录这 181 道**。

理由：单一卡片形态让视觉完全统一，不需要为无图菜谱设计第二种卡片形态与降级渲染。代价是菜谱数从 368 降到 181，并导致部分类目被掏空（见 §5.2）。

无图的 187 道菜谱**后续再评估**是否补入（补图或启用排版卡片形态）——列在 §13 范围外。

图片全部**内置进 APK**（见 §4.4），维持 100% 离线、无网络权限。

> 数据层仍将 `heroImage` 与 `thumbnail` 声明为可空，运行期保留缺图防御（见 §10）。这不是为了支持无图菜谱形态，而是因为构建产物损坏时应用不该崩溃。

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
| 仓库菜谱总数 | 368（社区精选家常菜，非爬虫数据） |
| **本期收录（有图）** | **181** |
| 图片 | 磁盘 355 张，其中 **354 张属于真实菜谱**（另 1 张属 `dishes/template/示例菜`，已排除）；Git LFS 存储 |
| 目录布局 | nested 192（`分类/菜名/菜名.md`）/ flat 176（`分类/菜名.md`） |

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

| 指标 | 全量 368 | **本期收录 181（有图）** |
|---|---|---|
| **解析成功 / 总数** | **368 / 368（零失败）** | 181 / 181 |
| 难度 ★ | 368（100%） | 181（100%） |
| 卡路里 | 368（100%） | 181（100%） |
| 至少一个可计时步骤 | 326（89%） | **161（89%）** |
| 有步骤图 | 56（15%） | **56（31%）** |
| 每份用量（`## 计算`） | 288（78%） | 138（76%） |
| 贴士（`## 附加内容`） | 232（63%） | 105（58%） |
| 步骤数 min/中位/均值/max | 2 / 8 / 9.5 / 37 | 2 / 8 / 9.2 / 37 |

**筛选后各项质量指标基本不变**——89% 的可计时覆盖率完整保留，意味着自动 Timer 在绝大多数菜谱上都生效，无需任何额外筛选来「凑」出这个功能。步骤图覆盖率从 15% 升到 31%（所有含步骤图的菜谱都有成品图，因此全部被保留）。

### 3.3 已放弃的数据源及原因（避免重复调研）

**MIRecipe / `bimissing/recipeData`**（26,725 道中文菜谱，ACM MMAsia'21 数据集）

- ❌ **239,973 张步骤图全部失效**：`res.hoto.cn`、`res1.hoto.cn` 已成停放域名，任意图片 URL（http/https 均试）返回 114 字节的 `/lander` 跳转 HTML
- ⚠️ **无 LICENSE**，README 明示数据爬自 `haodou.com`（本项目开源+署名，此项已非阻塞——见 §3.4）
- ❌ 可计时步骤覆盖率仅 41.9%（HowToCook 为 89%）
- ❌ 无难度、无卡路里字段
- ❌ 数据脏（seasonings 分隔符写成字面 `0`：`"白醋0少许"`）
- ✅ 唯一优势：体量大（23,964 道可用）→ 后续若需扩充菜谱量，此源仍可用（见 §13）

**TheMealDB 在线 API**

- ✅ 在线可用（实测），100% 有图，图片实测 111KB 真 JPEG
- ❌ 英文
- ❌ **步骤是一整段散文**，切不出可靠的「一步一屏」——这是本应用的核心交互
- ❌ 需联网权限 + 图片缓存 + 加载失败降级
- ❌ 图片版权归 TheMealDB

**混用 MIRecipe 文字 + HowToCook 图片**：99% 的卡片无图，视觉一致性比统一排版更差。

### 3.4 授权与署名

**项目背景**：CookFlow 是参赛项目，将开源发布，署名出处即可。

HowToCook 采用 **Unlicense**（公有领域声明），法律上无署名要求、无商用限制。但本项目将署名作为**硬性交付要求**：

- 应用内「关于」页必须标注菜谱数据来源（`Anduin2017/HowToCook`）、仓库链接与 Unlicense 声明
- 项目 README 同样标注
- 照片版权归 HowToCook 各贡献者，一并在「关于」页说明

这条要求进入交付检查清单，不是可选项。

**放宽的约束**：由于项目开源且只需署名，「必须选择授权干净的数据源」不再是硬约束。若后续要扩充菜谱量，MIRecipe 的 23,964 道纯文字菜谱重新成为可选补充源（其图片仍然全部失效，因此**图片来源不变，仍只来自 HowToCook**）。见 §13。

---

## 4. 数据管线（构建期，一次性）

`tools/build_recipe_db.py`。输入 HowToCook 仓库，输出：

- `app/src/main/assets/recipes.json`（362 KB，全部 181 道菜）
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
| `tools` | `## 必备原料和工具` 下的项目符号列表（`-` / `*` / `+` 均可） |
| `amounts` | `## 计算` 下的项目符号列表（名称 + 用量） |
| `steps` | `## 操作` 下的有序列表项（`1.` / `1)` 均可） |
| `heroImage` | 见下方「图片判定」——规则较复杂，不可简化 |
| `tips` | `## 附加内容` 下的项目符号列表，取前 4 条 |

**章节切分**：`^##\s*{标题}\s*$` 到下一个 `^##\s` 之间。

**纯图片步骤并入前一步**：形如 `4. ![改刀](./改刀.jpg)` 的步骤没有文字，**不得单独成为一个步骤屏**（用户会看到一屏只有图没有说明）。将其图片附加到上一个有文字的步骤。

**图片判定（三个已实测的陷阱，必须按此实现）**

菜谱有**两种目录布局**，图片查找规则不同：

| 布局 | 数量 | 路径形态 | 图片查找 |
|---|---|---|---|
| nested | 192 | `dishes/分类/菜名/菜名.md` | **递归扫描**该菜自己的目录 |
| flat | 176 | `dishes/分类/菜名.md` | 该菜**没有自己的目录**，只能靠 Markdown 引用解析 |

三个陷阱：

1. **flat 布局不能扫父目录**。`dishes/breakfast/完美水煮蛋.md` 没有自己的目录，若扫描 `dishes/breakfast/` 会把别的菜的图片错认成它的。flat 布局仅有 5 道菜有图，全靠 Markdown 相对路径引用解析。
2. **必须递归扫描**。`酸梅汤` 的图片放在子目录 `imges/`（仓库把 `images` 拼错了）。非递归扫描会漏掉它。
3. **必须排除外链引用**。2 道菜（`青椒土豆炒肉`、`完美水煮蛋`）引用的是站外 URL（如 `img-s-msn-com.akamaized.net`），不在仓库内。这类引用**一律不算有图**——热链会失效，且版权状态不明。

最终判定：**该菜谱在仓库内存在至少一个可解析到的本地图片文件**。按此规则实测得 **181 道有图、可触达图片 354 张**。

磁盘上 `dishes/**` 共 355 张图，差额 1 张是 `dishes/template/示例菜/示例菜.jpg`——模板示例菜，被 `template` 路径过滤排除。构建期应断言「可触达 354 张 + 孤儿仅 template 1 张」，任何其它孤儿都说明有图片没被关联上。

`heroImage` 取 Markdown 中最后一个本地图片引用；若无有效引用则取递归扫描结果中的第一张。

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
| 中位字数 | 25 | 27 |
| p90 | 55 | 59 |
| p99 | — | 148 |
| 最长 | 1011 | 417 |

> 数字为 181 道收录菜谱、经最终解析器（含纯图片步骤并入前一步）处理后的实测值。清洗后中位数略升是因为纯图片步骤被合并，不再拉低平均。

中位 27 字适合大字卡片；p99 为 148 字，最长 417 字，这些超长步骤（集中在烘焙类菜谱）走可滚动卡片，见 §8.3。

### 4.4 图片管线

**获取**：Git LFS 内容从 `https://media.githubusercontent.com/media/Anduin2017/HowToCook/master/{URL编码路径}` 直取（已实测拿到 263KB 真 JPEG）。

**重编码为双尺寸**（实测数据，非估算）：

| 用途 | 规格 | 张数 | 单张均值 | 总计 | 单张解码内存 |
|---|---|---|---|---|---|
| 网格卡片缩略图 | 320px 宽 WebP q80 | 181（每菜一张成品图） | 15 KB | **2.7 MB** | 0.3 MB |
| 详情页成品图 + 步骤图 | 800px 宽 WebP q80 | 294（181 成品图 + 113 步骤图） | 49 KB | **14.9 MB** | 1.9 MB |
| | | | | **实测合计 18 MB** | |

缩略图只为每道菜的成品图生成——步骤图从不出现在网格里，不需要缩略图。

实测产物：`thumb` 181 张 3.2 MB、`hero` 181 张 9.8 MB、`step` 113 张 5.0 MB，合计 **18 MB**。被步骤引用的图是 113 张（少于「有步骤图的菜谱 56 道」乘以平均张数，因为每步只取第一张引用图）。

原图 354 张共约 134 MB（均值 371 KB，最大 973 KB），必须重编码。800px q80 的画质已肉眼验证，在 VR 面板上清晰充分。

双尺寸是 VR 性能要求：网格一次显示 12 张卡片，用缩略图仅占 3.6 MB 解码内存；若直接用 800px 图则为 22.8 MB。

**命名与布局**

```
assets/images/
├── thumb/{recipeId}.webp        # 320px 成品图缩略图
├── hero/{recipeId}.webp         # 800px 成品图
└── step/{recipeId}_{n}.webp     # 800px 步骤图，n 为步骤序号
```

### 4.5 筛选规则：仅「有图」这一条

**唯一筛选条件是有本地图片文件**（§4.2 的判定规则）→ 181 道。

**不做其它任何筛选**——不按步骤数、不按难度、不按质量打分。步骤数 2 的菜（如 `蔗糖糖浆`）和 37 步的菜（如 `印度烤饼`）都是合法菜谱，UI 应当承载而非排除（长步骤处理见 §8.3）。

理由：数据源已是社区精选并经 CI 校验，与 MIRecipe 那种需要从 24k 条噪声中挑选的情况性质不同。

（v1 中为 MIRecipe 设计的「精选打分取 Top 2000」机制随数据源更换一并删除。）

**放量路径**：去掉「有图」这一条筛选即可恢复到 368 道，届时需要启用无图卡片形态（见 §13）。构建脚本应把该筛选实现为一个开关参数，而非硬编码。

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

### 4.8 输出结构：单个 JSON asset

**实测：181 道菜的运行期 JSON 为 362 KB。** 为 362 KB 引入 Room + KSP 注解处理 + assets 拷库 + DB 版本管理是过度设计，因此**不使用 SQLite/Room**。

（v1–v3 的 SQLite/FTS5 方案是在数据量为 2,000–24,000 道时定的；数据量降到 181 后该方案不再成立。）

构建产物：

```
app/src/main/assets/
├── recipes.json                 # 362 KB，全部 181 道菜
└── images/
    ├── thumb/{id}.webp          # 320px 成品图缩略图
    ├── hero/{id}.webp           # 800px 成品图
    └── step/{id}_{n}.webp       # 800px 步骤图
```

`recipes.json` 结构（顶层为数组，字段名简短以压体积）：

```json
[{
  "id": "meat_dish__gong_bao_ji_ding",
  "name": "宫保鸡丁",
  "cat": "meat_dish",
  "brief": "……",
  "diff": 3,
  "cal": 385.0,
  "tools": ["鸡胸肉", "花生"],
  "amounts": [{"n": "鸡胸肉", "w": "300g"}],
  "steps": [{"t": "热锅下油", "d": null, "img": null},
            {"t": "小火翻炒 3 分钟", "d": 180, "img": "step/meat_dish__gong_bao_ji_ding_2.webp"}],
  "tips": ["……"],
  "hero": "hero/meat_dish__gong_bao_ji_ding.webp",
  "thumb": "thumb/meat_dish__gong_bao_ji_ding.webp",
  "total": 900,
  "longWait": false
}]
```

`id` 为 `{分类}__{菜名的 ASCII slug}`，构建期生成并保证唯一与稳定（菜名含中文，slug 用拼音或哈希后缀消歧；构建期断言无重复）。

`total` 与 `longWait` 在构建期算好（§4.6、§4.7），运行期不重算。

**运行期加载**：应用启动时一次性读取并反序列化为 `List<Recipe>` 常驻内存（362 KB 的解析开销可忽略）。图片按需从 assets 解码，不预载。

## 5. 搜索策略

### 5.1 内存过滤

181 道菜常驻内存，搜索即对 `List<Recipe>` 做过滤——无需数据库、无需索引。

匹配规则：查询串对 `name` 与 `tools`（原料名）做**包含匹配**（`contains`，忽略大小写）。命中 `name` 的排在命中 `tools` 的之前。

（v1–v3 关于「SQLite `LIKE` vs FTS5 中文分词」的整节讨论随数据层更换一并作废——中文分词问题在内存 `contains` 匹配下根本不存在。）

### 5.2 分类浏览：隐藏被掏空的类目

「仅收录有图菜谱」的筛选对各类目影响极不均匀（实测）：

| 分类 | 全量 → 有图 | 保留率 |
|---|---|---|
| meat_dish 荤菜 | 110 → 64 | 58% |
| vegetable_dish 素菜 | 63 → 30 | 48% |
| staple 主食 | 58 → 25 | 43% |
| aquatic 水产 | 28 → 18 | 64% |
| **breakfast 早餐** | **25 → 1** | **4%** |
| soup 汤羹 | 23 → 8 | 35% |
| drink 饮品 | 23 → 13 | 57% |
| dessert 甜点 | 19 → 14 | 74% |
| semi-finished 半成品 | 10 → 5 | 50% |
| **condiment 调料** | **9 → 3** | **33%** |

**规则：分类浏览只显示菜谱数 ≥5 的类目。** 因此本期显示 8 个类目，隐藏 `breakfast`（1 道）与 `condiment`（3 道）。

一个做饭应用的「早餐」分类里只有一道菜是明显的产品缺陷，隐藏比展示更诚实。被隐藏类目的 4 道菜仍可通过搜索找到，不会丢失。

该阈值应实现为常量而非硬编码判断——放量补入无图菜谱后，这两个类目会自动恢复显示。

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
    val heroImage: String?,           // assets 相对路径；本期恒非空，可空仅为缺图防御
    val totalSeconds: Int,            // 构建期算好，见 §4.6
    val hasLongWait: Boolean,         // 该菜是否含 longWait 步骤
)

data class Ingredient(val name: String, val amount: String)

data class Step(
    val index: Int,
    val text: String,                 // 已清洗为纯文本
    val durationSeconds: Int?,        // null = 无可解析时长
    val longWait: Boolean,            // true = 过夜/超长等待，不自动计时
    val imageRef: String?,            // assets 相对路径，null = 该步无图
)

// RecipeSummary 由 Recipe 在内存中投影得出，不单独持久化
data class RecipeSummary(
    val id: String,
    val name: String,
    val difficulty: Int,
    val stepCount: Int,
    val totalMinutes: Int,
    val topIngredients: List<String>, // 前 3 个，列表页 Chip 用
    val thumbnail: String?,           // 同上；本期恒非空，可空仅为缺图防御
)
```

---

## 7. 状态与生命周期

职责一分为二：`CookingSession` 只管步骤游标，`KitchenTimer` 管计时。两者互不知晓——这正是「切步骤计时器不消失」的结构保证。

### 7.1 CookingSession（步骤游标）

```kotlin
class CookingSession(
    val recipe: Recipe,
    private val scope: CoroutineScope,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    val currentIndex: StateFlow<Int>
    val isFinished: StateFlow<Boolean>
    val currentStep: Step
    fun next() / previous() / goTo(index: Int)
    fun elapsedSeconds(): Int      // Done 页「实际用时」
    fun dispose()
}
```

- 首步 `previous()` 无效；末步 `next()` → `isFinished = true`，索引不越界
- `goTo` 越界值被 clamp
- 当前实现不持有协程，但保留 `dispose()`：调用方的 `DisposableEffect` 已接好，将来加入会话级异步行为不需要改接线

### 7.2 KitchenTimer（一个窗口一个）

```kotlin
sealed interface TimerState {
    data object Idle
    data class Ready(val seconds: Int)                                   // 已备好，等用户点开始
    data class Running(val remainingSeconds: Int, val totalSeconds: Int)
    data class Paused(val remainingSeconds: Int, val totalSeconds: Int)
    data object Finished
}

class KitchenTimer(initialSeconds: Int = TIMER_DEFAULT_SECONDS, scope: CoroutineScope) {
    val state: StateFlow<TimerState>
    fun start() / pause() / resume()
    fun adjust(deltaSeconds: Int)
    fun restart(seconds: Int = TIMER_STEP_SECONDS)
    fun reset()
    fun dispose()
}

const val TIMER_STEP_SECONDS = 60          // 粗步进
const val TIMER_FINE_STEP_SECONDS = 10     // 细步进
const val TIMER_MIN_SECONDS = 10
const val TIMER_MAX_SECONDS = 4 * 3600
const val TIMER_DEFAULT_SECONDS = 5 * 60
```

**行为契约**

- **不自动开始。** 新建时进入 `Ready(预填秒数)`，用户点「开始计时」才走 `Running`。步骤里的「炒 3 分钟」只是参考值，实际取决于火力、锅具、食材量；自动起表会让用户还没下锅就开始倒计时。
- **时长可调。** `adjust()` 在 `Ready` / `Running` / `Paused` 三态都生效。UI 分两行提供：`−5分 −1分 +1分 +5分` 与 `−10秒 +10秒`——爆香、焯水这类短工序差 10 秒就是差很多，而 420dp 宽的窗口放不下一行六个 chip。所有时长经 `[TIMER_MIN_SECONDS, TIMER_MAX_SECONDS]` clamp。
- **预填值来源**：打开窗口时由烹饪页把当前步骤的 `durationSeconds` 通过 Bundle 传入；该步没有可解析时长、或属于 `longWait` 时用 `TIMER_DEFAULT_SECONDS`（5 分钟）。给「冷藏过夜」摆 8 小时倒计时没有实用意义。
- 计时实现为**单个 1 秒 tick 的 coroutine**，不是每帧回调
- `reset()` 回到 `Ready` 并保留上一次的总时长；`restart()` 用于归零后再计一段
- 窗口内提供「关闭」按钮，调用**无参**的 `spatialNavigator.closeWindowContainer()`——这是容器关闭自身的唯一方式
- **计时归零响铃**，循环播放至用户确认或 60 秒上限（见 §16.1）
- 时长调节按钮顺序按使用频率：第一排 `−10秒 +10秒 −1分 +1分`、第二排 `−5分 +5分`。每对「减」在前、「加」在后，与数轴方向一致
- `dispose()` 必须在窗口关闭时调用（`DisposableEffect`）

**多个计时器互不干扰**已由单测锁定：两个计时器并行计数、暂停其一不影响另一。

## 8. 界面

### 8.1 Browse

`TitleBar("CookFlow")` + `SearchField` + 分类 `SegmentControl`（8 个类目，见 §5.2）+ 卡片网格。

**单一卡片形态**（181 道全部有图，无需第二种形态）：

320px 缩略图 + 菜名 `TitleLarge` + 难度 ★ + `8步 · 约35分钟`

视觉承重由真实照片承担，排版负责信息层级。缩略图区域使用固定宽高比，避免不同原图比例导致网格参差。

### 8.2 Detail

成品图（800px）+ 菜名 `HeadlineLarge` + 简介 `BodyLarge` + `难度 ★★★ · 385 大卡 · 共8步 · 约35分钟` + 必备原料 + 每份用量（有则）+ tips 可折叠 + 超大 `Button「开始烹饪」`。

若菜谱含 `longWait` 步骤，在时长旁标注「另需冷藏过夜」。

### 8.3 Cooking

顶部 `PageControl`（步骤圆点，可点击跳转）+ `第3步 / 共8步` `LabelLarge` + **步骤正文 `DisplaySmall` 特大字** + 该步步骤图（15% 的菜谱有）+ 底部两个超大 `Button`（上一步 / 下一步）。

若本步有时长，显示 `⏱ 10分钟` 角标；若 `longWait`，显示等待提示而非计时器。

**长步骤处理**：正文区超出可视高度时可滚动，配 `ScrollIndicator`。清洗后 96.8% 的步骤 ≤80 字无需滚动；1.0% 超过 120 字（集中在烘焙类菜谱）会触发滚动。**不得截断文本**——做饭时看不到后半句是功能缺陷。

### 8.4 Timer（Subwindow）

`CircularProgressIndicator` + 剩余 `mm:ss` `DisplayMedium` + 暂停 / +1分钟 / 关闭。

### 8.5 Done

`完成` `DisplayLarge` + 成品图 + 菜名 + 实际用时 + `再做一次` / `回到菜谱库`。

### 8.6 为做饭场景专门做的取舍

- 热区远超常规尺寸——视线抖动、观看距离远、手上可能有油
- 步骤正文用 `Display` 级字号而非 `Body`——保证 1.5 米外可读
- 上一步 / 下一步固定在底部同一位置，**不随内容长度或有无步骤图而跳动**——用户不必重新寻找按钮

### 8.7 实现期发现的平台事实（实测）

这几条是在 PICO 模拟器上实跑后确认的，与 SDK 文档不一致或文档未覆盖。

**1. `PageControl` 不渲染。** 在本项目布局里它不产生任何可见内容，也不占布局空间。试过显式 `colors`（含硬编码 `Color.Black`）、`enabled = true`、`dotRadius` 从 6dp 到 20dp，均无效。因此步骤圆点改为用基础元件（`Box` + `clip(CircleShape)` + `background` + `clickable`）自建的 `StepDots`，保留 §8.3 要求的「圆点 + 可点击跳转」。步骤数超过 12 时退化为只显示当前位置附近的一段。

**2. `Subwindow` 与 `AlertDialog` 是独立的 spatial 窗口，`adb screencap` 抓不到。** `pico-cli capture screenshot` 只合成主窗表面，截图里看不见它们**不代表没生效**。验证必须改用窗口管理器证据：

```bash
pico-cli shell "dumpsys window windows" | grep -A4 tech.illusion.cookflow
```

实测：

| 组件 | 窗口类型 | 尺寸 | 与文档一致性 |
|---|---|---|---|
| 计时器 `Subwindow` | `ty=98` | `w=720 h=1440`（360×720dp） | ✅ 宽度固定 360dp、高度跟随主窗 |
| 关于页 `AlertDialog` | `ty=96`, `gr=CENTER` | `w=960 h=570` | ✅ 居中 wrap-content 模态 |
| 主窗 | `BASE_APPLICATION` | `w=2560 h=1440`（1280×720dp） | ✅ |

**3. 手搓遮罩层不能替代 `AlertDialog`。** 自己用 `Box` + `background` 叠在 Browse 上时，无论透明还是 `fillPrimary`（半透明深色填充），文字都会与下层内容混在一起。必须用 SpatialUI 的 `AlertDialog`，它自带正确的系统材质背景与模态行为。

**4. 布局教训**：详情页的「开始烹饪」放在 `verticalScroll` 内会被面板底边裁掉，首屏看不到主行动按钮。已改为固定底部、不随内容滚动（与 §8.6 一致）；成品图高度同时从 320dp 降到 200dp。

### 8.8 SpatialUI 约束（强制）

全部 2D UI 使用 SpatialUI（`com.pico.spatial.ui.*`）并包裹在 `PicoTheme` 中。**禁止 Material / Material3**（`androidx.compose.material`、`material3`、`MaterialTheme`）。

已确认所需组件全部为 SpatialUI 原生提供，无需自研控件：
`SearchField`、`ListItem`、`ButtonChip`、`Badge`、`Button`、`IconButton`、`ScrollIndicator`、`CircularProgressIndicator`、`LinearProgressIndicator`、`Subwindow`、`AlertDialog`、`TitleBar`、`Divider`、`Sheet`、`Snack`。

实测修正：

- 非交互标签用 `Badge`——Chip 只有 `ButtonChip` / `ToggleableChip` / `RemovableChip` 三个可交互变体
- `PageControl` 不可用（§8.7），步骤圆点自建
- `Image` 不在 `com.pico.spatial.ui.design` 下，用 `androidx.compose.foundation.Image`（SpatialUI 在同包名提供替代实现）
- `Subwindow` / `AlertDialog` 在 `com.pico.spatial.ui.design.windows` 而非 `.design`
- `ScrollIndicator` 只接受 `LazyListState` / `LazyGridState` / `LazyStaggeredGridState` / `ScrollIndicatorState`，不接受 `rememberScrollState()` 的 `ScrollState`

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
    │   ├── recipes.json            # 构建产物，362 KB
    │   └── images/{thumb,hero,step}/
    └── java/…/cookflow/
        ├── platform/               # SpatialApplication, LaunchActivity, mainApp DSL
        ├── data/                   # RecipeJsonLoader, RecipeRepository, AssetImageLoader
        ├── domain/                 # Recipe, Step, Ingredient, CookingSession, TimerState
        ├── nav/                    # Route, CookFlowNav 状态持有者
        └── ui/
            ├── theme/              # CookFlowTheme(PicoTheme 包裹), 设计 token
            ├── browse/             # BrowseScreen, RecipeCard, SearchBar, CategoryBar
            ├── detail/             # DetailScreen, IngredientList
            ├── cooking/            # CookingScreen, StepCard, StepNav, TimerSubwindow
            └── done/               # DoneScreen
```

每个 `ui/` 子包只依赖 `domain` 与 `ui/theme`，不直接触碰 `data`。

---

## 10. 错误处理

| 情形 | 行为 |
|---|---|
| `recipes.json` 缺失 / 解析失败 | 全屏错误态 + 重试按钮。**不静默显示空列表** |
| 图片文件缺失或解码失败 | 退化为纯排版卡片，**不显示破图占位符**。本期不应发生（筛选保证有图），属构建产物损坏的防御 |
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
- **回归断言**：全量跑完后断言 `368 个 Markdown 解析成功、0 失败`；筛选后断言 `181 道入库、294 张图片处理成功、菜名唯一`。任何解析失败即构建失败
- **图片判定三陷阱**（§4.2）各有专项用例：flat 布局不扫父目录、递归发现 `imges/` 子目录、外链引用不计入有图
- 输出 `recipes.json` 的条数（181）、字段完整性、`id` 唯一性、菜名唯一性、图片文件数（354）与引用一致性

### 11.2 JVM 单元测试

- `CookingSession`：步骤边界（首步 prev 无效、末步 next 进 Done）、Timer 自动启动条件、`longWait` 不启动 Timer、切步取消旧 Timer、`dispose()` 真正取消协程
- 时长格式化（`mm:ss`、`约35分钟`）
- `RecipeRepository`：搜索命中（菜名优先于原料名）、空结果、按分类筛选、类目数 <5 被隐藏
- `RecipeSummary` 映射：`has_image=0` 时 `thumbnail` 为 null（缺图防御路径）

### 11.3 运行期验证

PICO 模拟器实跑，逐界面截图取证，走 `spatial-app-dev-workflow`：实现一个需求 → 构建 → 安装启动 → 截图 → 查 logcat → 修复 → 下一个。

**必须覆盖**：网格缩略图加载、长步骤滚动、被隐藏类目不出现在 `SegmentControl`、`longWait` 步骤不弹计时器。

**不允许仅凭代码通过编译就宣称功能可用。**

---

## 12. 风险登记

| 风险 | 影响 | 处理 |
|---|---|---|
| **菜谱仅 181 道** | 搜索冷门菜会落空 | 接受（用户决定优先视觉统一）。空态给出引导。放量路径见 §4.5 |
| **早餐/调料类目被掏空**（1 道 / 3 道） | 分类浏览不可用 | 只显示菜谱数 ≥5 的类目，隐藏这两类；其 4 道菜仍可搜到。见 §5.2 |
| HowToCook 上游更新可能改格式 | 重跑构建可能失败 | 构建脚本断言「368 个 Markdown 全成功、181 道入库、354 张图、id 无重复」，格式或内容变动会立即暴露而非静默丢数据 |
| 图片依赖 GitHub LFS 端点 | 构建期可能取不到图 | 仅构建期依赖，运行期全离线。取图失败则该菜不入库并在 `build_report.md` 报告，不静默降级 |
| APK 增大 18 MB（图片） | 下载体积 | 接受。已用双尺寸 WebP 压缩，实测 18 MB |
| 超长步骤（p99 达 148 字，最长 417 字） | 步骤屏拥挤 | 可滚动卡片 + ScrollIndicator，**不截断** |
| 脚手架排除了上游 Compose 产物 | 加依赖可能引入重复类 | `app/build.gradle.kts` 的 `resolutionStrategy.exclude` 块**不可删改**；不得引入传递依赖 `androidx.compose.foundation`/`ui` 的库 |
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
- **补入其余 187 道无图菜谱**（需启用排版卡片形态，或补图）
- 用 MIRecipe 的 23,964 道纯文字菜谱扩充菜谱量（项目开源+署名后此路已通，见 §3.4）
- 为无图菜谱补图（AI 生成或外部图源）

---

## 14. v8 变更：来自真机使用反馈

这六项都是在 PICO 上真正戴着头显用过之后提出的，理由记录在此，避免以后被「优化」回去。

### 14.1 计时器改为独立窗口，可多个并存

见 §2.3。原 Subwindow 方案只能挂一个计时器且与主窗绑定，切步骤就消失——而锅里的东西还在煮。

### 14.2 计时器不自动开始

见 §7.2。步骤文本里的时间是参考值不是事实，自动起表会在用户还没下锅时就开始倒计时。

### 14.3 计时时长可调

见 §7.2。分钟行 `−5分 −1分 +1分 +5分` + 秒行 `−10秒 +10秒`，开始前和进行中都能改。火力、锅具、食材量都会让实际时间偏离建议值。

### 14.4 修复复合中文数字解析（数据 bug）

原实现只认单字 `一`…`十`，复合写法全部算错且都是**严重低估**：

| 输入 | 修复前 | 修复后 |
|---|---|---|
| `腌制二十分钟` | 600s（匹配到 `十`） | **1200s** |
| `煮十五分钟` | 300s（匹配到 `五`） | **900s** |
| `压三十分钟` | 600s | **1800s** |
| `焖二十五分钟` | 300s | **1500s** |

实测影响 9 个步骤（`烤鱼`、`老妈蹄花`、`贵州辣子鸡`、`香辣鸡爪煲` 等）。修复方式：`CN_NUMBER` 正则支持 1–99 的 `[数]十[数]` 结构 + `_chinese_to_int()` 按十位/个位拆解。测试已锁死这些用例。

**这个 bug 是用户在真机上发现的**——步骤写「腌制二十分钟」而角标显示 `⏱10分钟`。它也解释了为什么计时器必须可调：解析出的时间本身就可能是错的。

### 14.5 卡片去掉食材标签

`桂林十八酿` 有 7 个食材，标签溢出后被挤成右侧一列竖排文字，排版直接破掉。卡片改为只保留：成品图 + 菜名 + ★难度 + `N步 · 约M分钟`。食材信息在详情页完整呈现，列表页不需要。

### 14.6 底部导航按钮改小

`96dp 高 + 撑满整宽` 实测视觉过重，两个巨型胶囊压过了步骤正文。收到 `260×64dp` 并居中——仍远大于常规 2D 按钮（做饭时视线抖、距离远），但不再抢走正文的视觉重心。位置仍固定底部，换步骤不跳动。

---

## 15. v9 变更

### 15.1 详情页加步骤预览

用户需要**先看完流程再决定要不要动手**。详情页在「原料」之后增加「步骤（共 N 步）」区，列出全部步骤：序号 + 完整正文 + 时长/长等待标记。

刻意与 Cooking 页的 `StepCard` 不同：这里是「扫一遍全流程」，用 `bodyLarge` 而非 `displaySmall`，且**不配步骤图**。**不截断任何步骤正文**：「大概要做什么」正是用户下滑到这里想知道的。

**为什么预览不配步骤图（已确认的决定，不要「补回来」）**

上游步骤图极其稀疏——实测 1662 个步骤里只有 **113 个（6.8%）**有图，按菜谱算是 56/181（31%）。少数菜谱全程有图（`水煮牛肉` 11/11、`凉粉` 10/10），绝大多数步骤上游根本没配图。

在这种覆盖率下往预览里插图，结果是 93% 的行仍是纯文字、7% 的行高一截——视觉上显得随机而非有规律，同时把列表拉长、削弱「快速扫完」的目的。

步骤图仍然在 **Cooking 页**照常显示：那里是一步一屏、用户真正需要看细节的场合。

「开始烹饪」仍固定在底部不随内容滚动。

### 15.2 修复项目符号解析（数据 bug，影响 19% 菜谱）

原 `BULLET` 正则只认 `-`：

```python
BULLET = re.compile(r"^\s*-\s+(.*\S)\s*$", re.M)     # 错
BULLET = re.compile(r"^\s*[-*+]\s+(.*\S)\s*$", re.M)  # 对
```

Markdown 的三种项目符号 `-` `*` `+` 都合法，而 **19%（34 道）菜谱用的是 `*`**（如 `酱排骨`、`梅菜扣肉`、`土豆炖排骨`）。这些菜谱的 `tools`、`amounts`、`tips` **全部丢失**，详情页的「原料」区是一片空白。

| 覆盖率 | 修复前 | 修复后 |
|---|---|---|
| 有 `tools` | 81% | **100%** |
| 有 `amounts` | 78% | **98%** |
| 有 `tips` | 63% | **74%** |
| 原料区完全空白 | 34 道 | **0 道** |

`\s+` 是必需的：它把 `**粗体**` 排除在外（`*` 后紧跟 `*` 而非空白），测试已锁死这一点。

同时放宽有序列表为 `1.` / `1)` 两种写法。

**全量回归新增断言**：`有原料的菜谱数 == 368`。只认 `-` 时这条会立刻失败。

### 15.3 两次数据 bug 的共同教训

`§14.4`（复合中文数字）与 `§15.2`（项目符号）都是**用户在真机上看界面才发现的**，而单元测试和 fixture 全绿——因为 fixture 是我按自己的假设写的，恰好只用了 `-` 和阿拉伯数字。

对策已落地：全量回归测试不再只断言「368 个文件解析成功」，而是断言**字段覆盖率**（有原料 368、含可计时步骤 326）。覆盖率一掉就会失败，而不是静默丢数据。

---

## 16. v10 变更

### 16.1 计时结束铃声

厨房有油烟机噪音、人可能背对面板或低头切菜，**只有视觉提示是不够的**。

**实现选择：标准 Android `MediaPlayer` + 内置合成音频**，不用 SpatialUI 的音效播放器。理由：

- `SpatialAudioEffectPlayer` 只有 `playSystem(SpatialSoundEffect)`，内置音效都是短促的 UI 提示音、**没有循环能力**
- SDK 文档明确不建议在非用户触发的逻辑里播内置音效，而计时结束恰恰不是用户触发的
- ECS 空间音频（`ObjectAudioComponent` 等）对一个 2D 面板应用是过度设计，也违反本项目的「不使用 ECS」约束

**音频资源自己合成**（`tools/make_alarm_sound.py`）：16-bit 单声道 22.05kHz WAV，48 KB，1.12 秒循环单元 = 三声 880Hz 短鸣 + 停顿。自己生成而非用第三方素材，避免额外授权问题；「三声一组」的节奏与手机通知的单声区分开，一听就知道是计时器。

**行为**：
- 归零即响，`isLooping = true`，**循环到用户确认**——这是实体厨房定时器的行为，一声「叮」在噪音里听不见
- 超过 `MAX_RING_SECONDS`（60 秒）自动停，避免用户走开后一直吵
- 任何用户操作（再计 1 分钟 / 重新设定 / 关闭）立即停铃
- `AudioAttributes` 用 `USAGE_ALARM` + `CONTENT_TYPE_SONIFICATION`，系统按闹铃通道路由（走闹铃音量、不受媒体静音影响）
- `MediaPlayer` 必须在 `DisposableEffect.onDispose` 里 release，否则窗口关了声音还在响
- 音频初始化失败只是没声音，不让计时器崩——视觉提示仍在

**已实测验证**（`dumpsys audio`）：

```
piid:743  package:tech.illusion.cookflow  type:android.media.MediaPlayer
          state:started  usage=USAGE_ALARM  content=CONTENT_TYPE_SONIFICATION
          sampleRate=22050  stream: STREAM_ALARM(4)
```

60 秒后再查，`state:started` 的 MediaPlayer 归零，自动停止生效。

### 16.2 修复 `reset()` 丢失用户设定的时长

`TimerState.Finished` 不携带时长，原实现只看当前状态：

```kotlin
TimerState.Idle, TimerState.Finished -> TIMER_DEFAULT_SECONDS   // 错：跳回 5 分钟
```

于是计时响完之后按「重新设定」会跳到 5:00，而不是回到用户刚才设的时间。真机实测发现（一个 10 秒的计时器结束后显示成 05:00）。

修法：`KitchenTimer` 单独记 `lastTotalSeconds`，在 `startTicking()` 与 `adjust()` 的 Ready 分支更新它，`reset()` 只读它。四个新测试锁定：结束后重置、调整后重置、`restart()` 后重置。

### 16.3 时长调节按钮按使用频率排序

第一排 `−10秒 +10秒 −1分 +1分`，第二排 `−5分 +5分`。秒级微调最常用（爆香、焯水），5 分钟级最少用；每对「减」在前、「加」在后，与数轴方向一致。

---

## 17. 应用图标

图标由 `tools/make_app_icon.py` 从一张原图生成，换图直接重跑。

**PICO 分层图标规范**（`spatial-design_foundation_icon_app-icon-and-layered-design`）：

- 背景层**必需**，1024×1024，**内切圆内不允许透明或半透明像素**——否则提交商店审核不通过
- 第二层（主体）**必需**，内容需收在内切圆内，边缘锐利
- 第三层可选；最少两层、最多三层
- **系统自动添加高光与阴影，不要手动加**
- 避免纯黑或深黑背景

**本项目采用两层**：

| 层 | 内容 |
|---|---|
| `icon_3d_layer_0`（背景） | 满幅纯色 `#F9EEDC`——从原图四角采样得到的米色，即原图自己的背景色 |
| `icon_3d_layer_1`（主体） | 原图去背后的菜谱书插画，等比缩放到内容对角线 ≤ 内切圆直径的 97%，居中 |

「收进内切圆」的判据是**内容对角线不超过圆直径**，这同时满足了规范要求的 buffer area。

背景做成满幅方形而不是画一个圆：启动器自己会裁圆，满幅能保证内切圆 100% 不透明。纯色不加渐变或暗角——系统会自动加光影，手动加会打架。

**一个走过的弯路**：先试过把原图放大模糊当背景，结果那盘虾的暖橙色渗到背景上，与整体绿色调冲突、显得脏；也试过纯绿色底盘，但原图背景本就是米色，绿色只是画面里那个圆盘，用绿色反而与原图不符。最终回到最朴素的做法——直接用原图的背景色。

`icon_3d_sdf_0/1` 是脚手架自带的各层轮廓遮罩，**不在官方分层图标文档的覆盖范围内**，脚本按样例观察到的形态（膨胀 − 腐蚀得到轮廓、灰色、透明底）生成。若日后发现 PICO 对该文件有明确规范，应以规范为准。

