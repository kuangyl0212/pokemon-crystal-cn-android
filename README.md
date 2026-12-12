# 宝可梦 水晶（GBC）Android 静态重编译

> 本项目的游戏 C 代码由 gb-recompiled（MIT，arcanite24）从 ROM 静态重编译生成，Android 工程脚手架由 `gbrecomp --android` 生成；Android 虚拟按键层、手柄映射、运行时修补与构建脚本为本项目自写。文本与字库来自 pret/pokecrystal 与 SnDream/pokecrystal_cn；中文翻译由 CKN & DMG & 口袋群星 SP 汉化组完成。《宝可梦 水晶》版权归 Nintendo / Creatures / GAME FREAK 所有，本项目为个人技术研究，非官方、非商业。

流程是：gb-recompiled 把 GBC ROM 的 SM83 代码静态重编译成 C，并生成 SDL2 Android 脚手架；本项目在生成结果之上补了虚拟按键、手柄映射、存档落盘和跳转修复，最后打成 arm64-v8a 原生 APK。

## 仓库内容

```
android/                  gbrecomp --android 生成的脚手架 + 本项目的 Java 层
  app/src/main/java/...   GameActivity        本项目自写：手柄映射、挂载触摸层
                          TouchOverlay        本项目自写：绘制、触摸、编辑
                          ButtonsLayout       本项目自写：千分比布局模型
                          TouchState          本项目自写：多点触控状态机
                          ControlsArt         本项目自写：按键形状规划
  app/jni/                CMake 入口（源文件列表由生成器针对本 ROM 产出）
runtime/                  gb-recompiled 运行时（MIT）+ 本项目的存档与平台修补
crystal_cn_main.c         gbrecomp 生成的主循环 + 本项目的存档落盘改动
CMakeLists.txt            gbrecomp 生成的顶层构建入口（针对本 ROM）
tools/                    patch_tailjumps.py、make_placeholder_icons.py
```

## 不包含的内容（重要）

- 不含 ROM（`.gbc`）。
- 不含由 ROM 生成的 C 源码与数据：`crystal_cn_funcs_*.c`、`crystal_cn_dispatch_chunk_*.c`、`crystal_cn_rom.c`、`crystal_cn.c/h`、`crystal_cn_internal.h`、`crystal_cn_native.h`、`crystal_cn_metadata.json`。
- 不含官方封面与图标素材；`res/mipmap-*` 里的图标由 `tools/make_placeholder_icons.py` 生成，是占位图。

所以本仓库不能直接编译：需要自备合法 ROM，先在本地用 gb-recompiled 生成工程，再合并本仓库的改动。

## 重新生成

1. 准备 ROM：GBC《Pokémon Crystal》英文 Rev 1（SHA-1 `f2f52230b536214ef7c9924f483392993e226cfb`），或 CKN & DMG & 口袋群星 SP 汉化 v1.2（SHA-1 `993E46A575007B05407DA74D5FA4307C827750B4`）。2 MB，MBC3 + RAM + BATTERY。
2. 用 gb-recompiled 生成 C 工程，再用 `gbrecomp --android` 生成 Android 脚手架，目录名 `crystal_cn`。
3. 按下面的边界合并本仓库的改动：
   - `runtime/` 可以整体覆盖（通用运行时，本项目只在其上加了存档落盘与平台修补）。
   - `android/app/src/main/java/...` 的 5 个 Java 文件与 `android/app/src/main/res/mipmap-*` 直接合入；`AndroidManifest.xml` 需要补 `android:theme="@android:style/Theme.NoTitleBar.Fullscreen"`。
   - `android/app/build.gradle` 需要 `ndkVersion`、`signingConfigs` 与 `packaging.jniLibs.useLegacyPackaging = true` 三项。
   - `crystal_cn_main.c` 与两份 `CMakeLists.txt` 是**针对本 ROM 生成**的：同 ROM 同版本可以整体替换；换 ROM 或换版本时不要覆盖，只把存档落盘改动与 runtime 新增源文件合并进生成器输出。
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

release 签名读 `android/keystore.properties`（`storeFile` / `storePassword` / `keyAlias` / `keyPassword`），没有就只出未签名包。`useLegacyPackaging = true` 让 `libmain.so` 以 deflate 存进 APK，安装时由系统解压，包体从 ~108 MB 降到 ~38 MB。

## 本项目做的修复

- **存档**：`gb_context_destroy()` 在 Android 上不会被执行，改为运行期按 1.5 s 去抖落盘（`gbrt_battery_write_generation()` + `write_persistence_transaction()` 临时文件改名原子写）。
- **栈溢出**：gbrecomp 把“跳回自身”的等待循环编成真实 C 调用，每圈约 0.5 KB 栈帧；`tools/patch_tailjumps.py` 在本 ROM 上后处理了 295 个生成文件、2051 处跳转，修掉 START 菜单崩溃。
- **手柄**：AYANEO Pocket ACE 的 `AYANEO Controller` 走 `BTN_*` 与 `ABS_HAT0X/Y`，`GameActivity` 把它们映射到运行时绑定的 `Z/X/ENTER/DEL/DPAD_*`。
- **虚拟按键**：千分比布局串（`buttons_layout_v1`）、矩形热区 + 12% 外扩、多指引用计数、长按 SELECT 进编辑（拖整组/拖十字刚体/拖单键、双击复位、三档尺寸）、长按 START 切显示模式、空闲淡出、手柄输入时自动变淡。

## 致谢与许可

- gb-recompiled：MIT，arcanite24（见 `runtime/LICENSE`）。
- 反汇编与文本：pret/pokecrystal、SnDream/pokecrystal_cn。
- 中文翻译：CKN & DMG & 口袋群星 SP 汉化组。
- `runtime/vendor/imgui` 遵循其自带 LICENSE。
- 其余为本项目自有代码，仅用于个人技术研究。
