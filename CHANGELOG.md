# 变更记录：1.1.2 → 1.3.1

## 1.3.1（2026-12-11）：合并 1.2.2 的播放器能力

1.3.0 的更名基于 1.2.1，因此漏掉了同一天发布的 1.2.2。本次把播放器补回来，并补上改名时的两处遗漏。

| 能力 | 说明 |
| --- | --- |
| **进度条拖动** | 按住进度条拖动，松手从目标位置播放；原版、资源包、自定义 ogg/wav/mp3 都支持 |
| **断点续播** | 暂停后再按空格从暂停位置继续，不再从头播 |
| **配置自动迁移** | 首次启动自动导入 `config/menumusic.json` 与 `config/menumusic/tracks/`，旧文件保留，可回退 |
| **防止双装** | `fabric.mod.json` 增加 `"breaks": {"menumusic": "*"}`，新旧 jar 同时存在时加载器直接拒绝启动 |
| 文案修正 | 按键分类从 `Menu Music` 改为 `Melody Selector`；英文副标题与中文统一带品牌名 |

进度条拖动/续播的实现在 `DEVELOPMENT.md` 第 4.8 节；26.3 与 26.4 均已实机验证（1:55 暂停，3.5 秒后仍为 1:55，恢复后到 1:58；日志 `Seeking 113.2s / 115.0s`）。

---

## 1.3.0（2026-12-11）：更名 Melody Selector

Modrinth 上已存在同名项目 `menumusic`（作者 nothub），为避免混淆，本项目全面更名。

| 项目 | 旧 | 新 |
| --- | --- | --- |
| 显示名 | Menu Music Selector | **Melody Selector** |
| modid | `menumusic` | **`melodyselector`** |
| Maven group / 包名 | `dev.menumusic` | **`dev.melodyselector`** |
| 资源命名空间 | `assets/menumusic` | **`assets/melodyselector`** |
| 翻译键前缀 | `menumusic.*` | **`melodyselector.*`** |
| 配置目录 | `config/menumusic/` | **`config/melodyselector/`** |
| 配置文件名 | `menumusic.json` | **`melodyselector.json`** |
| 子工程目录 | `menumusic/` `menumusic264/` | **`melodyselector/`** **`melodyselector264/`** |
| 产物 | `MelodySelector-1.2.1-mcXX.jar` | **`MelodySelector-1.3.0-mcXX.jar`** |

**迁移**：升级时把 `config/menumusic/` 重命名为 `config/melodyselector/`（`menumusic.json` 同理），已导入曲目与播放列表即可沿用。旧 jar 与新 jar **不要同时放入 `mods/`**，否则两个 modid 会同时加载并争夺 `MusicManager` 注入点。

**其他**：玩法、界面、功能与 1.2.1 完全一致，仅改名；两个 Minecraft 目标版本（26.3 / 26.4）均已重新打包。

---

## 1.2.1（2026-12-11）：适配 Minecraft 26.4 正式版

26.4 于 2026-12-08 发布。本次只做版本适配与一处 26.4 特有的交互修复，玩法与 1.2.0 完全一致。

| 项目 | 26.3 | 26.4 |
| --- | --- | --- |
| 目标版本 | 26.3 | 26.4（正式版） |
| Fabric API | `0.166.2+26.3` | `0.169.3+26.4` |
| Loom | `1.19-SNAPSHOT`（→1.19.6） | **`1.19.7`**（1.19.6 解析不了 `3.4.3-mojang`） |
| 版本约束 | `~26.3` | `>=26.4 <26.5` |
| 产物 | `MenuMusic-1.2.1-mc26.3.jar` | `MenuMusic-1.2.1-mc26.4.jar` |

**修复**

- **26.4 下空格无法暂停**：26.4 的 `Screen.keyPressed` 会先把事件交给聚焦控件，点过任意按钮后空格被当成"激活该按钮"消费。现在在 `super.keyPressed` 之前拦下空格；搜索框聚焦时仍让空格正常输入。

**适配**

