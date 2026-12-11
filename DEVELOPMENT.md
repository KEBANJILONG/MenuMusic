# 开发记录与经验 · Melody Selector

> 这份文档记录模组从 0 到 1.3.1 的完整过程：需求怎么变、架构怎么定、哪些坑踩过、怎么验证的。
> 面向后续维护者（也可能是几个月后的自己）。所有结论都在 Minecraft 26.3 / 26.4 实机验证过（26.4 于 2026-12-11 补测）。

---

## 1. 一页速览

| 项目 | 内容 |
| --- | --- |
| 模组名 | Melody Selector（`melodyselector`） |
| 作者 | Rix |
| 当前版本 | 1.3.1 |
| 目标环境 | Minecraft Java 26.3 / 26.4（正式版），Fabric Loader 0.20.1+，Java 25 |
| 环境类型 | 纯客户端（`environment: client`），服务器无需安装 |
| 代码量 | Java 约 4510 行（24 个文件）+ 93 条原版曲目资料 JSON（1116 行） |
| 核心依赖 | Fabric API（必需）、Mod Menu（可选软依赖）、jlayer 1.0.1（打包进 jar，用于 MP3） |
| 构建 | Gradle + Fabric Loom 1.19，产出 `melodyselector-<version>.jar` |

功能一句话：把主菜单和游戏内的背景音乐替换成任意一首歌——原版自带、资源包/其它模组提供的，或玩家自己导入的 ogg / wav / mp3，并在悬停时显示这首曲子的完整资料。

---

## 2. 需求演进

| 轮次 | 用户诉求 | 关键决策 | 版本 |
| --- | --- | --- | --- |
| 1 | 可选主菜单音乐、可自己加音乐、可选游戏内所有已有音乐、悬停显示详细资料（官方/个人添加时间、官方版本、原始用途） | 做「全量曲目列表 + 双页签 + 资料卡」；元数据不靠猜，内置 93 条原版曲目 JSON | 1.0.0 |
| 2 | 「音乐选择」放进「选项…」，不占初始菜单位置；适配 Mod Menu | 放弃标题界面按钮，Mixin 进原版 `OptionsScreen` 网格；Mod Menu 走 `compileOnly` 软依赖 + 独立 entrypoint | 1.1.0 |
| 3 | 默认不要快捷键（用户自己设）、Mod 菜单里写开发者 Rix、版本改 1.1.2 | `InputConstants.UNKNOWN.getValue()` 注册未绑定键；`authors: ["Rix"]`；双工程升版 | 1.1.2 |
| 4 | 「加个循环播放列表之类的东西，再加点播放器该有的功能」 | 不自己造播放器，而是**搭在原版 `MusicManager` 上**：只维护队列与游标，播完检测交给 `SoundManager.isActive`；配合播放条、四种循环模式、收藏与最近播放 | 1.2.0 |
| 5 | 「现在已经有了 26.4 的正式版了，兼容它」 | 改目标版本 + 升 Loom（1.19.6 解析不了 `3.4.3-mojang`）+ 实机跑通；顺手修了 26.4 下空格被聚焦按钮吞掉的问题 | 1.2.1 |

第三轮三个改动都很小，但都要**实机验证**：默认键 -1 会不会被注册器拒绝、Mod Menu 到底读哪个字段显示作者、旧 `options.txt` 里的 M 会不会"复活"。

---

## 3. 架构总览

### 3.1 模块职责

