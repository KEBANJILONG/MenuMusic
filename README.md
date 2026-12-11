# 🎵 Menu Music Selector · 音乐选择器

> 一个 Fabric **客户端**模组：把 Minecraft 主菜单和游戏内的背景音乐换成任意曲目——原版自带的、资源包／其它模组添加的，或者你自己导入的 mp3 / wav / ogg；并自带一个完整的**播放列表播放器**（循环、随机、单曲循环、上一首/下一首、暂停、进度条、音量）。
>
> A Fabric **client-side** mod that lets you replace the Minecraft main-menu and in-game background music with *any* track — vanilla, from resource packs / other mods, or your own mp3 / wav / ogg — and ships a full **playlist player** (loop, shuffle, repeat-one, prev/next, pause, progress bar, volume).

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-26.3%20%2F%2026.4-62B47A?logo=mojangstudios&logoColor=white" alt="Minecraft 26.3 / 26.4">
  <img src="https://img.shields.io/badge/Mod%20Loader-Fabric-DBD0B4" alt="Fabric">
  <img src="https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white" alt="Java 25">
  <img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="License: MIT">
  <img src="https://img.shields.io/badge/Version-1.2.1-9C6ADE" alt="Version 1.2.1">
</p>

**作者 / Author: Rix** · **版本 / Version 1.2.1** · **Minecraft Java 26.3 / 26.4**（Fabric Loader 0.20.1+，Java 25）

纯客户端模组，服务器无需安装；单人、多人、Realms 均可使用。
Pure client-side mod — the server does not need it. Works in single-player, multiplayer and Realms.

<p align="center"><b>🇨🇳 中文</b> · <a href="#english">🇬🇧 English</a></p>

---

## 中文

### 📸 截图

| | |
| --- | --- |
| ![](screenshots/01-title-screen.png) | ![](screenshots/02-options-entry.png) |
| ![](screenshots/03-music-list.png) | ![](screenshots/04-playlist.png) |
| ![](screenshots/05-tooltip.png) | ![](screenshots/06-add-music.png) |
| ![](screenshots/07-modmenu-about.png) | ![](screenshots/08-keybinding-default.png) |

### ✨ 功能

| 功能 | 说明 |
| --- | --- |
| 主菜单音乐 | 独立选择主菜单播放的曲目，可随时试听、切换、恢复原版 |
| 游戏内音乐 | 独立选择探索时播放的曲目（末影龙战与终末之诗保持原版） |
| **播放列表** | 自建任意多个列表，随意改名／删除／上下移动／移除条目；列表可直接接管主菜单或游戏内音乐 |
| **循环模式** | 顺序、列表循环、单曲循环、随机四种模式，点播放条上的模式标签切换，选择会被记住 |
| **播放控制** | 播放／暂停、上一首／下一首、实时进度条、已播／总时长、音乐音量滑条（与原版共用） |
| **我喜欢的音乐** | 曲库每行右侧心形按钮一键收藏，收藏自动进入内置列表「我喜欢的音乐」 |
| **最近播放** | 自动记录最近放过的 30 首，方便回头再找 |
| 全曲目列表 | 自动扫描 `sounds/music/**` 与 `sounds/records/**`，含原版、资源包、其它模组的音乐 |
| 详细悬浮信息 | 曲名／译名、作者、分类、官方版本、官方添加时间、原始用途、时长、文件路径、导入时间与来源、大小、备注 |
| 自定义音乐 | 导入 `.ogg` / `.wav` / `.mp3`，自动读取 Vorbis comment / ID3v2 / RIFF INFO 标签与真实时长 |
| 三种导入方式 | 粘贴路径、系统文件选择框、把文件丢进 `config/menumusic/tracks/` 后点「扫描文件夹」 |
| 试听 | 单击列表任意一行立即试听，不影响已保存的选择 |
| 快捷键 | **默认不绑定按键**，由你在「按键设置 → 菜单音乐」中自行指定 |
| 入口位置 | 原版「选项…」界面内，紧挨「音乐和声音…」；主菜单不加按钮 |
| Mod Menu | 可选软依赖：装了就显示配置按钮，并在模组页显示作者 Rix 与版本号 |
| 中英双语界面 | 界面与全部文案内置 `zh_cn` / `en_us` 两套语言（141 条） |

### 📥 安装

1. 安装 **Fabric Loader 0.20.1+**，游戏版本 26.3 或 26.4。
2. 把 **Fabric API** 与对应 jar 一起放进 `mods/`：
   - Minecraft **26.3** → `MenuMusic-1.2.1-mc26.3.jar`
   - Minecraft **26.4** → `MenuMusic-1.2.1-mc26.4.jar`
3. 启动游戏，进入 **选项…** ——「音乐和声音…」旁边会多出一个 **音乐选择…** 按钮。
   装了 **Mod Menu** 也可从模组列表点配置按钮直接打开。

