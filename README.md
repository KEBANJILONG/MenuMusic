# 🎵 Menu Music Selector · 音乐选择器

> 一个 Fabric **客户端**模组：把 Minecraft 主菜单和游戏内的背景音乐换成任意一首曲目——原版自带的、资源包／其它模组添加的，或者你自己导入的 mp3 / wav / ogg。

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-26.3%20%2F%2026.4-62B47A?logo=mojangstudios&logoColor=white" alt="Minecraft">
  <img src="https://img.shields.io/badge/Mod%20Loader-Fabric-DBD0B4?logo=data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=" alt="Fabric">
  <img src="https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white" alt="Java 25">
  <img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="License: MIT">
  <img src="https://img.shields.io/badge/Version-1.1.2-9C6ADE" alt="Version 1.1.2">
</p>

**作者：Rix** · **版本 1.1.2** · 针对 **Minecraft Java 26.3 / 26.4**（Fabric Loader 0.20.1+，Java 25）

纯客户端模组，服务器无需安装；单人、多人、Realms 均可使用。

---

## 📸 截图

| | |
| --- | --- |
| ![](screenshots/01-title-screen.png) | ![](screenshots/02-options-entry.png) |
| ![](screenshots/03-music-list.png) | ![](screenshots/04-tooltip.png) |
| ![](screenshots/05-add-music.png) | ![](screenshots/06-modmenu-about.png) |
| ![](screenshots/07-keybinding-default.png) | |

---

## ✨ 功能

| 功能 | 说明 |
| --- | --- |
| 🎵 主菜单音乐 | 独立选择主菜单播放的曲目，可随时试听、切换、恢复原版 |
| 🌍 游戏内音乐 | 独立选择探索时播放的曲目（末影龙战与终末之诗保持原版） |
| 📚 全曲目列表 | 自动扫描客户端里所有 `sounds/music/**` 与 `sounds/records/**`，包含原版、资源包、其它模组加入的音乐 |
| 💬 详细悬浮信息 | 曲名／译名、作者、分类、**官方版本**、**官方添加时间**、**原始用途**（生物群系／维度／主菜单／唱片机）、时长、文件路径、自定义曲目的**个人导入时间**与来源、文件大小、备注 |
| 🎧 自定义音乐 | 导入 `.ogg` / `.wav` / `.mp3`，自动读取 Vorbis comment / ID3v2 / RIFF INFO 标签与真实时长 |
| 📥 三种导入方式 | 粘贴路径、系统文件选择框、把文件丢进 `config/menumusic/tracks/` 后点「扫描文件夹」 |
| ▶️ 试听 | 单击列表任意一行立即试听，不影响已保存的选择 |
| ⌨️ 快捷键 | **默认不绑定按键**，由你在「按键设置 → 菜单音乐」中自行指定 |
| 🚪 入口位置 | 原版「选项…」界面内，紧挨「音乐和声音…」；主菜单不加按钮 |
| 🧩 Mod Menu | 可选软依赖：装了就显示配置按钮，并在模组页显示 **作者 Rix** 与版本号；没装也能正常用 |

---

## 📥 安装

1. 安装 **Fabric Loader 0.20.1+**，游戏版本 26.3（或 26.4，使用对应 jar）。
2. 把 **Fabric API** 与 `MenuMusic-1.1.2-mc26.3.jar`（或 `MenuMusic-1.1.2-mc26.4-pre1.jar`）一起放进 `mods/`。
3. 启动游戏，进入 **选项…** ——「音乐和声音…」旁边会多出一个 **音乐选择…** 按钮（主菜单保持原样，不额外占位）。
   装了 **Mod Menu** 的话，也可以在模组列表里点本模组的配置按钮直接打开。

