# 轻言 0.4.0 预览版 · 拼音纠错、双档 Qwen 和英文校对

**[下载标准版（推荐）](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.0-preview/qingyan-arm64-preview.apk)**　·　**[下载 Qwen 离线版](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.0-preview/qingyan-qwen-arm64-preview.apk)**

Android 8.0 及以上，ARM64。日常推荐标准版。想让手机本地运行 Qwen3-ASR，选 Qwen 离线版。两版都支持实时 ASR、语音直译和智能整理。两版包名和签名相同，只需装一个。可以直接覆盖旧版，无需卸载。

## 打快了，少删几次

- 改进全拼邻键、多按和漏按的纠错。92 道历史错键题里，0.3.9 基线首选整句对 23 道，0.4 开发版对 51 道。正常全拼对照从 76/82 到 75/82，九键从 52/81 到 54/81。Android 14 离线模拟器，万象 LTS + 4M。[看对比图、样本和计时方法](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.0-preview/docs/benchmarks.md)。
- 「策略」用 `celue` 和 `celve` 都能打。部分 u/v 写法可以互换，同时保留常用音节的原意。
- 点选纠错候选时核对读音，减少误触对个人学习的影响。手动置顶、自造词和已有学习记录会保留。

## 说完先上屏，英文要不要改由你决定

- Qwen 离线版支持下载 0.6B，也支持本地导入 1.7B。后者只接受轻言专用的 Q8_0 / Q4_0 混合量化文件，约 1.47 GiB，暂无公共下载。两档共用一个推理进程。
- 两档改善实时预览和收尾提示，支持在本机整理日期、时间、版本号和常见科技单位。可点「原稿」恢复。
- 1.7B 可单独打开 DeepSeek 英文校对。默认关闭。只有检测到存疑的英文拼法，才会发送两种拼法和附近的听写文字。录音留在本机。点建议才会替换。
- 语音键盘的逗号键显示句号上标，向上滑即可输入句号。

## 先选怎么听写

- **实时听写（推荐）**　腾讯混元 Hy-ASR 和豆包 Seed-ASR 都能边说边出字，搭配「文A」还可以直接说中文出英文。录音发给所选语音服务，需要自己配置凭据。
- **智能整理**　适合中英混说和长句。Paraformer 在手机识别，按需把文字交给 DeepSeek 断句、补标点、整理数字和英文，也能选 Gemini、OpenAI 或兼容接口。录音留在手机，光标前文默认不发送。整理时可以直接点「用原稿」，切应用导致写入中断时，可在两分钟内回到原输入框取回最近一次听写。
- **完全离线**　模型装好后不需要网络和密钥。离线版在兼容设备上支持 Qwen3-ASR，标准版和不支持 Qwen 的设备可用 Paraformer。

首次使用本机听写需另下模型。Paraformer 约 232 MiB。Qwen 需要 Android 9 及以上和兼容 CPU。0.6B 下载约 803 MiB，手机校验后精简至约 719 MiB。支持 [Sufy、HF Mirror、原站和本地导入](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.0-preview/offline-asr/qwen/README.md#mirrors)。连续使用 Qwen 可能增加耗电和发热。

## 升级提示

- 两版都内置 v15 大词典，共 163,886 条词语与读音记录。安装后直接打字。旧版启用的外部词典继续优先，想用 v15 就到「词典与增强」点「恢复内置词典」。使用自制词典请先保留原文件。

旧版已启用的 SenseVoice 仍可用。切换到新方式后，设置页不再提供切回或重新下载 SenseVoice 的入口。已保存的服务密钥留在设备，公开包不提供账号。云服务按各家规则计费。

## English · Qingyan 0.4.0 preview

Install one ARM64 APK. The **standard build** includes full Pinyin, T9, English typing, live cloud dictation, translation and on-device Paraformer. The **Qwen build** adds offline Qwen3-ASR on compatible Android 9+ devices. Download 0.6B in the app. The optional 1.7B tier requires a separate Qingyan-specific GGUF file that is not publicly distributed with this release.

- Improved typo recovery and protected personal learning against accidental taps. Both `celue` and `celve` can produce 策略.
- Qwen can format dates, times, version numbers and tech units locally. Optional DeepSeek spelling suggestions for 1.7B require an explicit tap to apply. This feature is off by default and sends spelling alternatives and nearby transcript text only.
- [English guide and benchmark charts](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.0-preview/README.en.md)

## 源码与核验

| 安装包 | 对应源码包 |
| --- | --- |
| 离线版 `qingyan-qwen-arm64-preview.apk` | [qingyan-qwen-source.zip](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.0-preview/qingyan-qwen-source.zip) |
| 标准版 `qingyan-arm64-preview.apk` | [qingyan-source.zip](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.0-preview/qingyan-source.zip) |

离线版下载 [QWEN-SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.0-preview/QWEN-SHA256SUMS)，标准版下载 [SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.0-preview/SHA256SUMS)，用 `shasum -a 256 文件名` 对照其中对应行。APK 内的 `assets/legal/SOURCE.sha256` 与配套源码包的 `SOURCE.sha256` 一致。GitHub 自动生成的整仓归档与上表的源码包是不同文件。

[使用手册](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.0-preview/GUIDE.md) · [第三方声明](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.0-preview/NOTICE.md) · [版本差异](https://github.com/luoxiao42/qingyan-input-method-android/compare/v0.3.9-preview...v0.4.0-preview)
