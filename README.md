# 大字聊天 · BigChat

版本 0.2

一个仿聊天窗口的极简 Android 应用：**打字并显示**。发送后所有文字自动缩放到最佳字号，
恰好铺满整个消息区，**没有滚动条**，专为视障 / 低视力群体阅读设计。

界面仿微信聊天窗口：顶部标题栏、灰色消息区、底部白色圆角输入栏 + 绿色发送按钮；
点击输入框调用系统输入法。

![消息自动铺满屏幕](docs/screenshot_messages.png)

## 功能

- **聊天窗口界面**：顶部标题栏 + 灰色消息区 + 底部输入栏，绿色气泡（微信绿 #95EC69）+ 深色文字，对比度高
- **系统输入法**：点输入框即唤起系统键盘；发送或键盘回车即上屏，发送后自动收起键盘
- **无滚动条**：消息区不用 ScrollView，文字永远自适应铺满可见区域
- **自动缩放**：发送后用二分查找求最大字号，使全部气泡总高度恰好充满消息区；
  键盘弹出 / 收起、横竖屏切换时按当前可见区域自动重算（探针 TextView 真实 measure，不裁字）
- **长按菜单**：长按任意气泡弹出「编辑 / 删除」两个按钮；点「删除」删除该条消息并重算字号；
  轻点气泡或长按其它气泡会收起菜单；删空后恢复占位提示
- **编辑消息**：点「编辑」把原文回填到输入栏，发送键变蓝色「保存」，被编辑气泡加蓝框提示；
  点「保存」后原气泡更新并自动重算字号；编辑中轻点该气泡可取消；删除被编辑的消息会自动退出编辑态

## 直接使用（预编译 APK）

`apk/BigChat.apk` 为 debug 密钥签名的成品包（约 17KB），传到手机点击安装即可
（需允许「未知来源」）。适合直接分享使用；如需上架商店请换用自己的正式签名密钥。

- minSdk 24（Android 7.0+），targetSdk 34
- 无任何第三方依赖、无权限、无网络行为

## 从源码构建（无需 Gradle / Android Studio）

环境要求：

- JDK 8+（`JDK_HOME` / `JAVA_HOME` 环境变量，或 PATH 中的 javac）
- Android SDK（`ANDROID_HOME` / `ANDROID_SDK_ROOT`），含 build-tools 34.0.0+ 与 `platforms\android-34`

```powershell
powershell -NoProfile -File tools\build.ps1
```

流水线：`aapt2 compile/link` → `javac` → `d8` → jar 合入 dex → `zipalign` → `apksigner`。
产物：`apk/BigChat.apk`。重装到已连接的手机：`adb install -r apk\BigChat.apk`。

图标可用 `tools/make_icon.py`（Python + Pillow）重新生成。

## 目录结构

```
├── AndroidManifest.xml          # minSdk 24 / targetSdk 34，adjustResize
├── apk/BigChat.apk              # 预编译成品包
├── docs/screenshot_messages.png # 截图
├── res/drawable/ic_launcher.png # 启动图标
├── src/com/example/bigchat/MainActivity.java  # 全部界面与逻辑（纯 Java，无依赖）
└── tools/
    ├── build.ps1                # 一键构建脚本
    └── make_icon.py             # 图标生成脚本
```

## 调字号范围

`MainActivity.java` 顶部常量：`MIN_SIZE_SP = 12`、`MAX_SIZE_SP = 300`，按需修改。

---

# BigChat (English)

A minimal Android chat-style app: **type and display**. After sending, all text is
auto-scaled to the largest font size that exactly fills the message area — no
scrollbars at all — designed for blind / low-vision readers.

- Chat-window layout (title bar, gray message area, rounded input bar + green send button)
- Tap the input box to invoke the system IME; Enter / send commits the message
- Auto-fit: binary search for the largest text size that fills the visible area;
  recomputed on keyboard show/hide and rotation (exact `measure()` via a probe view)
- Long-press a bubble to reveal edit / delete buttons; delete removes the message
- Edit: tap "edit" to load the text back into the input bar (send key turns blue "save");
  saving updates the bubble and refits; tapping the editing bubble cancels

## Install

Grab `apk/BigChat.apk` (debug-signed, ~17KB), copy to a phone and install
(allow "unknown sources"). No third-party dependencies, no permissions, no network.
minSdk 24, targetSdk 34.

## Build from source (no Gradle)

Requires a JDK 8+ (`JDK_HOME` / `JAVA_HOME` or `javac` on PATH) and an Android SDK
(`ANDROID_HOME`, build-tools 34.0.0+, `platforms\android-34`):

```powershell
powershell -NoProfile -File tools\build.ps1
```

Pipeline: `aapt2` → `javac` → `d8` → zip dex → `zipalign` → `apksigner`.
Output: `apk/BigChat.apk`. Reinstall on a connected phone: `adb install -r apk\BigChat.apk`.

## License

MIT — see [LICENSE](LICENSE).