| 文件 | 作用 |
| --- | --- |
| `MelodySelector.java` | 中枢：配置、曲目索引、合成 `SoundEvent`、决定"现在该放哪首"、试听/重启 |
| `MelodySelectorClient.java` | 入口：注册按键分类与键位、每 tick 引导初始化、处理快捷键 |
| `MelodySelectorConfig.java` | `config/melodyselector.json` 读写，字段含双页签选择、开关、自定义曲目列表 |
| `TrackCatalog.java` | 扫描 `sounds/music/**` 与 `sounds/records/**`（含资源包/其它模组），合并自定义曲目 |
| `Track.java` | 统一曲目模型（标题、作者、分类、来源、时长、事件 ID、资料字段） |
| `VanillaMeta.java` | 读取内置 `vanilla_music.json`，给原版曲目补资料 |
| `CustomTrack.java` | 玩家导入的一条记录（文件名、显示名、导入时间、大小、路径） |
| `CustomAudio.java` | ogg / wav / mp3 → PCM `AudioStream`；顺带算精确时长 |
| `MediaProbe.java` / `OggInfo.java` | 读 Vorbis comment、ID3v2、RIFF INFO 标签与容器信息 |
| `gui/MusicScreen.java` | 主界面：双页签、搜索、滚动列表、试听、应用、自绘资料卡 |
| `gui/AddMusicScreen.java` | 导入界面：路径输入、文件选择框、扫描 `tracks/` 文件夹 |
| `mixin/MinecraftMixin.java` | 在 `getSituationalMusic` 返回处替换原版选曲 |
| `mixin/SoundBufferLibraryMixin.java` | 拦截 `getStream`，为 `melodyselector:` 路径提供自建音频流 |
| `mixin/SoundManagerAccessor.java` | 拿到 `SoundManager.registry` 写权限 |
| `mixin/MusicManagerAccessor.java` | 读当前曲目、把 `nextSongDelay` 清零以立即切歌 |
| `mixin/MusicManagerMixin.java` | 让"正在播放"提示显示歌名而不是原始 key |
| `mixin/OptionsScreenMixin.java` | 把「音乐选择…」插进原版选项网格 |
| `compat/ModMenuIntegration.java` | `ModMenuApi` 实现，把选择界面暴露为配置页 |

### 3.2 播放链路

```
玩家点「应用」
   └─ MelodySelectorConfig 写入 config/melodyselector.json（menuTrack / gameTrack）
        └─ MelodySelector.restart()：MusicManager.stopPlaying() + nextSongDelay = 0
             └─ 原版下一 tick 调 Minecraft.getSituationalMusic()
                  └─ MinecraftMixin 在 RETURN 处拦截
                       ├─ 主菜单：vanilla == Musics.MENU 且开启 → 换成我们的 Music
                       ├─ 游戏内：排除 END_BOSS / CREDITS / 有背景音乐的界面
                       └─ 返回 new Music(Holder.direct(合成 SoundEvent), 0, 0, true)
                            └─ SoundManager 查 registry 找到 WeighedSoundEvents（启动时注入）
                                 └─ SoundBufferLibrary.getStream("melodyselector:sounds/track/custom_xxx")
                                      └─ SoundBufferLibraryMixin 拦截 → CustomAudio.open()
                                           ├─ .ogg → JOrbisAudioStream（复用原版解码器）
                                           ├─ .wav → javax.sound 转 16bit PCM
                                           └─ .mp3 → jlayer 逐帧解码为 PCM
```

关键点：**不注册新的 Registry 条目**，而是构造 `SoundEvent` 直接塞进 `SoundManager` 的运行时 map。26.x 的注册表在启动后已冻结，常规 `Registry.register` 只会抛错；而 `SoundManager.registry` 是个普通 `Map<Identifier, WeighedSoundEvents>`，可写。

---

## 4. 关键实现细节

### 4.1 合成一首"不存在"的歌

```java
SoundEvent event = SoundEvent.createVariableRangeEvent(track.soundEventId); // melodyselector:sounds/track/xxx
Music music = new Music(Holder.direct(event), 0, 0, true);                   // 0 延迟、0 淡出、替换
```

`Sound` 用 `Sound.Type.FILE` + `stream = true`，音量/音高 `ConstantFloat.of(1.0F)`：

```java
Sound sound = new Sound(track.soundLocation, ConstantFloat.of(1.0F), ConstantFloat.of(1.0F),
                        1, Sound.Type.FILE, true, false, 0);
WeighedSoundEvents events = new WeighedSoundEvents(track.soundEventId, null);
events.addSound(sound);
registry.put(track.soundEventId, events);
```

`stream = true` 很重要：流式播放不会把整首歌预加载进内存，长音频（10 分钟以上）也不会卡顿。

### 4.2 三种格式如何统一

