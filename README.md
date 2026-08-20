# CookFlow

戴上头显，在真实厨房里一边做饭一边看步骤。不用拿手机，不用碰屏幕。

基于 **PICO Spatial SDK 6.0** 的空间应用（Planar WindowContainer），运行于 PICO OS 6。
181 道中文菜谱与 294 张菜品照片随安装包分发，**未申请任何网络权限**。

![菜谱库](docs/store/browse.png)

## 特性

- **手眼交互** —— 注视 + 捏合，PICO OS 6 的系统级交互范式，不需要手柄
- **一步一屏** —— 步骤正文用 `DisplaySmall` 特大字，1.5 米外看得清；上一步 / 下一步固定在底部同一位置，换步骤时不跳动，手上有油也不用重新找按钮
- **独立计时器窗口** —— 每次点击都开一个新窗口，因此可以**同时跑多个计时器**（饭在焖、菜在炒），各自摆在厨房对应位置，切换步骤时不会消失
- **计时器不自动开始** —— 步骤文本里的时间只是参考值，实际取决于火力、锅具和食材量。预填后由你点「开始计时」，`−10秒 / +10秒 / −1分 / +1分 / −5分 / +5分` 随时调
- **计时结束响铃** —— 循环提示音直到确认（厨房有油烟机噪音，一声「叮」听不见），60 秒后自动停
- **步骤预览** —— 详情页可下滑看完整流程，先看清要做什么再决定动手
- **Shared Space 运行** —— 面板浮在真实厨房里，**看得见锅和灶**。不进 Full Space，因为那会用虚拟环境盖掉厨房
- **完全离线** —— 无网络权限，无数据采集，无内购

| 详情页 | 步骤预览 | 计时器 |
| --- | --- | --- |
| ![详情](docs/store/detail.png) | ![步骤](docs/store/steps.png) | ![计时器](docs/store/timer.png) |

## 数据来源与授权

菜谱文本、菜品照片与步骤图均来自开源项目
**[《程序员在家做饭方法指南》](https://github.com/Anduin2017/HowToCook)**。

| 部分 | 来源 | 授权 |
| --- | --- | --- |
| 菜谱文本（原料 / 步骤 / 贴士 / 难度 / 卡路里） | Anduin2017/HowToCook | [Unlicense](https://unlicense.org/)（公有领域） |
| 菜品照片与步骤图 | HowToCook 各位贡献者拍摄 | 同上，版权归各位贡献者，在此致谢 |

上游仓库以 Unlicense 释出至公有领域，法律上无署名要求。本项目仍在应用内「关于」页与此处标注出处。

构建脚本从上游 368 道菜谱中收录了**有配图的 181 道**——单一卡片形态让列表视觉统一，无需为无图菜谱另做一套降级渲染。

```
菜谱      181 道    荤菜 64 / 素菜 30 / 主食 25 / 水产 18 / 甜点 14
                    饮品 13 / 汤羹 8 / 半成品 5 / 调料 3 / 早餐 1
步骤      1662 条   其中 161 道菜含可解析出时长的步骤
数据      379 KB    recipes.json，启动时一次性读入内存
图片      18 MB     缩略图 320px + 大图 800px，均为 WebP
```

如果你复用 `app/src/main/assets/` 下的数据，请保留上述署名。

## 构建与运行

需要 JDK 17、Android SDK（compileSdk 35）与 PICO Spatial SDK 依赖仓库。

```bash
./gradlew :app:assembleDebug          # 构建
./gradlew :app:testDebugUnitTest      # Kotlin 单元测试
python3 -m pytest tools/tests -q      # 构建脚本测试
```

安装到模拟器或设备（[pico-cli](https://developer-cn.picoxr.com/)）：

```bash
pico-cli emulator start
pico-cli app install app/build/outputs/apk/debug/app-debug.apk
pico-cli app launch tech.illusion.cookflow
```

### 重新生成菜谱数据

`app/src/main/assets/` 下的数据是构建产物，已提交到仓库以便离线构建。要重新生成：

```bash
python3 -m pip install -r tools/requirements.txt
python3 tools/build_recipe_db.py --out app/src/main/assets --strict
```

脚本会克隆上游仓库、解析 Markdown、抽取步骤时长、下载并重编码图片，产出 `recipes.json`
与 WebP 图片，同时写一份 `build_report.md` 供人工抽查。`--strict` 会断言实测数量
（368 个 Markdown 全部解析成功、181 道入库、294 张图），任何静默丢数据都会让构建失败。

### 重新生成应用图标

```bash
python3 tools/make_app_icon.py --source 你的图.png
```

按 PICO 分层图标规范产出两层（背景层 + 主体层）及配套文件。规范约束写在脚本的文档字符串里。

### 打签名包

在 `local.properties`（**不进版本库**）中补上四行，指向你自己的 keystore：

```properties
RELEASE_STORE_FILE=/绝对路径/your-keystore.jks
RELEASE_STORE_PASSWORD=你的密码
RELEASE_KEY_ALIAS=你的别名
RELEASE_KEY_PASSWORD=你的密码
```

然后：

```bash
./gradlew :app:assembleRelease
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

四个键任一缺失时，release 构建退化为产出未签名包而不是失败——克隆本仓库的人无需持有密钥也能完整构建。

## 隐私政策

本应用不收集任何个人信息或设备数据，未申请任何网络权限。

**[隐私政策](https://illusion-openlab.github.io/CookFlow/legal/privacy-policy.html)** —— 其中给出了你可以自行核验这些说法的具体方法（`aapt2` 权限检查、源码中不存在任何持久化写入调用、无第三方 SDK）。

## 项目结构

```
app/src/main/
├── assets/                 recipes.json + WebP 图片 + 计时提示音
└── java/tech/illusion/cookflow/
    ├── platform/           SpatialApplication、两个容器的宿主 Activity
    ├── domain/             Recipe / Step / CookingSession / KitchenTimer
    ├── data/               JSON 加载、内存搜索、assets 图片解码、计时铃声
    └── ui/                 browse / detail / cooking / timer / done / about
tools/
├── build_recipe_db.py      上游 Markdown → recipes.json + 图片
├── make_app_icon.py        原图 → PICO 分层图标
├── make_alarm_sound.py     合成计时提示音
└── cookflow/               解析、清洗、时长抽取、图片处理模块
docs/superpowers/
├── specs/                  设计文档（含每个决策的依据与走过的弯路）
└── plans/                  实现计划
```

设计文档记录了容器选型、计时器架构演进、以及若干次由真机使用反馈驱动的修正
（含两个由界面观察才发现的数据解析 bug），见
[`docs/superpowers/specs/`](docs/superpowers/specs/)。

## 许可

代码以 [MIT](LICENSE) 发布。菜谱数据与照片的授权见上文「数据来源与授权」。