- 26.4 正式版的客户端 API 与 26.4-pre-1 一致，源码无需改动，只换版本号与依赖。
- 构建侧：Loom 1.19.6 在 `LibraryContext.supportsJava19OrLater` 里把库版本按 `.` 切开逐段 `parseInt`，26.4 的 LWJGL 版本是 `3.4.3-mojang`，直接抛 `NumberFormatException`；升到 Loom 1.19.7 解决。
- 无头验证：26.4 的 renderpearl 默认跳过 CPU 类型的 Vulkan 设备，lavapipe 需要 `-Drenderpearl.vulkan.allowcpudevice=true`（仅测试环境，玩家不需要）。

**验证**（26.4 实机，2026-12-11）

启动与曲库加载、界面渲染、原版曲目播放/进度、自定义 WAV、播放列表 a→b 自动接续连续 8 轮（每轮 6 秒）、空格暂停、切歌、新建/加入列表——全部通过，无 `hs_err`。截图与日志见 `04-截图/26.4-验证/`、`05-验证证据/`。

---

## 1.2.0（2026-11-29）：播放列表与播放器

代码量：20 个 Java 文件 / 2460 行 → **24 个文件 / 4183 行**
语言条目：100 → **141**（`en_us` 与 `zh_cn` 各 141 条，新增 41 条）

## 一、新增功能

### 1. 播放列表

| 能力 | 说明 |
| --- | --- |
| 多列表 | 任意新建、改名、删除；名称 32 字符上限，重名自动加序号 |
| 编辑 | 行内 `∧ ∨ ✕` 上移 / 下移 / 移除；也可选中后走底部按钮 |
| 内置「我喜欢的音乐」 | 曲库每行右侧爱心一键收藏；只读 id `favorites`，不可删改 |
| 内置「最近播放」 | 自动记录最近 30 首，去重、最新在前；只读 id `recent` |
| 绑定 | 一个列表可同时绑定「主菜单」和「游戏内」，打勾即生效 |
| 互斥处理 | 「设为当前单曲」或「恢复原版」会自动解绑列表，避免"绑了列表但单曲不生效"的迷惑状态 |

配置新增字段：`playlists[]`、`currentPlaylist`、`menuPlaylist`、`gamePlaylist`、`repeat`。
老配置（1.1.2）读入时自动补齐内置列表；指向已删除列表的绑定会被清空（`sanitize`）。

### 2. 播放器

- **四种循环模式**：`sequential`（顺序，播完停）/ `loop`（列表循环）/ `one`（单曲循环）/ `shuffle`（随机，不重复当前首）。模式写进配置，重启保留。
- **传输控制**：上一首、播放/暂停、下一首、按槽位跳转。
- **暂停**：Mixin 在 `MusicManager.tick()` 的 `HEAD` 处 `cancel`，同时做到"当前曲目停住"和"不再挑新歌"；恢复只需 `restart()`。
- **进度**：`startedAt` 记录观察到当前曲目起播的时刻，暂停时把秒数存入 `elapsedAtPause`；显示时对总时长取模，解决试听/单曲循环重放同一 `SoundInstance` 导致 `0:11 / 0:06` 的问题。
- **音量**：直接操作 `SoundSource.MUSIC` 的 `OptionInstance` 并 `options.save()`，与原版音量滑条同源。
- **界面内键盘**：`空格` 播放/暂停、`←/→` 切歌、`回车` 主按钮、`F` 收藏。
- **游戏内默认页**：检测到 `minecraft.player != null` 时打开界面直接停在「游戏内音乐」页。

### 3. 界面

- 顶部三页签：`Menu music` / `In-game` / `Playlist`，当前页带 `"> "` 前缀。
- 播放列表页：`< 列表名 >` 选择器 + 新建/改名/删除 + 两个绑定开关。
- 底部播放条：进度条、`▶/⏸`、上一首/下一首、模式标签、音量图标与滑条、`m:ss / m:ss`、右侧信息/提示行。
- 曲目资料卡：悬停显示来源（原版/资源包/自定义）、时长、格式、文件路径、所属列表。
- 底部动作行按**最长文案**动态量宽，窗口过窄时等比压缩；页签宽度把 `"> "` 前缀算进去。

---

## 二、修复