| 格式 | 解码方式 | 说明 |
| --- | --- | --- |
| ogg | `JOrbisAudioStream`（原版自带） | 直接复用，无需额外依赖 |
| wav | `AudioSystem.getAudioInputStream` + `AudioFormat` 转换 | 统一转 16bit 小端 PCM，兼容 24bit/浮点 wav |
| mp3 | jlayer 1.0.1（`javazoom.jl.decoder`） | 逐帧 `Decoder.decodeFrame` → `SampleBuffer` → 写入缓冲 |

三个实现都实现 `AudioStream` 接口（`getFormat()` + `read(ByteBuffer)`），对上层的 OpenAL 完全透明。MP3 解码放在 `Util.nonCriticalIoPool()` 线程，避免卡渲染线程。

时长不靠猜：完整解码一遍，用 `总字节 / 帧大小 / 采样率` 算，误差为 0；代价是首次测量略慢，结果缓存在 `DURATIONS` 里。

### 4.3 什么时候替换（也什么时候不替换）

`MelodySelector.overrideSituational` 的判定顺序：

1. 有试听曲目 → 直接返回试听曲（优先级最高，不写入配置）
2. 不在世界里（标题界面）→ 仅当 `vanilla == Musics.MENU` 且开启主菜单替换
3. 在游戏内 → 关闭替换、未选曲、原版本来就无音乐 → 不动
4. `Musics.END_BOSS` / `Musics.CREDITS` → 永远不动（保护 Boss 战与终末之诗）
5. 当前界面自己有背景音乐（`screen.getBackgroundMusic() != null`）→ 不动（避免和菜单音乐打架）

返回 `null` 表示"保持原版"，返回 `Music` 表示"就放这个"。用 `@Inject(at = RETURN, cancellable = true)` 实现，比 `@Redirect` 更宽容——原版方法内部结构变化不会让注入点失效。

### 4.4 入口：把自己塞进原版网格

26.3 的 `OptionsScreen` 用 `GridLayout` 两列排布，没有 `addDrawableChild` 的插入点。做法分两步：

```java
// 1) 截获 RowHelper
@Redirect(method = "init", at = @At(value = "INVOKE",
    target = "Lnet/minecraft/client/gui/layouts/GridLayout;createRowHelper(I)..."))
private GridLayout.RowHelper melodyselector$captureRowHelper(GridLayout grid, int columns) { ... }

// 2) 在第二次 addChild 之后插入（0=自定义皮肤，1=音乐和声音）
@Inject(method = "init", at = @At(value = "INVOKE",
    target = "...RowHelper;addChild(...)", ordinal = 1, shift = At.Shift.AFTER))
```

这样按钮和原版按钮同构：同一套尺寸、同一套滚动/重排逻辑，窗口变窄时自动换行，也不会遮住「完成」。曾试过在标题界面浮动一个按钮，缺点是遮挡 Realms 通知、窄窗口错位，最终放弃。

### 4.5 Mod Menu：软依赖的正确姿势

```json
"entrypoints": { "modmenu": ["dev.melodyselector.compat.ModMenuIntegration"] },
"suggests": { "modmenu": ">=21.0.0" }
```

- 依赖用 `compileOnly`（Loom 没有 `modCompileOnly` 这个配置），只有编译期可见，**不会打进 jar**。
- `modmenu` entrypoint 只有在装了 Mod Menu 时才会被加载，没装时这个类永远不会被解析，所以不会 `NoClassDefFoundError`。
- 验证方式：`unzip -l` 检查 jar 内没有 `com/terraformersmc/**`；再跑一次无 Mod Menu 的客户端，日志无异常。
- 作者显示：Mod Menu 的模组页读 `fabric.mod.json` 的 `authors`，改成 `["Rix"]` 后界面直接显示「作者：Rix」。版本号读 `${version}`，由 Gradle 展开。

### 4.6 资料卡：为什么不用原版 tooltip

原版 `Tooltip` 到底部会被屏幕裁切，且不支持"标题 + 分隔线 + 多行键值 + 备注"这种富结构。所以列表行悬停时自绘面板：

