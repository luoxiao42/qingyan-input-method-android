# 轻言 0.3.9 预览版 · 文A 连续编辑、语音防丢稿与自适应高刷

**[下载标准版（推荐）](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.9-preview/qingyan-arm64-preview.apk)**　·　**[下载 Qwen 离线版](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.9-preview/qingyan-qwen-arm64-preview.apk)**

Android 8.0 及以上，ARM64。日常推荐标准版。想让手机本地运行 Qwen3-ASR，选 Qwen 离线版。两版都支持实时 ASR、语音直译和智能整理。两版包名和签名相同，只需装一个。可以直接覆盖旧版，无需卸载。

## 文A 可以边写边改了

说「明天三点见」，英文会写进消息框。临时改时间，点中文原稿把「三点」改成「四点」，停顿 1.2 秒，轻言会更新原来的那段英文。切换目标语言也可以直接重译。

- 长按空格可以把听写填进文A。点「完成」或 × 退出，保留已上屏的译文。轻言不会替你发送消息。
- 如果你移动了消息框光标、自己改过译文，或应用无法确认替换位置，自动更新会暂停。想保留原文，点「插入」可以另加一段。
- 喜欢手动控制，可以在设置中关闭自动翻译，改用「翻译」和「更新」。

## 听写和按键手感

- 普通键盘长按空格只听写，松手结束，上滑取消。语音面板选过的翻译语言不再影响普通空格。
- 独立语音键轻点开始、再点停止，按住满 320 毫秒则松手结束。长按空格录音时，另一根手指误碰键盘不会直接取消。
- 针对 ChatGPT 输入框里听写文字消失的问题，改为在键盘实时预览，结束后一次写入。听写中断时尽量保留已有文字，部分上屏失败的情况可点「取回听写」。
- 调整 Paraformer 的静音判断，减少没说话时出现无关文字的情况。优化英文混输查找和候选计算。
- 调整按键回弹和震动。兼容设备在连续打字时可请求最高 120 Hz，停手约 0.6 秒后释放请求。实际刷新率由系统决定，省电模式下不主动请求高刷。

## 先选怎么听写

- **实时听写（推荐）**　腾讯混元 Hy-ASR 和豆包 Seed-ASR 都能边说边出字，搭配「文A」还可以直接说中文出英文。录音发给所选语音服务，需要自己配置凭据。
- **智能整理**　适合中英混说和长句。Paraformer 在手机识别，按需把文字交给 DeepSeek 断句、补标点、整理数字和英文，也能选 Gemini、OpenAI 或兼容接口。录音留在手机，光标前文默认不发送。整理时可以直接点「用原稿」，切应用导致写入中断时，可在两分钟内回到原输入框取回最近一次听写。
- **完全离线**　模型装好后不需要网络和密钥。离线版在兼容设备上支持 Qwen3-ASR，标准版和不支持 Qwen 的设备可用 Paraformer。

首次使用本机听写需另下模型。Paraformer 约 232 MiB。Qwen 需要 Android 9 及以上和兼容 CPU，下载约 803 MiB，手机校验后精简至约 719 MiB。支持 [Sufy、HF Mirror、原站和本地导入](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.3.9-preview/offline-asr/qwen/README.md#备用下载)。连续使用 Qwen 可能增加耗电和发热。

## 升级提示

- 两版都内置 v15 大词典，共 163,886 条词语与读音记录。安装后直接打字。旧版启用的外部词典继续优先，想用 v15 就到「词典与增强」点「恢复内置词典」。使用自制词典请先保留原文件。

旧版已启用的 SenseVoice 仍可用。切换到新方式后，设置页不再提供切回或重新下载 SenseVoice 的入口。已保存的服务密钥留在设备，公开包不提供账号。云服务按各家规则计费。

## 源码与核验

| 安装包 | 对应源码包 |
| --- | --- |
| 离线版 `qingyan-qwen-arm64-preview.apk` | [qingyan-qwen-source.zip](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.9-preview/qingyan-qwen-source.zip) |
| 标准版 `qingyan-arm64-preview.apk` | [qingyan-source.zip](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.9-preview/qingyan-source.zip) |

离线版下载 [QWEN-SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.9-preview/QWEN-SHA256SUMS)，标准版下载 [SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.3.9-preview/SHA256SUMS)，用 `shasum -a 256 文件名` 对照其中对应行。APK 内的 `assets/legal/SOURCE.sha256` 与配套源码包的 `SOURCE.sha256` 一致。GitHub 自动生成的整仓归档与上表的源码包是不同文件。

[使用手册](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.3.9-preview/GUIDE.md) · [第三方声明](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.3.9-preview/NOTICE.md) · [版本差异](https://github.com/luoxiao42/qingyan-input-method-android/compare/v0.3.8-preview...v0.3.9-preview)
