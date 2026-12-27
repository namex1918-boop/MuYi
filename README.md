# 幕译 · ScreenLingo 1.1

Android 日语、英语和德语屏幕翻译工具。点击开始后，经系统 MediaProjection 授权捕获所选的屏幕/应用，使用 Google ML Kit 日文/拉丁字母 OCR 和端侧翻译模型生成简体中文字幕，并通过系统悬浮窗显示在底部。

## 使用

1. 安装 APK（Android 8.0/API 26 或更高；推荐 Android 12 以上）。
2. 打开幕译，点击「开始翻译」并在系统设置允许悬浮窗，再返回点击开始。
3. 在「原文语言」中选择日语、英语或德语，译文固定为简体中文。首次选择每种语言需要联网下载相应翻译模型，可能消耗数十 MB，后续可离线推理。建议允许通知权限以便停止翻译。
4. 在系统屏幕共享提示中，选择要翻译的应用（Android 14+ 支持时推荐）或整个屏幕，并明确授权。
5. 切换到要翻译的外语页面。字幕在屏幕底部出现；使用完后，从通知栏点击停止或打开幕译停止。系统屏幕共享指示仍然可用。
6. 可以在设置中调整原文语言、识别范围、扫描间隔及字号。运行中切换语言将清空旧译文，准备新模型后继续识别。

## 设计限制

- 仅识别屏幕上的**文字**，不识别或翻译声音。
- 0.7/1.4/2.2 秒是最短扫描间隔，不是翻译延迟保证；识别与翻译耗时受设备及画面影响。
- 按选定语言识别：日语使用日文 OCR，英语和德语使用拉丁字母 OCR。并非自动检测语言；只含汉字的中日文，以及同用拉丁字母的英语和德语，无法可靠地按字形区分。
- 为使字幕不重入 OCR，字幕使用 Android 安全窗口；全屏共享时，字幕覆盖的少量底部区域可能不可识别。可尝试选择单个应用共享。系统受保护/禁止录屏的内容不会被绕过。
- 输出面板最多显示 5 行；较长页面会截断，适合短段落、菜单与字幕。
- 竖屏与横屏都使用底部字幕布局；各厂商后台管理、悬浮窗设置可能影响实际效果。
- 截图在内存中处理，不创建截图文件，不上传内容，不录音。只缓存当前会话中最近的译文，停止时清除。ML Kit 依赖及初次模型下载由 Google 提供。
- 这是开发测试版，尚未在真实 Android 手机测试，不代表所有设备均兼容。

## 构建

Android Studio 打开本工程；安装 Android SDK Platform 35、Build Tools 35.0.0，使用 JDK 17 或兼容的 JDK，等待 Gradle 同步，执行：

```bash
./gradlew :app:assembleDebug
```

Windows: `gradlew.bat :app:assembleDebug`

如需只包含 ARM64 的精简版，可以使用 `./gradlew :app:assembleDebug -Parm64Only`。

调试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

## 参考

- https://developer.android.com/media/grow/media-projection
- https://developers.google.com/ml-kit/vision/text-recognition/v2/android
- https://developers.google.com/ml-kit/language/translation/android

## v1.1 验证

- ARM64 调试 APK 编译成功，签名与 v1.0 一致，可正常走 Android 更新安装流程。
- 签名、ZIP 完整性与 16 KB ZIP 对齐检查通过。
- `tests/LanguageSmoke.java`：语言代码与文字筛选烟雾测试（8 项通过）；不代表 OCR、模型下载、翻译质量或悬浮窗经过真机验证。