- 优先在鼠标上方展开，放不下再往下，最后 `clamp` 到屏幕内（上下各留 3px）。
- 换行按像素算（190px 宽），中英文混排不会溢出。
- 空行必须用 `Component.literal(" ")`：原版按组件高度累加，`Component.empty()` 高度是 0，会少一行。
- 面板高度 = `行数 * 行高 + 上下 padding + 2`，多留 2px 防抗锯齿裁边。

资料内容：曲名/译名、作者、分类、官方版本、官方添加时间、原始用途（生物群系/维度/主菜单/唱片机）、时长、文件路径、自定义曲目的导入时间与来源、文件大小、备注。

`vanilla_music.json` 是手工整理的 93 条原版曲目：`key`（`music/game/sweden` 这种去掉前缀的路径）→ 标题、中文名、作者、版本、加入时间、用途。资源包/其它模组的曲子没有资料，就只用文件名推断标题，并在卡片里标注"来源：资源包/模组"。

### 4.7 播放列表：怎么在"原版音乐管理器"上叠一层队列

难点在于原版没有"歌放完了"的回调：`MusicManager.tick()` 只在 `currentMusic` 失效时把它置空，然后按 `nextSongDelay` 决定何时挑下一首。想自己排队，有三条路：

| 方案 | 为什么不用 |
| --- | --- |
| 自己起线程放音乐 | 音量滑条、淡入淡出、暂停、切维度全部要重写，且和原版声音引擎抢设备 |
| 反射轮询 `currentMusic` 是否还 active | `tick()` 会在同一个 tick 里把 `currentMusic` 置空并立刻挑下一首，轮询容易错过窗口 |
| **在 `getSituationalMusic` 返回前做判断**（采用） | 这个方法是 `tick()` 每帧都会调的入口，返回什么就播什么，是唯一稳定的时机 |

具体做法：

1. `PlaylistPlayer` 持有 `QUEUE`（曲目 id 列表）、`index`、`RepeatMode`、`paused/finished`。
2. `MelodySelector.overrideSituational()` 在返回 `Music` 之前调用 `PlaylistPlayer.syncNaturalEnd(mc)`：若 `currentMusic` 是本模组的实例、且 `soundManager.isActive(currentMusic)` 已经为 false、且这首已经放了 2 秒以上（排除刚起播还没注册进引擎的瞬间），就认定"放完了"，`index++`。
3. 紧接着 `serve(playlistId)` 返回**新的** `currentTrack()`，`MusicManager` 发现 `canReplace(music)` 为真（音效 id 变了），自己 `stop()` 旧的、`startPlaying()` 新的。
4. 于是"下一首"永远由原版帮我切，`nextSongDelay`、淡入淡出、暂停、切维度停止统统不用管。

几个容易踩的点：

- **单曲循环**不能靠 `index` 不动：要让 `syncNaturalEnd` 直接 `return`，让 `tick()` 走它自己的"`currentMusic` 失效 → 置空 → 立刻重播同一个 `Music`"路径，这样才会真的从头再来。
- **顺序播放到末尾**要 `finished = true` 并 `stopNow()`，否则 `getSituationalMusic` 会一直返回最后一首，变成隐性单曲循环。
- **暂停**用 Mixin 在 `MusicManager.tick()` 的 `HEAD` 处 `cancel`：这样"当前曲目暂停"和"不再挑新歌"两件事同时成立，恢复时只需 `restart()`。
- **进度条**不能用帧计数：`startedAt` 取"观察到这首变成当前曲"的时刻（每 tick 在 `observe()` 里比对 id），暂停时把秒数存进 `elapsedAtPause`。试听与单曲循环会重放同一个 `SoundInstance`，id 不变，所以显示时要对总时长取模，否则会看到 `0:11 / 0:06`。

### 4.8 进度跳转与断点续播

1.2.2 之前进度条是只读的，暂停后恢复也是从头播。要做"真跳转"，核心问题是：**原版 `MusicManager` 只会从 0 开始播放一个 `SoundEvent`**，没有 seek 接口。

做法是给"这一次打开流"附加一个偏移：

