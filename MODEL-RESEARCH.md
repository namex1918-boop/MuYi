# v2.1.1 模型工程评估（未集成的新方案）

现有运行时：Google ML Kit、MediaPipe Tasks GenAI (.task)、Vosk。保持这些选项，不包入模型权重，不增加未验证依赖。当前离线 Gradle 缓存没有 ONNX Runtime、sherpa-onnx 或 llama.cpp Android 运行时；不能将 GGUF/ONNX 误标为 .task。

| 方案 | 调查结论 | 下一步 |
|---|---|---|
| [OPUS-MT en→zh](https://huggingface.co/Helsinki-NLP/opus-mt-en-zh) | 模型卡 Apache-2.0；Marian encoder/decoder、SentencePiece、目标语言前缀，非 MediaPipe .task。适合优先进行独立端侧试验。 | 实际转换/量化、测试 tokenizer 与 decoder cache，并确认各语言 checkpoint 的单独许可证。 |
| [Hy-MT1.5 1.8B GGUF](https://huggingface.co/tencent/HY-MT1.5-1.8B-GGUF) | 翻译专用模型，有量化权重。使用腾讯社区许可（并非 Apache-2.0，存在地域条款），现有运行时不能直接加载。 | 确认发行地区许可证；验证 Android llama.cpp / JNI 兼容性、峰值内存和文本准确率。 |
| Whisper tiny/base/small | 多语言离线 ASR；大小与延迟随模型增加，非原生实时流式，需要分块/VAD。 | 评估 sherpa-onnx 或 whisper.cpp ARM64，确认模型文件及单独许可证。 |
| SenseVoice Small | sherpa-onnx 有 Android 端实现，支持中文、粤语、英语、日语、韩语；不直接覆盖德语。 | 验证 VAD、PCM 输入、分段延迟及模型许可。 |
| [FastConformer 德语多语言方案](https://k2-fsa.github.io/sherpa/onnx/android/apk-simulate-streaming-asr-cn.html) | sherpa-onnx 官方列出包含德语、英语的十语言模型及 Android 示例，可补充 SenseVoice 德语缺口。 | 验证 int8 体积、内存，以及原始模型权重许可。 |
| Zipformer | sherpa-onnx 提供流式识别模型，合适的模型需逐语言评估。 | 选确定支持语言的模型，测量实时因子、识别准确率。 |
| 离线词典 | 需有可合法再分发的结构化词条、音标、词性、释义、例句许可；不应用生成式模型假装词典。 | 评估 Wiktionary 导出（涉及署名/相同方式共享）、开放词典数据及索引体积；从英语单词按需查询开始。 |

参考：[sherpa-onnx 官方文档](https://k2-fsa.github.io/sherpa/onnx/)。

以上尚未加入 APK。当前没有新模型推理准确度、真机速度或内存测量数据。下一阶段须先建立固定中译对照句组（游戏对白、简繁、术语、长文本）与音频测试集，再比较引擎；离线失败时不得未经同意回退到第三方 API。


## 下一阶段离线语音识别

| 方案 | Android ARM64 与场景 | 集成结论 |
| --- | --- | --- |
| SenseVoice Small INT8 | sherpa-onnx 官方 ARM64 JNI 和 INT8 ONNX。运行库可打包、权重可独立下载，并提供英语、日语及其他语种的同包测试音频。离线分段模型，搭配轻量能量检测。 | 已接入。模型覆盖普通话、粤语、英语、日语、韩语；本期只开放与幕译实时翻译语言交集的英语、日语。设备噪声表现、游戏术语准确率与长时间功耗待测。 |
| Whisper Tiny / Base / Small | whisper.cpp 支持 Android NDK 和量化权重；sherpa-onnx 也有 Whisper ONNX 路径。三档需分别评估显存或 RAM、噪声、日语游戏对白及分段上下文。Tiny 优先作为小体积对照，Base、Small 只有在准确率收益值得资源开销时才进入真机候选。 | 保留研究；本期没有相同语料上的 WER/CER 和 Android ARM64 数据，界面不提供这些选项。 |
| Zipformer | sherpa-onnx 提供原生流式配置、端点检测和分块推理。官方 20M 英语档可用于延迟对照；日语、德语需另找有适用许可证的明确模型。 | 保留研究；需验证模型各文件与授权，并用真实字幕测首段等待、重复字幕和持续功耗。 |
| Paraformer 与 FastConformer | sherpa-onnx 有中文轻量 Paraformer 和多语 FastConformer；模型的语言、量化、许可和是否原生流式都要逐一确认。 | 优先评估能覆盖当前缺口的德语方案。当前继续由 Vosk 提供德语识别。 |

[SenseVoiceSmall 原始模型](https://huggingface.co/FunAudioLLM/SenseVoiceSmall) · [SenseVoiceSmall 模型许可](https://github.com/QwenAudio/SenseVoice/blob/main/MODEL_LICENSE.md) · [sherpa-onnx v2.0.4](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.4) · [sherpa-onnx 模型档案](https://github.com/k2-fsa/sherpa-onnx/releases/tag/asr-models) · [whisper.cpp Android](https://github.com/ggml-org/whisper.cpp/tree/master/examples/whisper.android)
