# 幕译 · 二级菜单与离线语音识别开发报告

本分支以 v2.1.1 源码提交 `8f400d1` 为基线。版本号、包名与正式发行记录保持原样。

## 页面与交互

- 翻译设置、语言选择、语音模型、文本模型、第三方 API、朗读、壁纸与外观、隐私权限、关于及诊断页共用原生 View 样式。页面采用左对齐标题、连续分组、矢量导航箭头、轻描边、低开销静态渐变和统一选择控件。
- 液态玻璃采样继续集中在现有导航等控件。普通分组适配深浅主题和壁纸，降低透明度时使用实色；API 编辑页及密钥对话框维持安全窗口与实色材质。
- 深层页面沿用统一返回栈，记录滚动位置，调整键盘展开时的底部留白。API 地址和模型名称的未提交修改保留在当前 Activity 会话中。密钥须重新输入，不写入草稿。
- 隐私页显示录音、悬浮窗与系统共享的用途和状态。语音识别与文本翻译使用独立的模型管理入口。

## 实现与依赖

| 文件 | 改动 |
| --- | --- |
| `MainActivity.java`、`ic_settings_chevron.xml` | 二级页面样式及返回、滚动和表单状态，语音模型管理、进度、取消、删除、使用状态及许可证入口 |
| `PlaybackSpeech.java`、`SpeechRecognizerEngine.java` | 音频采集、有限 PCM 队列与单识别器工作线程，麦克风和内部音频各自走原有系统授权 |
| `SpeechModels.java`、`VoskSpeechModel.java` | 保留三种 Vosk 模型与旧安装目录，新增已安装和语言兼容检查，下载前检查空间，下载后校验 SHA-256，临时目录安装与移除 |
| `SenseVoiceSpeechModel.java`、`PcmSegmenter.java` | SenseVoice Small INT8、端侧 CPU 分段、前置缓冲、静音结束和最长分段限制 |
| `CaptureService.java` | 独立选择语音引擎、管理识别生命周期、过滤短时重复、保留有限的待译语段、已安装的 Google 翻译语言包校验 |
| Gradle、R8、许可证和测试 | 固定 sherpa-onnx 2.0.4 和 Commons Compress 1.27.1，保留 JNI 配置名称，加入许可文本和 PCM 分段回归检查 |

SenseVoice Small 本体支持普通话、粤语、英语、日语和韩语。幕译目前开放英语、日语的识别与实时翻译，德语继续由 Vosk 提供。Vosk 使用流式识别接口并提交完成的语段；SenseVoice Small 使用分段推理。模型在用户选择下载后才联网，权重不随 APK 分发。结束采集时关闭音频源与模型，没有云识别回退；只有用户明确选择的第三方**文本翻译** API 会收到待译文字。

SenseVoiceSmall 权重采用 FunASR Model Open Source License Agreement v1.1，署名为阿里巴巴集团 FunAudioLLM / FunASR，INT8 转换来自 sherpa-onnx。sherpa-onnx、Commons Compress、现有三种 Vosk 小模型采用 Apache-2.0，ONNX Runtime 采用 MIT。候选模型、适用语言和未集成原因见 [模型研究](MODEL-RESEARCH.md)。

[SenseVoiceSmall 原始模型](https://huggingface.co/FunAudioLLM/SenseVoiceSmall) · [FunASR 模型协议和说明](https://github.com/QwenAudio/SenseVoice/blob/main/MODEL_LICENSE.md) · [sherpa-onnx 2.0.4](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.4) · [Vosk 目录](https://alphacephei.com/vosk/models)

## 验证

- v2.1.1 基线 ARM64 构建为 25,368,460 字节，基线 Lint 为 0 错误、9 警告。两次均使用 JDK 21、Gradle 8.11.1、compileSdk 36、Build Tools 35.0.0。
- 本分支 ARM64 `assembleRelease` 与 `lintRelease` 通过。APK 为 35,420,795 字节（33.78 MiB），增加 10,052,335 字节（9.59 MiB，39.63%），其中压缩后的 sherpa-onnx ARM64 JNI 库占约 9.36 MiB。检查了 APK 内容，未包含模型权重。Lint 为 0 错误、11 警告，较基线新增未使用的旧下载错误提示和建议使用可分配存储空间 API 的提示。
- 17 项 JVM 检查与 6 项 Python 源码检查全部通过，覆盖 PCM 分段、8 种采集计划、取消重试、历史迁移、液态玻璃结构、权限和更新记录。合并清单未引入新的 Android 系统权限。
- 使用官方 Linux x86_64 sherpa-onnx 2.0.4 JNI 调用幕译的分段和识别代码，英语和日语官方 WAV 样本均返回有效文本。两段输入各约 7.2 秒，单次观测加载为 7.25 / 7.45 秒，送入 PCM 和完成解码用时 1.69 / 2.24 秒。该 JVM 进程峰值 RSS 约 432 MiB。构建并行运行时测得的结果仅反映该云主机上的可运行性，不可作为手机性能或识别准确率数据。
- 对照官方文件核验三个 Vosk 文件及 SenseVoice 包的实际大小和 SHA-256。模型安装阶段保留临时下载，因此 SenseVoice 安装需预留约 392 MiB，成功后权重和词表为 239,549,735 字节。长时间重载、噪声和不同手机内存压力待真机验证。

## 尚待解决

- 新运行库显著增加安装包体积。真机测出 SenseVoice 相对 Vosk 的质量、耗电与内存收益前，Vosk 仍为默认。后续可以研究更小的运行库配置与运行时 ABI，但须保留现有模型选择。
- 能量检测会受到长时间背景声影响。过载时 PCM 队列丢弃最旧帧，翻译队列保留最新待译段，用有界延迟换取资源稳定性。Android 设备上是否出现可感知漏译或衔接断裂，仍需用长音频测量。
- 验证 APK 使用此云端的调试证书，与公开 v2.0.1 的证书不同。该 APK 适于独立测试，覆盖安装需与原包匹配的签名。此次未发布 Release。

## Android 真机验收

- 在 ARM64 Android 10、14、15、16 验证首次启动、冷启动、旋转、切后台、拒绝通知、授权撤销以及快速启停。Android 15/16 覆盖 16 KiB 页面设备。
- 验证屏幕、纯内部音频、纯麦克风和综合模式。纯麦克风没有屏幕共享提示，纯音频没有 OCR 或图像捕获。停止后系统录音指示消失。
- 下载、取消、重复下载、断网、空间不足、删除当前模型和跨语种切换。复测旧版 Vosk 安装迁移。已装 Vosk 与 SenseVoice 都应能在飞行模式下识别。
- 使用经授权的日语游戏对白、英语视频和含背景噪声的样本，记录相同音量、设备和语料的分段等待、首段延迟、重复字幕、误识别、峰值内存、耗电和发热。用同一流程与原版 Vosk 比较。
- 分别组合 Vosk、SenseVoice 与 Google 离线及本地文本模型。第三方 API 验证需明确选择并使用测试文本，核对网络请求只有待译文字。
- 用浅色、深色、极亮与极暗壁纸，测试系统降低透明度、关闭动画、大字体、TalkBack、键盘、设置返回与滚动恢复。用历史版本对应的签名验证覆盖安装与数据保留。
