<div align="center">

<h1>Melodia Quest</h1>

开源音乐客户端 [Melodia](https://github.com/ShuiGongYU/Melodia) 的 **Meta Quest 3（Horizon OS）适配版**

[![GitHub Release](https://img.shields.io/github/v/release/summerdream147/Melodia-Quest?style=flat-square&color=blue)](https://github.com/summerdream147/Melodia-Quest/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/summerdream147/Melodia-Quest/total?style=flat-square&color=orange)](https://github.com/summerdream147/Melodia-Quest/releases)
[![License](https://img.shields.io/badge/License-GPLv3-green?style=flat-square)](LICENSE)

[下载安装](#下载安装) · [Quest 版改动](#quest-版改动) · [构建](#构建) · [上游项目](https://github.com/ShuiGongYU/Melodia)

</div>

## 这是什么

把 Melodia 做成适合头显的版本：界面重新排成悬在空间里的窗口，左侧导航和底部播放条做成独立的 **空间胶囊**，配色换成 QuestUI 的 visionOS 风格，并针对手柄/指针上的悬停、点击做了适配。

登录网易云音乐、酷狗音乐、QQ 音乐等平台的核心听歌功能（搜索、歌单、每日推荐、歌词、本地音乐等）都来自上游 Melodia。

> 这是非官方分支，**只包含 Quest 版本**（包名 `com.lin0721.linmusic.quest`，应用名 Melodia Quest）。
> 手机、平板、Windows / Linux / macOS 桌面版请前往上游 [ShuiGongYU/Melodia](https://github.com/ShuiGongYU/Melodia)。

## Quest 版改动

### 空间胶囊：左侧导航 + 底部播放条

导航与底部播放条不再画在主窗口里，而是用 **Meta Spatial SDK** 的 `SpatialWindow` 做成贴附在主面板边上的独立子窗口（悬浮在真实空间里，可前后调整层级）：

- **左侧导航胶囊**：首页 / 搜索 / 音乐库 / 我的 等入口，悬停展开、选中高亮
- **底部音乐胶囊**：封面 + 歌名/歌手 + 播放控制 + 进度条，整条用玻璃质感圆角底 + 高光描边
- 图标按钮是 **48dp 正圆**（`CircleShape`）；信息条（封面 + 歌名）**左对齐**，未选中时也带一层淡淡的底色
- 颜色跟随应用的主题设置（亮 / 暗两套）

### 胶囊上的按钮

| 按钮 | 功能 |
| --- | --- |
| ⏮ / ⏯ / ⏭ | 上一首 / 播放暂停 / 下一首 |
| 🔀 模式（歌名右侧、❤ 左边） | 顺序播放 → 单曲循环 → 随机播放 循环切换，图标随状态变化 |
| ❤ | 喜欢 / 取消喜欢 |
| ☰ | 打开播放队列 |
| 封面 / 标题区 | 点击打开播放页 |

- **进度条在胶囊内部底边**：左 = 当前播放时间，中间 = 轨道 + 小圆点，右 = 歌曲总时长
- 支持**拖动进度条跳转**（松手时按比例 seek）
- 进度条上下间距、按钮间距做了适配（圆点不贴边）

### 胶囊位置可调

`设置 → 外观 → 空间胶囊位置` 里可以分别调整两个胶囊：

- 上 / 下 / 左 / 右 每次移动 4dp，前 / 后 调整 ±Z 档位（-5..5）
- 每个胶囊都有「恢复默认」，「两个胶囊都恢复默认」一键还原
- 当前默认值：导航 X 102dp · Y -12dp · Z 0；底部胶囊 X 8dp · Y -30dp · Z 5
- 位置保存在 `SharedPreferences`（`quest_spatial_layout`）

### 播放页

- 宽屏播放页**去掉了进度条**，以及和底部胶囊重复的功能按钮：上一首/播放暂停/下一首、随机/循环、喜欢、输出设备、队列
- 保留：封面（滑动切歌）、歌名歌手、歌词、音质、翻译/歌词设置、分享、评论、更多等
- 修掉了界面边缘的灰色描边/黑边问题（窗口边缘、内容 padding）

### QuestUI 主题

- 仓库内含本地模块 **`quest-ui/`**（`dev.questui`）：visionOS 风格的控件、配色与玻璃效果
- `MelodiaTheme` 内层套 `QuestTheme`，再用回 Melodia 自己按亮/暗设置算出的 `colorScheme`，所以应用背景和控件颜色会跟随「深色 / 浅色 / 跟随系统」切换
- 应用背景恢复不透明（去掉了之前试过的透明 / Haze / 窗口级模糊）

### 其他

- 首页顶栏改为透明（去掉 `paneBackdrop` 底色）
- 主页 / 歌单列表 / 播放页等均按 Quest 窗口尺寸（1280×720dp）适配

## 下载安装

到 [Releases](https://github.com/summerdream147/Melodia-Quest/releases) 下载最新 APK：

- 文件名：`Melodia-Quest-v<版本>-quest.apk`
- 安装：`adb install -r Melodia-Quest-v<版本>-quest.apk`，或直接在 Quest 里侧载
- 适用于 **Meta Quest 3 / Horizon OS**（依赖 Meta Spatial SDK 的空间窗口能力）

## 构建

环境：JDK 21、Android SDK（编译 SDK 37 / minSdk 26）、项目自带 Gradle Wrapper 9.3.1。

Windows 下构建 Quest Release APK（为避免内存不足，单 worker 并跳过 lint）：

```bash
./gradlew :app:assembleRelease \
  -PreleaseVersionName=2.9.33-quest \
  -PreleaseVersionCode=2093300 \
  --max-workers=1 \
  -x lintVitalAnalyzeRelease -x lintVitalReportRelease -x lintVitalRelease
```

产物：`app/build/outputs/apk/release/Melodia-v<版本>-quest-release.apk`

> 桌面端 / 手机端的完整构建说明（JDK、Node、libmpv 等）请见上游 [Melodia README](https://github.com/ShuiGongYU/Melodia)。

## 目录结构（Quest 相关）

```
app/src/main/java/com/lin0721/linmusic/
├── quest/                          # Quest 适配
│   ├── QuestSpatialShell.kt        # 主窗口 + 两个 SpatialWindow 空间胶囊
│   ├── QuestNavPill.kt             # 左侧导航胶囊内容
│   ├── QuestNavBridge.kt           # 导航状态桥
│   ├── QuestVisionAppleMusicShell.kt  # 底部胶囊内容 / 状态发布器
│   ├── QuestDockBridge.kt          # 底部胶囊 ↔ 主窗口 状态桥
│   ├── QuestCapsuleColors.kt       # 胶囊主题配色（亮/暗）
│   ├── QuestSpatialLayoutStore.kt  # 胶囊位置存储（SharedPreferences）
│   └── QuestPlayerRequests.kt      # 胶囊 → 播放页 请求（歌词/队列）
├── feature/settings/ui/QuestSpatialLayoutSettings.kt  # 设置→外观→空间胶囊位置
└── core/ui/theme/…                 # QuestUI 主题接入
quest-ui/                           # QuestUI 本地模块（dev.questui 控件与配色）
```

## 许可与致谢

- 基于 [ShuiGongYU/Melodia](https://github.com/ShuiGongYU/Melodia)，遵循 **GPLv3**（见 [LICENSE](LICENSE)）
- 空间窗口使用 Meta Spatial SDK；界面视觉参考 QuestUI / visionOS 风格
- 感谢上游 Melodia 的开发者
