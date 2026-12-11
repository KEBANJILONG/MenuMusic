# 🎵 Melody Selector · 音乐选择器

> 把 Minecraft 主菜单和游戏内的背景音乐换成任意曲目——原版曲库任选，或导入你自己的歌。自带播放列表、内置播放器、丰富的元数据提示，界面中英双语。

一个 Fabric **客户端**模组，支持 **Minecraft 26.3 / 26.4**，需要 **Java 25**。

> ⚠️ **关于改名**：本项目原名 `MenuMusic`，1.2.1 之前使用 modid `menumusic`。为避免与 Modrinth 上同名项目混淆，自 v1.3.0 起统一更名为 **Melody Selector**：
> - modid：`menumusic` → **`melodyselector`**
> - 包名：`dev.menumusic` → **`dev.melodyselector`**
> - 配置目录：`config/menumusic/` → **`config/melodyselector/`**
>
> 升级时**无需手动搬配置**：首次启动会自动读取旧的 `config/menumusic.json` 与 `config/menumusic/tracks/`，复制到新位置（旧文件保留，可随时回退）。

---

## ✨ 功能

| 特性 | 说明 |
|---|---|
| 原版曲库任选 | 内置全部原版曲目资料：标题、译名、作者、版本、日期、用途 |
| 自定义音乐 | 导入 WAV / MP3 / OGG，自动读取时长与标签 |
| 三种导入方式 | 粘贴路径、系统文件选择框、把文件丢进 `config/melodyselector/tracks/` 后点「扫描文件夹」 |
| 播放列表 | 自由创建、重命名，循环 / 随机 / 单曲 |
| 内置播放器 | 试听、进度、音量、切歌，主菜单与游戏内都可用；**进度条可拖动跳转**，暂停后从原位置继续 |
| 元数据提示 | 悬停即可看到曲目来源、作者、添加时间等 |
| 中英双语 | 界面与提示均为双语 |

## 📦 安装

1. 安装 **Fabric Loader**（≥ 0.20.1）与 **Fabric API**。
2. 需要 **Java 25**。
3. 把对应 jar 放进 `mods/`：
   - Minecraft **26.3** → `MelodySelector-1.3.1-mc26.3.jar`
   - Minecraft **26.4** → `MelodySelector-1.3.1-mc26.4.jar`
4. 可选：安装 **Mod Menu**，在模组列表里直接打开设置。