1. `PlaylistPlayer.seek(秒)` 记下 `baseOffset`，然后调用 `MelodySelector.restartAt(秒)`。
2. `restartAt` 把偏移写进 `PENDING_SEEK`，键是 **`Sound.SOUND_LISTER.idToFile(track.soundLocation)`**，也就是引擎真正会来要的那个 `sounds/.../*.ogg` 标识符；随后 `restart()` 让原版重新起播。
3. `SoundBufferLibraryMixin#getStream` 发现该标识符有偏移，就**接管这一次的流**：原版曲目从 `ResourceManager` 打开，自定义曲目走 `CustomAudio`，然后 `AudioStreams.skip(stream, 秒)` 按帧对齐地解码并丢弃到目标位置。
4. 恢复播放时 `baseOffset` 已是目标秒数，`startedAt` 重置为当前时刻，进度条直接显示 `baseOffset + 已过时间`。

几个不显然的点：

- **键不能用音效事件 id**：`getStream` 收到的是 `minecraft:sounds/music/menu/beginning_2.ogg`，而 `Track.soundLocation` 存的是 `minecraft:music/menu/beginning_2`。不对齐就永远查不到偏移，表现是"界面跳了、声音没跳"。
- **原版曲目平时不经过这个 Mixin**：只有 `melodyselector:` 命名空间才走自定义流。所以跳转时必须临时接管一次，否则原版 ogg 完全不受控。
- **"响过没有"比"起了多久"可靠**：`syncNaturalEnd` 原先用"起播超过 2 秒"排除误判；加了跳转后，跳到 100 秒时这个条件立刻成立，会把"还没开始放"误判成"放完了"。改成记录 `audible`（真正被 `isActive` 确认过的那个 `SoundInstance`），只有当前实例 == `audible` 才允许判定结束。
- **暂停位置要夹紧**：在结尾暂停再恢复，`elapsedAtPause` 可能正好等于总长，直接带偏移重开会立刻 EOF。恢复时夹到 `duration - 1s`，留出自然结束检测的窗口。
- **重复播放要重置偏移**：试听循环、单曲循环会让同一个音效事件重新起播；`observe` 发现是"同一个 id 的新实例"且没有 seek 请求时，把 `baseOffset` 归零，否则进度会越滚越大。

---

## 5. 26.3 与 26.4 的双工程

26.4 改了若干客户端 API，直接一套源码编译不过。策略是**复制一份工程**（`melodyselector264/`），只改必要的调用点，其余保持逐字节一致，方便对照 diff。26.4 正式版的 API 与 pre-1 一致，不需要再改代码，只是把 `minecraft_version` 从 `26.4-pre-1` 换成 `26.4`、Fabric API 升到 `0.169.3+26.4`。

| 差异点 | 26.3 | 26.4 |
| --- | --- | --- |
| 界面渲染入口 | `extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick)` | `extractRenderState(GuiGraphicsExtractor g)`，鼠标坐标改用 `g.mouseX()/g.mouseY()` |
| 数值裁剪 | `Mth.clamp(...)` | `Math.clamp(...)`（Java 25 标准库），删掉 `Mth` 导入 |
| 声音事件容器 | `new WeighedSoundEvents(id, null)` | `new WeighedSoundEvents(null)`（单参） |
| 控件显隐 | `widget.visible = flag`（public 字段） | `widget.setVisible(flag)`（字段变 protected） |
| 依赖版本 | `minecraft_version=26.3`，Fabric API `0.166.2+26.3`，Loom `1.19-SNAPSHOT`（解析到 1.19.6） | `26.4`，Fabric API `0.169.3+26.4`，Loom `1.19.7` |
| `fabric.mod.json` 版本约束 | `~26.3` | `>=26.4 <26.5` |

维护建议：改功能先改 `melodyselector/`，编译通过后把改动同步到 `melodyselector264/`，再对这两个文件做一次 `diff` 确认只剩 API 签名差异：

