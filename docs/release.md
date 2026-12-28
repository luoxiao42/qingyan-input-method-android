# 轻言 0.3.8 预览版 · 九键看上文，全拼防误触

**[下载标准版（推荐）](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.8-preview/qingyan-arm64-preview.apk)**　·　**[下载 Qwen 离线版](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.8-preview/qingyan-qwen-arm64-preview.apk)**

Android 8.0 及以上，ARM64。日常推荐标准版。想让手机本地运行 Qwen3-ASR，选 Qwen 离线版。两版都支持实时 ASR、语音直译和智能整理。两版包名和签名相同，只需装一个。可以直接覆盖旧版，无需卸载。

## 这次更新了什么

- 内置词典从 v8 升级到 v15，增加 3,367 条词语与读音记录，补充约时间、取外卖、传文件和聊数码时常用的口语。
- 九键结合日常对话词频和光标前文处理同码词。开启万象和 4M 后，减少重排把合适的双字词挤出首位的情况。第四、第五位补充常用整词和学过的搭配。
- 全拼增加两处邻键误触纠错，支持连续按偏或隔几个字母再按偏。九键也增加短码纠错备选。
- 个人学习偏向反复点选的搭配，误学的词可长按忘记。模型仍在后台计算，空格确认当前可见候选。

[九键对照数据和局限](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.3.8-preview/docs/spoken.md#九键实测)

## 先选怎么听写

- **实时听写（推荐）**　腾讯混元 Hy-ASR 和豆包 Seed-ASR 都能边说边出字，搭配「文A」还可以直接说中文出英文。录音发给所选语音服务，需要自己配置凭据。
- **智能整理**　适合中英混说和长句。Paraformer 在手机识别，按需把文字交给 DeepSeek 断句、补标点、整理数字和英文，也能选 Gemini、OpenAI 或兼容接口。录音留在手机，光标前文默认不发送。整理时可以直接点「用原稿」，切应用导致写入中断时，可在两分钟内回到原输入框取回最近一次听写。
- **完全离线**　模型装好后不需要网络和密钥。离线版在兼容设备上支持 Qwen3-ASR，标准版和不支持 Qwen 的设备可用 Paraformer。

首次使用本机听写需另下模型。Paraformer 约 232 MiB。Qwen 需要 Android 9 及以上和兼容 CPU，下载约 803 MiB，手机校验后精简至约 719 MiB。支持 [Sufy、HF Mirror、原站和本地导入](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.3.8-preview/offline-asr/qwen/README.md#备用下载)。连续使用 Qwen 可能增加耗电和发热。

## 升级提示

- 两版都内置 v15 大词典，共 163,886 条词语与读音记录。安装后直接打字。旧版启用的外部词典继续优先，想用 v15 就到「词典与增强」点「恢复内置词典」。使用自制词典请先保留原文件。
- 全拼和简拼可以混合组句，九键扩大了 4M 重排候选范围。英文模式提供拼写建议和常见短语续写，点选才替换。
- 新首页可试打、切换全拼和九键。右上角「找设置」可以搜震动、字号、主题、学习记录等。

旧版已启用的 SenseVoice 仍可用。切换到新方式后，设置页不再提供切回或重新下载 SenseVoice 的入口。已保存的服务密钥留在设备，公开包不提供账号。云服务按各家规则计费。

## 源码与核验

| 安装包 | 对应源码包 |
| --- | --- |
| 离线版 `qingyan-qwen-arm64-preview.apk` | [qingyan-qwen-source.zip](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.8-preview/qingyan-qwen-source.zip) |
| 标准版 `qingyan-arm64-preview.apk` | [qingyan-source.zip](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.8-preview/qingyan-source.zip) |

离线版下载 [QWEN-SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.8-preview/QWEN-SHA256SUMS)，标准版下载 [SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.8-preview/SHA256SUMS)，用 `shasum -a 256 文件名` 对照其中对应行。APK 内的 `assets/legal/SOURCE.sha256` 与配套源码包的 `SOURCE.sha256` 一致。GitHub 自动生成的整仓归档与上表的源码包是不同文件。

[使用手册](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.3.8-preview/GUIDE.md) · [第三方声明](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.3.8-preview/NOTICE.md) · [版本差异](https://github.com/luoxiao42/qingyan-input-method-android/compare/v0.3.7-preview...v0.3.8-preview)
