# 轻言 0.4.5 预览版 · v30 词典、九键邻键纠错与中英混输

**[下载标准版（推荐）](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.5-preview/qingyan-arm64-preview.apk)**　·　**[下载 Qwen 离线版](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.5-preview/qingyan-qwen-arm64-preview.apk)**

Android 8.0 及以上，ARM64。日常推荐标准版。想让手机本地运行 Qwen3-ASR，选 Qwen 离线版。两版都支持实时 ASR、语音直译和智能整理。两版包名和签名相同，只需装一个。可以直接覆盖旧版，无需卸载。

## 这次更新了什么

- **日常连打**　从 0.4.4 的 v23 到 v30，新增 3,569 个表达，收录 184,180 个不同词形。比如「我刚落地」「替你着想」「重启路由器」。旧词的读音、分值和九键偏置保持不变。
- **九键邻键纠错**　连打至少 12 键，遇到一次靠近按键边缘的误触，万象评分差距足够大时，修正结果可以排到第一，原首选留在第二。保护整词与常用读音。
- **26 键中英混输**　新增 288 个组合。在中文键盘打 `yongclaudecode` 可选「用Claude Code」。遇到 `aiquan` 这样的拼写，优先保留「爱犬」。

## 词典对照

在同一套解码器上开启万象和 4M，对比 v23 与 v30。19 组用例包含本次新增表达相关的测试，结果不代表日常打字准确率。

| 布局 | 用例 | 首选命中 | 前五命中 |
| --- | ---: | ---: | ---: |
| 九键 | 1,214 | 820 → 844 | 1,039 → 1,052 |
| 26 键 | 1,214 | 1,022 → 1,028 | 1,150 → 1,154 |

两种布局都保留了原先命中的首选和前五。测试为本机离线回放，不含手机触控和渲染。[各轮数据与纠错测试](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.5-preview/docs/spoken.md#v30-日常口语和搭配)

## 先选怎么听写

- **实时听写（推荐）**　腾讯混元 Hy-ASR 和豆包 Seed-ASR 都能边说边出字，搭配「文A」还可以直接说中文出英文。录音发给所选语音服务，需要自己配置凭据。
- **智能整理**　适合中英混说和长句。Paraformer 在手机识别，按需把文字交给 DeepSeek 断句、补标点、整理数字和英文，也能选 Gemini、OpenAI 或兼容接口。录音留在手机，光标前文默认不发送。整理时可以直接点「用原稿」，切应用导致写入中断时，可在两分钟内回到原输入框取回最近一次听写。
- **完全离线**　模型装好后不需要网络和密钥。离线版在兼容设备上支持 Qwen3-ASR，标准版和不支持 Qwen 的设备可用 Paraformer。

首次使用本机听写需另下模型。Paraformer 约 232 MiB。Qwen 需要 Android 9 及以上和兼容 CPU。0.6B 下载约 803 MiB，手机校验后精简至约 719 MiB。支持 [Sufy、HF Mirror、原站和本地导入](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.5-preview/offline-asr/qwen/README.md#mirrors)。1.7B 只支持导入轻言专用的混合量化文件（约 1.47 GiB），暂无公开下载。连续使用 Qwen 可能增加耗电和发热。

## 升级提示

- 两版都内置 v30 大词典，共 184,752 条词语与读音记录。安装后直接打字。旧版启用的外部词典继续优先，想用 v30 就到「词典与增强」点「恢复内置词典」。使用自制词典请先保留原文件。

旧版已启用的 SenseVoice 仍可用。切换到新方式后，设置页不再提供切回或重新下载 SenseVoice 的入口。已保存的服务密钥留在设备，公开包不提供账号。云服务按各家规则计费。

## English · Qingyan 0.4.5 preview

Install one ARM64 APK. The **standard build** includes full Pinyin, T9, English typing, live cloud dictation, translation and on-device Paraformer. The **Qwen build** adds offline Qwen3-ASR on compatible Android 9+ devices. Download 0.6B in the app. The optional 1.7B tier requires a separate Qingyan-specific GGUF file that is not publicly distributed with this release.

- Dictionary v30 adds 3,569 everyday expressions since 0.4.4. Chinese QWERTY now supports 288 mixed Chinese-English phrases.
- On T9, a single edge tap backed by strong grammar evidence can move a correction to first place on longer inputs. The original choice remains available.
- With Wanxiang and 4M enabled, first-choice matches rose from 820 to 844 on T9 and from 1,022 to 1,028 on full Pinyin across 1,214 local replay cases per layout. The set includes vocabulary-specific cases.
- If you use an external dictionary, it stays active until you restore the built-in dictionary. Keep a copy of your custom file first.
- [English guide and benchmark charts](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.5-preview/README.en.md)

## 源码与核验

| 安装包 | 对应源码包 |
| --- | --- |
| 离线版 `qingyan-qwen-arm64-preview.apk` | [qingyan-qwen-source.zip](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.5-preview/qingyan-qwen-source.zip) |
| 标准版 `qingyan-arm64-preview.apk` | [qingyan-source.zip](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.5-preview/qingyan-source.zip) |

离线版下载 [QWEN-SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.5-preview/QWEN-SHA256SUMS)，标准版下载 [SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.5-preview/SHA256SUMS)，用 `shasum -a 256 文件名` 对照其中对应行。APK 内的 `assets/legal/SOURCE.sha256` 与配套源码包的 `SOURCE.sha256` 一致。GitHub 自动生成的整仓归档与上表的源码包是不同文件。

[使用手册](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.5-preview/GUIDE.md) · [第三方声明](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.5-preview/NOTICE.md) · [版本差异](https://github.com/luoxiao42/qingyan-input-method-android/compare/v0.4.4-preview...v0.4.5-preview)