| # | 问题 | 根因 | 修法 |
| --- | --- | --- | --- |
| 1 | **播 WAV/MP3 直接 SIGSEGV**（严重，1.1.2 遗留） | `AudioStream#read` 返回 `ByteBuffer.wrap(byte[])` 堆内缓冲；OpenAL 需要原生地址，LWJGL 对堆缓冲取到数组字段偏移 `0x10`，驱动按该地址 `memcpy` 即崩（崩溃报告 `si_addr=0x10`、`RSI=0x10`） | 新增 `AudioStreams.direct(...)`，WAV/MP3 解码输出统一 `allocateDirect` + `put`，并按帧对齐；ogg 路径本就返回 direct buffer，未动 |
| 2 | 底部 6 个按钮文字被裁、互相压字 | 宽度写死 `{64,76,76,76,80,48}`，"Set as current" 实际需要约 86px | 按最长译文量宽（`font.width(label) + 10`），超窗才等比压缩 |
| 3 | 页签文字贴边 | 页签宽度没算 `"> "` 前缀 | 量宽时把前缀一起量 |
| 4 | 播放列表选择器横跨整行、箭头贴到屏幕边 | 选择器宽度取 `listX + listWidth - selX` | 限制在 120–200px，名称居中绘制 |
| 5 | 小窗口下播放条与按钮重叠 | 固定 `barHeight`、`tabY` 与列表起点不联动 | `barHeight` 44/50 自适应，`listStart` 按页签类型偏移，挤压时整体上移 |
| 6 | 播放条时间显示 `0:11 / 0:06` | 重放同一 `SoundInstance` 时 id 不变，`observe()` 不重置计时 | 显示层对总时长取模；暂停态夹紧到总时长 |
| 7 | 事件查询可能串到别的命名空间 | `byEvent()` 只比路径 | 先比 namespace 再比 path |

---

## 三、文件级变更

**新增（4 个，共 636 行）**

| 文件 | 行数 | 职责 |
| --- | --- | --- |
| `Playlist.java` | 88 | 列表数据模型、内置列表判定、增删移 |
| `PlaylistPlayer.java` | 399 | 队列/游标/循环模式/暂停/进度/自然结束检测/最近播放 |
| `AudioStreams.java` | 50 | 把堆缓冲转成按帧对齐的直接缓冲 |
| `gui/PlaylistNameScreen.java` | 97 | 新建/重命名模态对话框 |

**修改（9 个）**

| 文件 | 变更 |
| --- | --- |
| `MelodySelector.java` | `overrideSituational` 重写：试听 > 暂停 > 菜单绑定 > 单曲；新增 `syncNaturalEnd` 调用、`registerAndWrap`、`stopNow`、`tick`；`removeCustom` 同步清理所有列表 |
| `MelodySelectorConfig.java` | 新增 5 个字段与列表 CRUD、收藏、绑定判定、`sanitize` |
| `MelodySelectorClient.java` | 3 个未绑定键位（播放/上一首/下一首）+ tick 驱动 |
| `gui/MusicScreen.java` | 584 → 1342 行，三页签 + 播放条 + 列表编辑 |
| `CustomAudio.java` | WAV/MP3 解码输出改直接缓冲；去掉 `Arrays` 依赖 |
| `TrackCatalog.java` | 曲库重建日志降为 DEBUG，避免导入时刷屏 |
| `mixin/MusicManagerMixin.java` | 新增暂停时取消 `tick` 的注入 |
| `lang/en_us.json` / `zh_cn.json` | 各 +41 条 |

---

## 四、兼容性与限制

- 配置文件路径、字段名保持向后兼容；1.1.2 的 `menuTrack` / `gameTrack` / `custom[]` 原样可用。
- 26.3 与 26.4-pre-1 的源码只差三处 API：`extractRenderState` 签名、`AbstractWidget.visible` → `setVisible`、`WeighedSoundEvents` 构造参数。
- **进度条目前只读**：拖动跳转需要能"从指定偏移开始解码"的 PCM 流，现有 `CustomAudio` 只能从头解，ogg 尤其麻烦，列为后续方向。
- 尚无播放列表导入/导出（`.m3u`）。
