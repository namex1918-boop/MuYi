# 幕译 · ScreenLingo 1.2

Android 日语、英语和德语屏幕翻译工具。点击开始后，经系统 MediaProjection 授权捕获所选的屏幕/应用，使用 Google ML Kit OCR、端侧翻译模型或用户明确配置的第三方 AI API 生成简体中文字幕，并通过系统悬浮窗显示在可选位置。

## 使用

1. 安装 APK（Android 8.0/API 26 或更高；推荐 Android 12 以上）。
2. 打开幕译，点击「开始翻译」并在系统设置允许悬浮窗，再返回点击开始。
3. 在「原文语言」中选择日语、英语或德语，译文固定为简体中文。首次选择每种语言需要联网下载相应翻译模型，可能消耗数十 MB，后续可离线推理。建议允许通知权限以便停止翻译。
4. 在系统屏幕共享提示中，选择要翻译的应用（Android 14+ 支持时推荐）或整个屏幕，并明确授权。
5. 切换到要翻译的外语页面。字幕在屏幕底部出现；使用完后，从通知栏点击停止或打开幕译停止。系统屏幕共享指示仍然可用。
6. 可以在设置中调整原文语言、识别范围、扫描间隔、字号和字幕位置（水平、垂直和宽度滑块）。运行中切换语言将清空旧译文，准备新模型后继续识别。
7. 可选开启第三方 AI API 翻译，填写 OpenAI-compatible 的地址、API Key 和模型名。开启前会显示上传警告；思考和联网搜索默认关闭。也可开启麦克风语音识别，开启后重新启动翻译；在支持设备端语音识别的 Android 12+ 手机上使用对应语言包。

## 设计限制

- 默认识别屏幕上的文字；可选同步识别麦克风语音。不会直接读取其他应用的内部音频。
- 0.7/1.4/2.2 秒是最短扫描间隔，不是翻译延迟保证；识别与翻译耗时受设备及画面影响。
- 按选定语言识别：日语使用日文 OCR，英语和德语使用拉丁字母 OCR。并非自动检测语言；只含汉字的中日文，以及同用拉丁字母的英语和德语，无法可靠地按字形区分。
- 为使字幕不重入 OCR，字幕使用 Android 安全窗口；全屏共享时，字幕覆盖的少量底部区域可能不可识别。可尝试选择单个应用共享。系统受保护/禁止录屏的内容不会被绕过。
- 输出面板最多显示 5 行；较长页面会截断，适合短段落、菜单与字幕。
- 竖屏与横屏均支持调整字幕位置；各厂商后台管理、悬浮窗设置可能影响实际效果。
- 截图在内存中处理，不创建或上传截图文件。麦克风默认关闭；启用第三方 API 时识别文字或语音转写会发送给该服务商。只缓存当前会话中最近的译文，停止时清除。ML Kit 依赖及初次模型下载由 Google 提供。
- 第三方 AI API 和语音识别是可选功能。只有在设置中主动开启 AI API 后，识别文字/语音转写才会发送到所填服务；API Key 保存在本机应用设置中。不同厂商对“思考关闭”“联网搜索关闭”的具体参数支持不同，本版通过默认不启用工具并在提示词中明确要求关闭；请以服务商文档和隐私政策为准。
- 语音识别使用 Android 12+ 的设备端 SpeechRecognizer；不支持或没有对应语言包时，语音功能不可用，不回退云端语音识别。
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

## v1.2 验证

- ARM64 APK（versionCode 3）编译成功，APK v2 签名、16 KB ZIP 对齐与 ZIP 完整性检查通过。
- 旧调试签名密钥未能恢复，本次使用新的调试签名，无法覆盖安装旧签名的版本。
- 尚未进行真机测试。