> 预编译 jar 位于本仓库 [`dist/`](dist/) 目录，也可在 [Releases](https://github.com/KEBANJILONG/MenuMusic/releases) 页下载（附 SHA256 校验）。

---

## 🎮 使用

- **打开界面**：「选项…」→「音乐选择…」；装了 Mod Menu 也可从模组列表进入。
- **快捷键（可选）**：本模组默认不占用任何按键。想用快捷键的话，到「选项… → 控制… → 按键绑定」里找到「菜单音乐 → 打开音乐选择器」，自行绑定一个键即可（主菜单 / 游戏中都能用）。
- **选择曲目**：上方两个页签切换「主菜单音乐 / 游戏内音乐」；用搜索框按曲名、作者、文件名过滤。
- **试听**：单击列表行；再点一次「停止试听」。
- **应用**：双击列表行，或选中后点「设为当前」。
- **恢复原版**：点「恢复原版」，该页签回到原版随机播放。
- **悬浮查看详情**：鼠标停在任意一行上，会弹出完整资料卡。

### 添加自己的音乐

1. 点「添加音乐…」。
2. 三种方式任选：
   - 「浏览文件…」打开系统文件选择框（多选）；
   - 把完整路径粘贴到输入框，点「导入路径」；
   - 点「打开文件夹」，把文件拖进 `config/menumusic/tracks/`，回来点「扫描文件夹」。
3. 文件会被复制到 `config/menumusic/tracks/`，随后在后台读取标签与时长，几秒后出现在列表最下方的「自定义」分类里。

支持格式：`.ogg`（Vorbis，最稳定，推荐）、`.wav`（PCM）、`.mp3`。导入时会解码一次以计算精确时长，因此首次导入大文件可能需要一两秒。

---

## 📁 文件位置

| 路径 | 内容 |
| --- | --- |
| `config/menumusic.json` | 当前选择、开关、已导入曲目清单 |
| `config/menumusic/tracks/` | 导入的音频文件 |
| `assets/menumusic/vanilla_music.json`（模组内） | 原版曲目资料库：标题、译名、作者、版本、日期、用途、备注，可自行解包修改后重打包 |

---

## 🛠️ 实现要点

- `Minecraft#getSituationalMusic` 在返回处被替换成自建的 `Music`（`minDelay = maxDelay = 0`，立即接续播放）。
- 每首曲目对应一个合成音效事件 `menumusic:track/...`，播放前写入 `SoundManager` 的注册表，内含唯一一个指向目标文件的 `Sound`。
- `SoundBufferLibrary#getStream` 拦截 `menumusic:` 命名空间，返回自建 PCM 流：
  - `.ogg` → 原版 `JOrbisAudioStream`
  - `.wav` → `javax.sound.sampled` 转 16bit PCM
  - `.mp3` → 内置 jlayer 解码（随 jar 打包）
- 因此音量滑条、淡入淡出、暂停、切维度停止等行为全部沿用原版音乐管理器，不需要自己维护计时器。

---

## ⚠️ 已知限制

- 末影龙战斗音乐与终末之诗不会被替换（避免破坏 Boss 战与结局演出）。
- 26.x 重写了音频引擎与 GUI 渲染管线，源码与 1.21.1 及更早版本**不兼容**；如需 1.21.1 版本需要单独分支移植。
- 资源包新增的音乐会自动出现在列表里，但资料卡里只有文件名推断出的标题，除非在 `vanilla_music.json` 中补充条目。

---

## 🔨 构建

```bash
./gradlew build
# 产物：build/libs/menumusic-1.1.2.jar
```

> 构建前需 `JAVA_HOME` 指向 JDK 25（Loom 1.19 要求），详见 `DEVELOPMENT.md` 第 8 节。

仓库里有两个工程目录，源码几乎相同，只有 GUI 接口适配不同：

| 目录 | 目标版本 | 说明 |
| --- | --- | --- |
| [`menumusic/`](menumusic/) | 26.3（正式版） | 主工程，`minecraft_version=26.3` |
| [`menumusic264/`](menumusic264/) | 26.4-pre-1（测试版） | 已适配 26.4 的 `extractRenderState(GuiGraphicsExtractor)`、`Math.clamp`、`WeighedSoundEvents(Component)` 等改动 |

切换到 26.4：进入 `menumusic264/` 执行 `./gradlew build`；等 26.4 正式版发布后若映射再变，只需同步修改这两个文件的调用签名。

---

## 📜 更新日志

- **1.1.2**：快捷打开按键改为**默认未指定**（不再占用 `M`），由玩家在「按键绑定 → 菜单音乐」里自行设置；Mod Menu 模组页显示作者 **Rix**；界面副标题加上 `by Rix` 署名。
- **1.1.0**：入口迁入原版「选项…」，主菜单不再加按钮；适配 Mod Menu 配置入口。
- **1.0.0**：首个版本。

---

## 📖 开发记录

架构说明、26.3/26.4 适配差异、踩坑记录与无头测试方法，见 [`DEVELOPMENT.md`](DEVELOPMENT.md)。

---

## 📄 许可

[MIT](LICENSE) © 2026 Rix
