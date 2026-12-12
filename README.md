# 宝可梦 水晶（GBC）Android 静态重编译

> 本项目由 gb-recompiled（MIT，arcanite24）静态重编译生成；文本与字库来自 pret/pokecrystal 与 SnDream/pokecrystal_cn；中文翻译由 CKN & DMG & 口袋群星 SP 汉化组完成。《宝可梦 水晶》版权归 Nintendo / Creatures / GAME FREAK 所有，本项目为个人技术研究，非官方、非商业。

把 Game Boy Color 的《宝可梦 水晶》用 gb-recompiled 做 SM83 → C 静态重编译，再套一层 SDL2 Android 壳，跑成原生 APK（arm64-v8a）。本仓库只放**壳、运行时与补丁**，不含 ROM，也不含由 ROM 生成的代码。

## 仓库内容

```
android/                 Android 壳（Gradle + SDL2 + Java 虚拟按键）
  app/src/main/java/...  GameActivity、TouchOverlay、ButtonsLayout、TouchState、ControlsArt
  app/jni/               CMake 入口
runtime/                 gb-recompiled 运行时（MIT）与本项目的修复
crystal_cn_main.c        帧循环、存档落盘、输入桥接
CMakeLists.txt           顶层构建
tools/                   patch_tailjumps.py、make_placeholder_icons.py
```

## 不包含的内容（重要）

- 不含 ROM（`.gbc`）。
- 不含由 ROM 生成的源码与数据：`crystal_cn_funcs_*.c`、`crystal_cn_dispatch_chunk_*.c`、`crystal_cn_rom.c`、`crystal_cn.c/h`、`crystal_cn_internal.h`、`crystal_cn_native.h`、`crystal_cn_metadata.json`。
- 不含官方封面与图标素材；`res/mipmap-*` 里的图标由 `tools/make_placeholder_icons.py` 生成，是占位图。

所以本仓库不能直接编译：需要自备合法 ROM，先在本地用 gb-recompiled 生成同名工程，再把这里的文件覆盖进去。

## 重新生成

1. 准备 ROM：GBC《Pokémon Crystal》英文 Rev 1（SHA-1 `f2f52230b536214ef7c9924f483392993e226cfb`），或 CKN & DMG & 口袋群星 SP 汉化 v1.2（SHA-1 `993E46A575007B05407DA74D5FA4307C827750B4`）。2 MB，MBC3 + RAM + BATTERY。
2. 用 gb-recompiled 生成 C 工程，输出目录命名为 `crystal_cn`。
3. 把本仓库的 `runtime/`、`android/`、`crystal_cn_main.c`、`CMakeLists.txt`、`tools/` 覆盖到生成目录（生成器自带的同名文件以本仓库为准）。
4. 应用跳转补丁，修掉“游戏内按 START 打开菜单闪退”的栈溢出：

   ```
   python tools/patch_tailjumps.py <生成目录> --apply
   ```

   该脚本把生成器编成真实 C 调用的自跳转改成 `goto` / `return`：同 body 内跳转用 `goto loc_xxxx`，跨 body 用裸 `return` 交回调度器。

## 构建 APK

依赖：JDK 17、Android SDK 34、NDK `27.2.12479018`、Gradle 8.7、SDL2 源码 `release-2.30.9`。

```powershell
$env:SDL2_SOURCE_DIR = 'W:/path/to/SDL'
$env:ANDROID_HOME    = "$env:LOCALAPPDATA\Android\Sdk"
$env:JAVA_HOME       = 'C:\Program Files\Java\jdk-17'
gradle -p android :app:assembleRelease
```

release 签名读 `android/keystore.properties`（`storeFile` / `storePassword` / `keyAlias` / `keyPassword`），没有就只出未签名包。`app/build.gradle` 里 `packaging.jniLibs.useLegacyPackaging = true` 让 `libmain.so` 以 deflate 存进 APK，安装时由系统解压，包体从 ~108 MB 降到 ~38 MB。

## 本项目做的修复

- **存档**：`gb_context_destroy()` 在 Android 上不会被执行，改为运行期按 1.5 s 去抖落盘（`gbrt_battery_write_generation()` + `write_persistence_transaction()` 临时文件改名原子写）。
- **栈溢出**：gbrecomp 把“跳回自身”的等待循环编成真实 C 调用，每圈约 512 B 栈帧；`tools/patch_tailjumps.py` 后处理 295 个生成文件、2051 处跳转，修掉 START 菜单崩溃。
- **手柄**：AYANEO Pocket ACE 的 `AYANEO Controller` 走 `BTN_*` 与 `ABS_HAT0X/Y`，`GameActivity` 把它们映射到运行时绑定的 `Z/X/ENTER/DEL/DPAD_*`。
- **虚拟按键**：千分比布局串（`buttons_layout_v1`）、矩形热区 + 12% 外扩、多指引用计数、长按 SELECT 进编辑（拖整组/拖十字刚体/拖单键、双击复位、三档尺寸）、长按 START 切显示模式、空闲淡出、手柄输入时自动变淡。

## 致谢与许可

- gb-recompiled：MIT，arcanite24（见 `runtime/LICENSE`）。
- 反汇编与文本：pret/pokecrystal、SnDream/pokecrystal_cn。
- 中文翻译：CKN & DMG & 口袋群星 SP 汉化组。
- `runtime/vendor/imgui` 遵循其自带 LICENSE。
- 其余为本项目自有代码，仅用于个人技术研究。
