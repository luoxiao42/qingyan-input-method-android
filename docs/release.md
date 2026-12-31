# 轻言 0.4.4 预览版 · 日常口语、买菜点菜与简拼排序

**[下载标准版（推荐）](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.4-preview/qingyan-arm64-preview.apk)**　·　**[下载 Qwen 离线版](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.4-preview/qingyan-qwen-arm64-preview.apk)**

Android 8.0 及以上，ARM64。日常推荐标准版。想让手机本地运行 Qwen3-ASR，选 Qwen 离线版。两版都支持实时 ASR、语音直译和智能整理。两版包名和签名相同，只需装一个。可以直接覆盖旧版，无需卸载。

## 连着打，少选几次字

- 内置词典更新到 v23，新增 17,297 条，覆盖 180,611 个不同词形。补了「不要放驿站」「等你忙完」这样的口语，也加了常用成语、生活服务和科技用语。
- 买菜点菜补齐肉类分切、川渝家常菜和广东茶点。试试「鸡边腿怎么做比较好吃」「这家的柱侯牛腩很入味」。
- 26 键混合简拼遇到同分词时按词典顺序排列，减少扩词后同分候选的意外换位。保留已有词条的权重和九键双字偏置。

## 整句对照

同一套解码器开启万象和 4M，对比 0.4.0 内置的 v15 与本次 v23。每种布局回放 726 条，九键首选从 439 到 481，26 键从 567 到 603。两组都保住了原先命中的首选。九键前五从 560 到 617，其中两句从前五退到第六、第七。样本包含新增词专项，不能当作日常打字准确率。[查看分组、退步项与计时](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.4-preview/docs/spoken.md#v22-和-v23-口语搭配与菜名)

## 先选怎么听写

- **实时听写（推荐）**　腾讯混元 Hy-ASR 和豆包 Seed-ASR 都能边说边出字，搭配「文A」还可以直接说中文出英文。录音发给所选语音服务，需要自己配置凭据。
- **智能整理**　适合中英混说和长句。Paraformer 在手机识别，按需把文字交给 DeepSeek 断句、补标点、整理数字和英文，也能选 Gemini、OpenAI 或兼容接口。录音留在手机，光标前文默认不发送。整理时可以直接点「用原稿」，切应用导致写入中断时，可在两分钟内回到原输入框取回最近一次听写。
- **完全离线**　模型装好后不需要网络和密钥。离线版在兼容设备上支持 Qwen3-ASR，标准版和不支持 Qwen 的设备可用 Paraformer。

首次使用本机听写需另下模型。Paraformer 约 232 MiB。Qwen 需要 Android 9 及以上和兼容 CPU。0.6B 下载约 803 MiB，手机校验后精简至约 719 MiB。支持 [Sufy、HF Mirror、原站和本地导入](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.4-preview/offline-asr/qwen/README.md#mirrors)。1.7B 只支持导入轻言专用的混合量化文件（约 1.47 GiB），暂无公开下载。连续使用 Qwen 可能增加耗电和发热。

## 升级提示

- 两版都内置 v23 大词典，共 181,183 条词语与读音记录。安装后直接打字。旧版启用的外部词典继续优先，想用 v23 就到「词典与增强」点「恢复内置词典」。使用自制词典请先保留原文件。

旧版已启用的 SenseVoice 仍可用。切换到新方式后，设置页不再提供切回或重新下载 SenseVoice 的入口。已保存的服务密钥留在设备，公开包不提供账号。云服务按各家规则计费。

## English · Qingyan 0.4.4 preview

Install one ARM64 APK. The **standard build** includes full Pinyin, T9, English typing, live cloud dictation, translation and on-device Paraformer. The **Qwen build** adds offline Qwen3-ASR on compatible Android 9+ devices. Download 0.6B in the app. The optional 1.7B tier requires a separate Qingyan-specific GGUF file that is not publicly distributed with this release.

- Dictionary v23 adds 17,297 entries, including everyday requests, delivery instructions, cuts of meat and regional dishes. Tied mixed-Pinyin matches now follow dictionary order.
- With Wanxiang and 4M enabled, first-choice matches rose from 439 to 481 on T9 and from 567 to 603 on full Pinyin across 726 replay cases per layout. Two T9 targets fell out of the top five. The set includes vocabulary-specific cases.
- If you use an external dictionary, it stays active until you restore the built-in dictionary. Keep a copy of your custom file first.
- [English guide and benchmark charts](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.4-preview/README.en.md)

## 源码与核验

| 安装包 | 对应源码包 |
| --- | --- |
| 离线版 `qingyan-qwen-arm64-preview.apk` | [qingyan-qwen-source.zip](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.4-preview/qingyan-qwen-source.zip) |
| 标准版 `qingyan-arm64-preview.apk` | [qingyan-source.zip](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.4-preview/qingyan-source.zip) |

离线版下载 [QWEN-SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.4-preview/QWEN-SHA256SUMS)，标准版下载 [SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.4-preview/SHA256SUMS)，用 `shasum -a 256 文件名` 对照其中对应行。APK 内的 `assets/legal/SOURCE.sha256` 与配套源码包的 `SOURCE.sha256` 一致。GitHub 自动生成的整仓归档与上表的源码包是不同文件。

[使用手册](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.4-preview/GUIDE.md) · [第三方声明](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.4-preview/NOTICE.md) · [版本差异](https://github.com/luoxiao42/qingyan-input-method-android/compare/v0.4.0-preview...v0.4.4-preview)
