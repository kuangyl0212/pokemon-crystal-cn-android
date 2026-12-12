# Android scaffold

由 `gbrecomp --android` 生成，之后由本项目修改：新增 Java 虚拟按键层，手柄映射改为手写实现。

- Package: `com.hackintosh.crystalrecomp.cn`
- ABI: `arm64-v8a`
- Min SDK: `24`
- Target SDK: `34`
- Orientation: landscape

## 实体手柄映射（GameActivity.java）

- 十字键：`ABS_HAT0X/Y`；读数为 0 时回退左摇杆 `AXIS_X/Y`，阈值 0.5
- `BUTTON_A` / `BUTTON_X` → GBC `A`（`KEYCODE_Z`）
- `BUTTON_B` / `BUTTON_Y` → GBC `B`（`KEYCODE_X`）
- `BUTTON_START` / `BUTTON_R1` → `Start`（`KEYCODE_ENTER`）
- `BUTTON_SELECT` / `BUTTON_L1` → `Select`（`KEYCODE_DEL`）

## 构建

```powershell
$env:SDL2_SOURCE_DIR = 'W:/path/to/SDL'
$env:ANDROID_HOME    = "$env:LOCALAPPDATA\Android\Sdk"
$env:JAVA_HOME       = 'C:\Program Files\Java\jdk-17'
gradle -p android :app:assembleRelease
```

触摸按键的实现与操作说明见仓库根目录 README。