> 验证状态：两个版本都做了**实机验证**。26.3 覆盖 1.2.0 的全部功能（存档内连续播放、暂停、切歌、四种循环、增删改列表）。26.4 于 2026-12-11 补测：原版曲目播放与进度、自定义 WAV、列表 a→b 自动接续连续 8 轮（每轮 6 秒）、空格暂停、切歌、新建/加入列表全部通过，详见 `05-验证证据/验证清单.md`。两边差异只有上表那几处 API 签名。

```bash
diff -r melodyselector/src melodyselector264/src
```

---

## 6. 踩坑记录

| # | 现象 | 原因 | 解法 |
| --- | --- | --- | --- |
| 1 | `Could not create task ':modCompileOnly'` | Loom 没有 `modCompileOnly` 配置 | 用 `compileOnly`；Fabric 的 mod 依赖只要不进 jar，编译期用普通配置即可 |
| 2 | 开发环境能跑，正式环境 `NoClassDefFoundError: javazoom/jl/decoder/Bitstream` | jlayer 只声明了 `implementation`，没进 jar | 改成 `implementation` + `include`，让 Loom 把依赖打进产物 |
| 3 | 编译报 `incompatible types: Key cannot be converted to int` | `InputConstants.UNKNOWN` 是 `InputConstants.Key` 对象，而 `KeyMapping` 构造要 `int` | 用 `InputConstants.UNKNOWN.getValue()`（值为 -1，即"未指定"） |
| 4 | 构建直接失败：`Dependency requires at least JVM runtime version 25. This build uses a Java 20 JVM` | 系统默认 JDK 是 20，Loom 1.19 要求 25 | 构建前 `export JAVA_HOME=/root/jdk/jdk-25.0.5.1+2`，`PATH` 同步 |
| 5 | 26.4 编译失败 `method does not override ...` | `extractRenderState` 在 26.4 去掉了鼠标参数 | 改单参签名，坐标从 `graphics.mouseX()` 取 |
| 6 | 26.4 找不到 `Mth.clamp` | 26.4 迁移到 `Math.clamp` | 替换并删除 `Mth` 导入 |
| 7 | 26.4 `WeighedSoundEvents` 构造参数不匹配 | 构造器从 `(Identifier, Component)` 变为单参 | `new WeighedSoundEvents(null)` |
| 8 | 资料卡底部被屏幕裁掉 | 面板总是向下展开 | 优先向上展开，仍放不下则 clamp 到 `height - boxHeight - 3`，并加底部 padding |
| 9 | 资料卡比预期少一行（空行没高度） | `Component.empty()` 的行高为 0 | 空行统一改成 `Component.literal(" ")` |
| 10 | 「添加音乐」界面的按钮跑出面版 | 面板高度按内容估算偏小，元素用绝对坐标 | 重算 `panelTop/panelHeight`，所有控件内收，底部按钮单独一行 |
| 11 | 自动化按键（M/ESC/Tab）没反应 | 游戏窗口 ID 每次启动都变，且首次点击只用于聚焦 | `xdotool search --class minecraft` 取最新窗口 → `windowfocus` → 再发键；点击类操作发两次 |
| 12 | 截图坐标点偏，点到了「辅助功能」 | 窗口实际 854x480 位于 (213,120)，而截图是 1280x720 全屏 | 截图坐标 = 窗口坐标 + 偏移；或按展示图缩放比换算后再点 |
| 13 | 改了默认键位，老玩家还是 M | 原版把已保存的绑定写在 `options.txt`，不会因为默认值变化而重置 | 这是预期行为；文档里提示用户去按键绑定里改回「未指定」 |
| 14 | Mod Menu 没装时启动即崩的担心 | entrypoint 类被无条件加载 | 独立 entrypoint + `suggests`，没装时类不被解析；实测无 Mod Menu 环境启动正常 |
| 15 | 试听切歌有 1-2 秒延迟 | `MusicManager` 用 `nextSongDelay` 控制下一次选曲 | `restart()` 里 `stopPlaying()` + 反射把 `nextSongDelay` 置 0，下一 tick 立即生效 |
| 16 | 播到第一首自定义 WAV 时客户端直接 `SIGSEGV`，崩在 `AL10.alBufferData` 里的 `libc` 拷贝 | `AudioStream#read` 返回的是 `ByteBuffer.wrap(byte[])`（**堆内**缓冲）。OpenAL 要的是原生地址，LWJGL 对堆缓冲取到的是数组字段偏移（`0x10`），驱动照着这个地址 `memcpy` 就炸了；寄存器里 `si_addr=0x10` 正是铁证 | WAV/MP3 解码输出统一走 `ByteBuffer.allocateDirect` + `put`（`AudioStreams.direct(...)`），并按帧对齐。**ogg 一直正常，因为原版 `JOrbisAudioStream` 返回的就是 direct buffer** |
| 17 | 26.4 编译报 `visible has protected access` | 26.4 把 `AbstractWidget.visible` 收成 protected 并加了 `setVisible` | 26.4 工程统一改成 `setVisible(...)`（26.3 没有该 setter，不能用同一份代码） |
| 18 | 底部 6 个按钮文字被裁、互相压字 | 宽度写死成 `{58,68,68,68,72,44}`，「Set as current」实际要 86px | 改成按**最长文案**量宽度（`font.width(label) + 10`），只有超出窗口才等比压缩；页签宽度同理要把 `"> "` 前缀算进去 |
| 19 | 播放条时间显示 `0:11 / 0:06` | 试听/单曲循环重放同一个 `SoundInstance`，id 不变，`observe()` 不会重置计时 | 显示时对总时长取模（暂停状态改为夹紧到总时长） |
| 20 | 换 26.4 后编译报 `NumberFormatException: For input string: "3-mojang"` | Loom 1.19.6 的 `LibraryContext.supportsJava19OrLater` 把库版本按 `.` 切开逐段 `parseInt`，而 26.4 的 LWJGL 版本是 `3.4.3-mojang`，第三段不是数字 | 升到 **Loom 1.19.7**。1.20.1 要求 Gradle ≥ 9.9，本机 9.8.2 装不上，1.19.7 是刚好可用的版本 |
| 21 | 26.4 启动报 `No Vulkan capable devices`，但 lavapipe 明明装着 | 26.4 的 renderpearl 默认**跳过 CPU 类型的 Vulkan 设备**（`isDeviceCpu`），lavapipe 正是 CPU 设备 | 无头测试加 `-Drenderpearl.vulkan.allowcpudevice=true`。真实玩家有独显/核显，不需要这个参数 |
| 22 | 26.4 里按空格不暂停 | 26.4 的 `Screen.keyPressed` 先派发给聚焦控件；点过任意按钮后，空格被当成"激活该按钮"消费，我们的分支根本进不去 | 在 `super.keyPressed` 之前拦下空格（搜索框聚焦时除外，让空格正常输入） |
| 23 | 26.4 首次 `runClient` 卡在 `:downloadAssets`，`36.json` 报 `BUFFER_UNDERFLOW with EOF` | 这台机器上 Java HttpClient 访问 piston-meta 的 TLS 传输被截断（curl 正常） | 用 curl 预取 `36.json` 放到 `~/.gradle/caches/fabric-loom/assets/indexes/`，版本 JSON 放到 `~/.gradle/caches/fabric-loom/26.4/mojang_minecraft_info.json`，Loom 检测到文件存在就跳过下载 |