> 预编译 jar 位于本仓库 [`dist/`](dist/)，也可在 [Releases](https://github.com/KEBANJILONG/MelodySelector/releases) 页下载（附 SHA256 校验）。
> Modrinth：[`melody-selector`](https://modrinth.com/mod/melody-selector)

## 🎮 使用

- **打开界面**：主菜单 / 游戏内的「音乐选择」按钮，或 `M` 键（默认未绑定，可在「控制 → Melody Selector」中自行设置）。
- **选择曲目**：「主菜单音乐」「游戏内音乐」两个分页，搜索后点「设为当前」；「恢复原版」随时还原。
- **试听**：点「试听」即可预览，不改变当前设置。
- **跳转**：按住播放条上的进度条拖动，松手从目标位置播放。
- **续播**：按空格暂停，再按一次从暂停的位置继续（不会从头播）。
- **添加音乐**：「添加音乐…」→ 浏览文件 / 粘贴路径 / 丢进 `config/melodyselector/tracks/` 后扫描。

## 📁 文件位置

| 路径 | 内容 |
|---|---|
| `config/melodyselector.json` | 当前选择、开关、播放列表、循环模式、已导入曲目清单 |
| `config/melodyselector/tracks/` | 导入的音频文件 |
| `assets/melodyselector/vanilla_music.json`（模组内） | 原版曲目资料库：标题、译名、作者、版本、日期、用途、备注 |

## 🔧 从源码构建

```bash
cd melodyselector      && ./gradlew build   # 26.3
cd melodyselector264   && ./gradlew build   # 26.4（需 Loom 1.19.7+）
```

| 目录 | 目标版本 | 说明 |
|---|---|---|
| [`melodyselector/`](melodyselector/) | 26.3 | 主工程，`minecraft_version=26.3` |
| [`melodyselector264/`](melodyselector264/) | 26.4 | 适配 `extractRenderState(GuiGraphicsExtractor)`、`setVisible`、`Math.clamp` 等改动；Loom 1.19.7+ |

## 🧩 兼容性

- 纯客户端模组，**无需安装在服务端**。
- 与 Freecam、Sodium 等客户端优化模组无冲突。
- 修改了 `MusicManager` / `SoundBufferLibrary` 的少量注入点，与其他音乐类模组叠加时建议实际测试。
- 旧版 `menumusic` 与新模组**不能同时安装**：`fabric.mod.json` 里声明了 `breaks`，同时存在时加载器会直接拒绝启动并提示原因。

## 📜 许可

MIT。详见 [LICENSE](LICENSE)。

---

# 🎵 Melody Selector

> Replace Minecraft's title screen and in-game background music with any track you like — pick from the full vanilla library or import your own. Comes with playlists, a built-in player and rich metadata tooltips, in English and Chinese.

A Fabric **client-side** mod for **Minecraft 26.3 / 26.4**, requiring **Java 25**.

> ⚠️ **Renamed**: this project was previously called `MenuMusic` with the modid `menumusic`. To avoid confusion with a similarly named project on Modrinth, from v1.3.0 it is **Melody Selector**:
> - modid: `menumusic` → **`melodyselector`**
> - package: `dev.menumusic` → **`dev.melodyselector`**
> - config folder: `config/menumusic/` → **`config/melodyselector/`**
>
> No manual migration needed: on first launch the mod imports `config/menumusic.json` and `config/menumusic/tracks/` into the new location. The old files are kept, so you can roll back at any time.

---

## ✨ Features

| Feature | Details |
|---|---|
| Full vanilla library | Metadata for every vanilla track: title, translation, author, version, date, usage |
| Custom music | Import WAV / MP3 / OGG; duration and tags are read automatically |
| Three import methods | Paste a path, use the system file picker, or drop files into `config/melodyselector/tracks/` and hit "Scan folder" |
| Playlists | Create and rename freely; loop / shuffle / single-track |
| Built-in player | Preview, progress, volume and skipping, in the menu and in-game; **drag the progress bar to seek**, resume from where you paused |
| Metadata tooltips | Hover to see a track's source, author, added time and more |
| Bilingual UI | English and Chinese throughout |

## 📦 Installation

1. Install **Fabric Loader** (≥ 0.20.1) and **Fabric API**.
2. Requires **Java 25**.
3. Drop the matching jar into `mods/`:
   - Minecraft **26.3** → `MelodySelector-1.3.1-mc26.3.jar`
   - Minecraft **26.4** → `MelodySelector-1.3.1-mc26.4.jar`
4. Optional: install **Mod Menu** to open the settings right from the mod list.

> Prebuilt jars live in [`dist/`](dist/) and on the [Releases](https://github.com/KEBANJILONG/MelodySelector/releases) page (with SHA256 checksums).
> Modrinth: [`melody-selector`](https://modrinth.com/mod/melody-selector)

## 🎮 Usage

- **Open the UI**: the "Music Selection" button in the title screen / in-game, or press `M` (unbound by default; bind it under Controls → Melody Selector).
- **Choose a track**: two tabs, "Menu music" and "In-game music"; search, then click "Set as current". "Restore vanilla" reverts any time.
- **Preview**: click "Preview" to listen without changing your current selection.
- **Seek**: drag the progress bar and release to jump to that position.
- **Resume**: press Space to pause, press it again to continue from the same spot.
- **Add music**: Add Music… → browse / paste a path / drop into `config/melodyselector/tracks/` and scan.

## 📁 File locations

| Path | Contents |
|---|---|
| `config/melodyselector.json` | Current selection, toggles, playlists, loop mode, imported tracks |
| `config/melodyselector/tracks/` | Imported audio files |
| `assets/melodyselector/vanilla_music.json` (in the mod jar) | Vanilla track metadata: title, translation, author, version, date, usage, notes |

## 🔧 Building from source

```bash
cd melodyselector      && ./gradlew build   # 26.3
cd melodyselector264   && ./gradlew build   # 26.4 (requires Loom 1.19.7+)
```

| Folder | Target | Notes |
|---|---|---|
| [`melodyselector/`](melodyselector/) | 26.3 | Main project, `minecraft_version=26.3` |
| [`melodyselector264/`](melodyselector264/) | 26.4 | Adapts `extractRenderState(GuiGraphicsExtractor)`, `setVisible`, `Math.clamp`, etc.; Loom 1.19.7+ |

## 🧩 Compatibility

- Client-side only — **no server installation needed**.
- No conflicts with client-side optimization mods such as Sodium or Freecam.
- Injects into a few `MusicManager` / `SoundBufferLibrary` points; test in practice when stacking with other music mods.
- The legacy `menumusic` mod and this one **cannot be installed together**: `fabric.mod.json` declares `breaks`, so the loader refuses to start and explains why.

## 📜 License

MIT. See [LICENSE](LICENSE).