> 预编译 jar 位于本仓库 [`dist/`](dist/)，也可在 [Releases](https://github.com/KEBANJILONG/MenuMusic/releases) 页下载（附 SHA256 校验）。

### 🎮 使用

界面分三个页签：**主菜单音乐 / 游戏内音乐 / 播放列表**，底部是同一条播放条。

- **打开界面**：「选项…」→「音乐选择…」；在主菜单打开默认停在「主菜单音乐」，在存档里打开默认停在「游戏内音乐」。
- **快捷键（可选）**：默认不占用任何按键；到「按键绑定」找到「菜单音乐 → 打开音乐选择器」自行绑定。
- **播放条**：◀◀ / ▶❚❚ / ▶▶、进度条 + `已播 / 总长`、模式标签、音量滑条、右下角当前绑定信息。
- **界面内键盘**：`空格` 播放/暂停、`←` `→` 上一首/下一首、`回车` 主按钮、`F` 收藏当前曲目。
- **曲库页签**：搜索过滤；单击试听、双击或点「设为当前」应用；点「恢复原版」回到原版随机播放。
- **播放列表页签**：`< 名称 >` 切换列表 + 新建/改名/删除；「加入列表」；行内 `∧ ∨ ✕` 上下移/移除；可绑定到主菜单或游戏内。
  「我喜欢的音乐」「最近播放」是内置列表（后者只读自动维护）。
- **添加音乐**：「添加音乐…」→ 浏览文件 / 粘贴路径 / 丢进 `config/menumusic/tracks/` 后扫描。

> 播放列表与「单曲」互斥：绑定列表后该场景交给列表接管；点「设为当前」或「恢复原版」会自动解绑。

支持格式：`.ogg`（Vorbis，最稳定，推荐）、`.wav`（PCM）、`.mp3`。

### 📁 文件位置

| 路径 | 内容 |
| --- | --- |
| `config/menumusic.json` | 当前选择、开关、播放列表、循环模式、已导入曲目清单 |
| `config/menumusic/tracks/` | 导入的音频文件 |
| `assets/menumusic/vanilla_music.json`（模组内） | 原版曲目资料库：标题、译名、作者、版本、日期、用途、备注 |

### ⚠️ 已知限制

- 末影龙战斗音乐与终末之诗不会被替换（保护 Boss 战与结局演出）。
- 进度条目前只读，暂不支持拖动跳转（后续版本）。
- 26.x 重写了音频引擎与 GUI 渲染管线，与 1.21.1 及更早版本**不兼容**，需单独分支移植。
- 资源包新增曲目只能按文件名推断标题，除非在 `vanilla_music.json` 补条目。

### 🔨 构建

```bash
cd menumusic      && ./gradlew build   # 26.3
cd menumusic264   && ./gradlew build   # 26.4（需 Loom 1.19.7+）
```

仓库里有两个工程目录，源码几乎相同，只有 GUI 接口适配不同：

| 目录 | 目标版本 | 说明 |
| --- | --- | --- |
| [`menumusic/`](menumusic/) | 26.3 | 主工程，`minecraft_version=26.3` |
| [`menumusic264/`](menumusic264/) | 26.4 | 适配 `extractRenderState(GuiGraphicsExtractor)`、`setVisible`、`Math.clamp` 等改动；Loom 1.19.7+ |

### 📜 更新日志

- **1.2.1**：适配 **Minecraft 26.4 正式版**；新增 `-mc26.4.jar`；修复 26.4 下空格无法暂停；26.4 实机验证通过。
- **1.2.0**：新增播放列表（自建／我喜欢的音乐／最近播放／绑定场景）、四种循环模式、完整播放条、页签内键盘操作；修复 **WAV / MP3 播放崩溃（SIGSEGV）**。
- **1.1.2**：快捷键默认未指定；Mod Menu 显示作者 Rix。
- **1.1.0**：入口迁入原版「选项…」；适配 Mod Menu。
- **1.0.0**：首个版本。

完整变更见 [`CHANGELOG.md`](CHANGELOG.md)，技术实现见 [`DEVELOPMENT.md`](DEVELOPMENT.md)。

### 📄 许可

[MIT](LICENSE) © 2026 Rix

---

<h2 id="english">English</h2>

### 📸 Screenshots

See the gallery above — title screen, options entry, music library, playlist editor, track tooltip, add-music dialog, Mod Menu page, and the default (unbound) keybinding.

### ✨ Features

| Feature | Description |
| --- | --- |
| Main-menu music | Pick the track played on the title screen; preview, switch, or restore vanilla anytime |
| In-game music | Pick the exploration track (Ender-dragon fight & End credits stay vanilla) |
| **Playlists** | Create any number of lists; rename / delete / reorder / remove items; a list can take over the main-menu or in-game music |
| **Loop modes** | Sequential, loop-all, repeat-one, shuffle — toggle from the player bar, remembered across restarts |
| **Playback** | Play/pause, prev/next, live progress bar, elapsed / total time, music volume slider (shared with vanilla) |
| **Favorites** | One-click heart on each row adds the track to the built-in "Favorites" list |
| **Recently played** | Automatically tracks the last 30 tracks |
| Full track list | Scans every `sounds/music/**` and `sounds/records/**` — vanilla, resource packs, other mods |
| Rich tooltips | Title / translation, author, category, official version, release date, original usage, duration, file path, import time & source, size, notes |
| Custom music | Import `.ogg` / `.wav` / `.mp3`, reading Vorbis comment / ID3v2 / RIFF INFO tags and the true duration |
| Three import methods | Paste a path, use the system file picker, or drop files into `config/menumusic/tracks/` and hit "Scan folder" |
| Preview | Click any row to preview instantly without changing your saved choice |
| Keybinding | **Unbound by default** — set your own key under Controls → Menu Music |
| Entry point | Inside the vanilla **Options…** screen, right next to "Music & Sounds…"; no extra title-screen button |
| Mod Menu | Optional soft dependency: shows a config button and the author Rix + version |
| Bilingual UI | `zh_cn` and `en_us` language files built in (141 entries each) |

### 📥 Installation

1. Install **Fabric Loader 0.20.1+**, Minecraft **26.3** or **26.4**.
2. Drop **Fabric API** and the matching jar into `mods/`:
   - Minecraft **26.3** → `MenuMusic-1.2.1-mc26.3.jar`
   - Minecraft **26.4** → `MenuMusic-1.2.1-mc26.4.jar`
3. Launch, open **Options…** — a new **Music Selector…** button appears next to "Music & Sounds…".
   With **Mod Menu** installed you can also open it from the mod list.

> Prebuilt jars live in [`dist/`](dist/) and on the [Releases](https://github.com/KEBANJILONG/MenuMusic/releases) page (with SHA256 checksums).

### 🎮 Usage

The screen has three tabs — **Menu music / In-game / Playlist** — with a shared player bar at the bottom.

- **Open**: Options… → Music Selector…; opening from the title screen defaults to "Menu music", from a world to "In-game".
- **Keybinding (optional)**: no key is bound by default; bind one under Controls → Menu Music → Open music selector.
- **Player bar**: prev / play-pause / next, progress bar + `elapsed / total`, mode label, volume slider, and the current binding info in the bottom-right.
- **In-screen keys**: `Space` play/pause, `←`/`→` prev/next, `Enter` primary action, `F` favorite the selected track.
- **Library tabs**: search to filter; click to preview, double-click or "Set as current" to apply; "Restore vanilla" returns to vanilla shuffle.
- **Playlist tab**: `< name >` switcher with new / rename / delete; "Add to list"; per-row `∧ ∨ ✕` to move up/down/remove; bind a list to the main menu or in-game music.
  "Favorites" and "Recently played" are built-in lists (the latter read-only, auto-maintained).
- **Add music**: Add Music… → browse / paste path / drop into `config/menumusic/tracks/` then scan.

> Playlists and single tracks are mutually exclusive: binding a list hands that context to the list; "Set as current" or "Restore vanilla" unbinds it automatically.

Supported formats: `.ogg` (Vorbis, recommended), `.wav` (PCM), `.mp3`.

### 📁 File locations

| Path | Content |
| --- | --- |
| `config/menumusic.json` | Current selection, toggles, playlists, loop mode, imported tracks |
| `config/menumusic/tracks/` | Imported audio files |
| `assets/menumusic/vanilla_music.json` (in the mod jar) | Vanilla track metadata: title, translation, author, version, date, usage, notes |

### ⚠️ Known limitations

- The Ender-dragon fight music and End credits are never replaced (to protect the boss fight and ending).
- The progress bar is read-only for now; seeking is not supported yet.
- 26.x rewrote the audio engine and GUI pipeline — **incompatible** with 1.21.1 and earlier (needs a separate port).
- Tracks added by resource packs show a title inferred from the file name unless you add an entry to `vanilla_music.json`.

### 🔨 Building

```bash
cd menumusic      && ./gradlew build   # 26.3
cd menumusic264   && ./gradlew build   # 26.4 (requires Loom 1.19.7+)
```

Two project directories share almost all code; only the GUI API shims differ:

| Directory | Target | Notes |
| --- | --- | --- |
| [`menumusic/`](menumusic/) | 26.3 | Main project, `minecraft_version=26.3` |
| [`menumusic264/`](menumusic264/) | 26.4 | Adapts `extractRenderState(GuiGraphicsExtractor)`, `setVisible`, `Math.clamp`, etc.; Loom 1.19.7+ |

### 📜 Changelog

- **1.2.1** — Adapted to **Minecraft 26.4 stable**; new `-mc26.4.jar`; fixed Space-to-pause on 26.4; verified in-game.
- **1.2.0** — Added playlists (custom / favorites / recently played / scene binding), four loop modes, a full player bar, in-tab keyboard shortcuts; fixed the **WAV/MP3 playback crash (SIGSEGV)**.
- **1.1.2** — Keybinding unbound by default; Mod Menu shows author Rix.
- **1.1.0** — Entry moved into vanilla Options…; Mod Menu config entry.
- **1.0.0** — First release.

See [`CHANGELOG.md`](CHANGELOG.md) for details and [`DEVELOPMENT.md`](DEVELOPMENT.md) for the technical write-up.

### 📄 License

[MIT](LICENSE) © 2026 Rix