---

## 7. 无头环境怎么测（Linux 服务器/容器）

没有显示器也能完整验证 GUI，靠 Xvfb + 软件渲染 + 截图：

```bash
Xvfb :99 -screen 0 1280x800x24 -ac +extension GLX +render -noreset &
export DISPLAY=:99
export LIBGL_ALWAYS_SOFTWARE=1
export MESA_GL_VERSION_OVERRIDE=4.6
export VK_DRIVER_FILES=/usr/share/vulkan/icd.d/lvp_icd.json
# 26.4 的 Vulkan 后端默认拒绝 CPU 设备，无头环境必须放开：
export JAVA_TOOL_OPTIONS="-Drenderpearl.vulkan.allowcpudevice=true"
./gradlew runClient
```

截图（窗口未全屏时先确认窗口位置，再换算坐标）：

```bash
ffmpeg -loglevel error -y -f x11grab -video_size 1280x720 -i :99 -frames:v 1 shot.png
xdotool search --class minecraft | tail -1        # 取窗口 ID
xdotool windowfocus <id> && xdotool key Escape    # 先聚焦再发键
```

日志断言（比截图更可靠，适合回归）：

```bash
grep "Mod Menu detected, exposing the music selector as config screen" logs/latest.log
grep "Opening music selector from Mod Menu" logs/latest.log
grep "Sound engine started" logs/latest.log
```

`run/mods/` 里放 `modmenu-21.0.1.jar` 就能测配置入口；测试完记得把 `options.txt` 里 `key_key.melodyselector.open` 删掉，才能验证"全新安装默认未绑定"。

---

## 8. 构建与发布

```bash
export JAVA_HOME=/root/jdk/jdk-25.0.5.1+2
export PATH=$JAVA_HOME/bin:$PATH

cd melodyselector      && ./gradlew build   # 26.3
cd melodyselector264   && ./gradlew build   # 26.4
```

产物：`build/libs/melodyselector-1.2.1.jar`，重命名为 `MelodySelector-1.2.1-mc26.3.jar` / `MelodySelector-1.2.1-mc26.4.jar`。

26.4 工程必须在 `gradle.properties` 里写 `loom_version=1.19.7`（或更高）；用 1.19.6 会因为 LWJGL 版本串 `3.4.3-mojang` 直接编译失败（见第 6 节第 20 条）。

发布前检查清单：

1. `unzip -p <jar> fabric.mod.json` → 版本、作者、依赖区间正确
2. `unzip -l <jar> | grep terraformers` → 必须为空（软依赖没被打进去）
3. `unzip -l <jar> | grep javazoom` → 必须有（MP3 依赖已打包）
4. 无 Mod Menu 环境启动一次，确认无 `NoClassDefFoundError`
5. 按键绑定页确认「打开音乐选择器」显示「未指定」
6. `sha256sum` 生成校验清单，和 jar 一起归档

源码打包时排除 `build/`、`.gradle/`、`run/`（`run/` 里有测试用的 Mod Menu jar 和本地存档，不该进发布包）。

---

## 9. 可复用的经验

1. **能拦截就別替换**：原版界面优先用 Mixin 插进它自己的布局，而不是叠一个浮动控件——尺寸、滚动、自适应全部免费。
2. **软依赖靠 entrypoint 隔离**：类只要不在主入口的引用链上，没装对应 mod 时就不会被加载，比 `try/catch NoClassDefFoundError` 干净。
3. **运行时注册表写不进去，就找它的 map**：Minecraft 很多"注册表"在客户端只是普通 Map，Accessor 比自建注册体系简单得多。
4. **音频统一到一条接口**：三种格式各自解码，最后都实现 `AudioStream`，上层不用感知格式。
5. **默认值改动要考虑老配置**：`options.txt` / 配置文件会保留旧值，"改默认"只对新装用户生效，文档必须写清楚。
6. **版本适配用双工程而不是满屏 if**：复制一份，改签名，`diff` 保持最小差异，比在同一份代码里塞版本判断可读得多。
7. **无头测试要断言日志**：截图只能证明"看起来对"，日志能证明"代码路径真的走到了"。
8. **每个版本都实机点一遍**：这次三个小改动（默认键、作者、版本号）看起来零风险，实际仍踩了 `Key` vs `int` 的编译错误——小改动不等于不用验证。

---

## 10. 已知限制与后续方向

- 末影龙战斗音乐、终末之诗不替换（有意为之，保护演出）。
- 资源包新增曲目只能按文件名推断标题，除非在 `vanilla_music.json` 里补条目。
- 26.x 的音频引擎与 GUI 渲染管线与 1.21.1 及更早版本不兼容，若要做旧版本需单独分支。
- 拖动跳转是顺序解码到目标点，ogg/mp3 跳很远有几秒等待；wav 几乎即时。
- 可考虑：按生物群系/维度分别指定曲目、播放列表随机权重、淡入淡出时长可调、播放列表导入/导出（`.m3u`）。

---

*文档随 1.3.1 发布包一同归档；如后续版本有改动，请在文末追加变更记录，不要覆盖历史结论。*
